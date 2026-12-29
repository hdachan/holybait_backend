package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 관리자 사이트: 유저 조회·정지·재화·아이템 (2026-12-05)
 * - 값을 바꾸는 작업은 모두 admin_logs 에 기록 (같은 트랜잭션)
 * - 재화 조정은 currency_logs 에 넣지 않음: source 칸이 enum 이라 새 값(ADMIN)을 넣으려면
 *   운영 DB 칸 변경이 필요할 수 있음(미확인) → 대신 admin_logs 에 전·후 값을 남김.
 *   currency_logs 는 하루 상한 계산에 쓰이므로 관리자 지급이 상한에 섞이지 않는 장점도 있음
 */
@Service
@RequiredArgsConstructor
public class AdminUserService {

    private static final int PAGE_SIZE_MAX = 100;

    private final EntityManager em;
    private final UserRepository userRepository;
    private final UserCurrencyRepository userCurrencyRepository;
    private final CharacterStatRepository characterStatRepository;
    private final ItemRepository itemRepository;
    private final UserItemRepository userItemRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AdminLogService adminLogService;
    private final ItemService itemService;
    private final UserDeletionService userDeletionService;

    // ── 목록·검색 ──

    // 게스트 칸 = 게스트 + 구글 떨어진 계정 (탈퇴 신청한 것은 30일 대기 칸)
    private static final String GUEST = "u.status <> :deleted AND (u.provider = :guestP OR u.providerId LIKE 'unlinked-%')";
    private static final String REAL = "u.status <> :deleted AND u.provider <> :guestP AND u.providerId NOT LIKE 'unlinked-%'";
    private static final String PENDING = "u.status = :deleted AND u.providerId NOT LIKE 'deleted-%'";
    private static final String DONE = "u.status = :deleted AND u.providerId LIKE 'deleted-%'";

    // kind: REAL(실제 유저, 기본) / PENDING(30일 대기) / DONE(탈퇴 끝) / ALL
    @Transactional(readOnly = true)
    public UserPage search(String query, String kind, int page, int size) {
        int s = Math.max(1, Math.min(size, PAGE_SIZE_MAX));
        int p = Math.max(0, page);
        String q = query == null ? "" : query.trim().toLowerCase();

        String text = "";
        Long idQuery = null;
        if (!q.isEmpty()) {
            text = "LOWER(u.nickname) LIKE :like OR LOWER(u.email) LIKE :like OR u.uuid = :raw";
            if (q.matches("\\d{1,18}")) {
                idQuery = Long.parseLong(q);
                text += " OR u.id = :id";
            }
        }
        String k = kind == null ? "REAL" : kind.trim().toUpperCase();
        String kindWhere = switch (k) {
            case "PENDING" -> PENDING;
            case "DONE" -> DONE;
            case "GUEST" -> GUEST;
            case "ALL" -> null;
            default -> REAL;
        };

        var listQuery = em.createQuery("SELECT u FROM User u" + where(text, kindWhere) + " ORDER BY u.id DESC", User.class);
        List<User> users = bind(listQuery, q, query, idQuery, kindWhere)
                .setFirstResult(p * s).setMaxResults(s).getResultList();
        Map<Long, LocalDateTime> used = lastTokenAt(users.stream().map(User::getId).toList());
        List<UserRow> rows = users.stream().map(u -> row(u, used.get(u.getId()))).toList();
        long total = count(text, kindWhere, q, query, idQuery);
        return new UserPage(rows, total, p, s,
                count(text, REAL, q, query, idQuery),
                count(text, PENDING, q, query, idQuery),
                count(text, DONE, q, query, idQuery),
                count(text, GUEST, q, query, idQuery));
    }

    private static String where(String text, String kindWhere) {
        if (text.isEmpty() && kindWhere == null) return "";
        if (text.isEmpty()) return " WHERE " + kindWhere;
        if (kindWhere == null) return " WHERE (" + text + ")";
        return " WHERE (" + text + ") AND " + kindWhere;
    }

    private long count(String text, String kindWhere, String q, String raw, Long idQuery) {
        var cq = em.createQuery("SELECT COUNT(u) FROM User u" + where(text, kindWhere), Long.class);
        return bind(cq, q, raw, idQuery, kindWhere).getSingleResult();
    }

    private static <T> TypedQuery<T> bind(TypedQuery<T> tq, String q, String raw, Long idQuery, String kindWhere) {
        if (!q.isEmpty()) {
            String like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            tq.setParameter("like", like).setParameter("raw", raw.trim());
            if (idQuery != null) tq.setParameter("id", idQuery);
        }
        if (kindWhere != null) tq.setParameter("deleted", UserStatus.DELETED);
        if (kindWhere != null && kindWhere.contains(":guestP")) tq.setParameter("guestP", Provider.GUEST);
        return tq;
    }

    // ── 탈퇴 30일 대기 계정 복구 ──

    @Transactional
    public UserDetail restoreWithdrawal(Long adminUserId, Long userId, String reason, String ip) {
        User u = findUser(userId);
        String why = AdminSupport.text(reason, "사유", 200, true);
        if (!u.isWithdrawPending()) {
            throw new IllegalArgumentException(u.isAnonymized()
                    ? "30일이 지나 데이터가 이미 지워진 계정이라 복구할 수 없어요."
                    : "탈퇴 대기 중인 계정이 아니에요.");
        }
        u.restoreWithdrawal();
        adminLogService.record(adminUserId, "USER_RESTORE", "user#" + userId, "탈퇴 취소(복구) / 사유: " + why, ip);
        return detail(userId);
    }

    // ── 게스트: 구글 옮기기·삭제 (2026-12-28) ──

    // 이 계정(게스트·구글 떨어짐)의 짝 계정이 가진 구글을 이 계정으로 옮김. 짝 계정은 구글 떨어짐이 됨. 데이터는 둘 다 그대로
    @Transactional
    public UserDetail moveGoogle(Long adminUserId, Long userId, String reason, String ip) {
        String why = AdminSupport.text(reason, "사유", 200, true);
        User target = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없어요."));
        if (!(target.isGuest() || target.isUnlinked()) || target.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException("게스트나 구글 떨어진 정상 계정만 옮길 수 있어요.");
        }
        Long pairId = target.pairUserId();
        if (pairId == null) throw new IllegalArgumentException("짝 계정 기록이 없어 옮길 수 없어요.");
        User pair = userRepository.findByIdForUpdate(pairId)
                .orElseThrow(() -> new IllegalArgumentException("짝 계정을 찾을 수 없어요."));
        if (pair.getProvider() != Provider.GOOGLE || pair.isUnlinked() || pair.isAnonymized()) {
            throw new IllegalArgumentException("짝 계정이 지금 구글을 갖고 있지 않아요.");
        }
        if (pair.getStatus() != UserStatus.ACTIVE) {
            throw new IllegalArgumentException("짝 계정이 정지·탈퇴 신청 상태라 옮길 수 없어요.");
        }
        String email = pair.getEmail();
        String providerId = pair.getProviderId();
        pair.detachGoogle(target.getId());
        userRepository.flush(); // 이메일이 겹치지 않게 먼저 비움
        target.linkGoogle(email, providerId, null);
        refreshTokenRepository.revokeAllByUserId(target.getId());
        refreshTokenRepository.revokeAllByUserId(pair.getId());
        adminLogService.record(adminUserId, "USER_MOVE_GOOGLE", "user#" + userId,
                "구글을 user#" + pairId + " → user#" + userId + " 로 옮김 / 사유: " + why, ip);
        return detail(userId);
    }

    // 게스트·구글 떨어진 계정의 데이터 삭제 (탈퇴 끝과 같음, 되돌릴 수 없음)
    @Transactional
    public UserDetail deleteGuest(Long adminUserId, Long userId, String reason, String ip) {
        String why = AdminSupport.text(reason, "사유", 200, true);
        User u = findUser(userId);
        if (!(u.isGuest() || u.isUnlinked()) || u.isAnonymized()) {
            throw new IllegalArgumentException("게스트나 구글 떨어진 계정만 여기서 지울 수 있어요.");
        }
        userDeletionService.deleteUserData(userId);
        adminLogService.record(adminUserId, "USER_DELETE_GUEST", "user#" + userId, "게스트 데이터 삭제 / 사유: " + why, ip);
        return detail(userId);
    }

    private Map<Long, LocalDateTime> lastTokenAt(List<Long> ids) {
        Map<Long, LocalDateTime> m = new HashMap<>();
        if (ids.isEmpty()) return m;
        em.createQuery("SELECT rt.user.id, MAX(rt.createdAt) FROM RefreshToken rt WHERE rt.user.id IN :ids GROUP BY rt.user.id",
                        Object[].class)
                .setParameter("ids", ids).getResultList()
                .forEach(r -> m.put((Long) r[0], (LocalDateTime) r[1]));
        return m;
    }

    // ── 상세 ──

    @Transactional(readOnly = true)
    public UserDetail detail(Long userId) {
        User u = findUser(userId);

        CurrencyInfo currency = userCurrencyRepository.findByUserId(userId)
                .map(c -> new CurrencyInfo(c.getGold(), c.getShoeCoin()))
                .orElse(null);

        List<CharacterInfo> characters = characterStatRepository.findAllByUserId(userId).stream()
                .sorted(Comparator.comparing(CharacterStat::getId))
                .map(cs -> new CharacterInfo(cs.getId(), cs.getCharacter().getName(),
                        cs.getCharacter().getImageKey(), cs.getLevel(), cs.getExp(),
                        cs.getAtk(), cs.getDef(), cs.getMaxHp(), cs.isActive()))
                .toList();

        // 아이템: 전체 아이템 목록에 이 유저가 가졌는지·착용했는지 표시
        Map<Long, UserItem> owned = new HashMap<>();
        em.createQuery("SELECT ui FROM UserItem ui JOIN FETCH ui.item WHERE ui.user.id = :id", UserItem.class)
                .setParameter("id", userId).getResultList()
                .forEach(ui -> owned.put(ui.getItem().getId(), ui));
        Set<String> typesWithEquipped = new HashSet<>();
        owned.values().stream().filter(ui -> Boolean.TRUE.equals(ui.getEquipped()))
                .forEach(ui -> typesWithEquipped.add(ui.getItem().getType()));
        List<ItemOwnership> items = em.createQuery(
                        "SELECT i FROM Item i ORDER BY i.type, i.sortOrder, i.id", Item.class)
                .getResultList().stream()
                .map(i -> {
                    UserItem ui = owned.get(i.getId());
                    boolean isDefault = Boolean.TRUE.equals(i.getIsDefault());
                    boolean equipped = ui != null ? Boolean.TRUE.equals(ui.getEquipped())
                            : (isDefault && !typesWithEquipped.contains(i.getType())); // 착용 행이 없으면 기본 이펙트 착용으로 봄 (ItemService 규칙)
                    return new ItemOwnership(i.getId(), i.getType(), i.getItemKey(), i.getName(),
                            isDefault, ui != null || isDefault, equipped,
                            ui != null ? ui.getSource() : (isDefault ? "DEFAULT" : null),
                            ui != null ? ui.getAcquiredAt() : null,
                            ui != null ? ui.getQuantity() : (isDefault ? 1 : 0));
                })
                .toList();

        long workoutCount = em.createQuery(
                        "SELECT COUNT(w) FROM WorkoutLog w WHERE w.user.id = :id", Long.class)
                .setParameter("id", userId).getSingleResult();
        List<WorkoutInfo> workouts = em.createQuery(
                        "SELECT w FROM WorkoutLog w LEFT JOIN FETCH w.exercise WHERE w.user.id = :id " +
                                "ORDER BY w.loggedAt DESC", WorkoutLog.class)
                .setParameter("id", userId).setMaxResults(10).getResultList().stream()
                .map(w -> new WorkoutInfo(w.getId(),
                        w.getExercise() != null ? w.getExercise().getName() : "(알 수 없음)",
                        w.getLoggedAt()))
                .toList();

        List<BattleInfo> battles = em.createQuery(
                        "SELECT b FROM Battle b JOIN FETCH b.monster WHERE b.user.id = :id ORDER BY b.id DESC",
                        Battle.class)
                .setParameter("id", userId).setMaxResults(10).getResultList().stream()
                .map(b -> new BattleInfo(b.getId(), b.getMonster().getName(),
                        b.getResult() == null ? "진행 중" : b.getResult().name(),
                        b.isRewardsClaimed(), b.getCreatedAt()))
                .toList();

        List<StepInfo> steps = em.createQuery(
                        "SELECT s FROM StepLog s WHERE s.user.id = :id ORDER BY s.loggedDate DESC", StepLog.class)
                .setParameter("id", userId).setMaxResults(14).getResultList().stream()
                .map(s -> new StepInfo(s.getLoggedDate(), s.getStepCount()))
                .toList();

        List<LoginInfo> logins = em.createQuery(
                        "SELECT l FROM LoginHistory l WHERE l.user.id = :id ORDER BY l.id DESC", LoginHistory.class)
                .setParameter("id", userId).setMaxResults(10).getResultList().stream()
                .map(l -> new LoginInfo(l.getCreatedAt(), l.getStatus().name(), l.getIpAddress(),
                        l.getDeviceInfo()))
                .toList();

        return new UserDetail(row(u, lastTokenAt(List.of(u.getId())).get(u.getId())), u.getUuid(), u.getSlotCount(), u.isConsentCompleted(),
                u.isMarketingAgreed(), u.getDeletedAt(), currency, characters, items, workoutCount,
                workouts, battles, steps, logins);
    }

    // ── 정지 / 해제 ──

    @Transactional
    public UserDetail changeStatus(Long adminUserId, Long userId, StatusRequest req, String ip) {
        User u = findUser(userId);
        String reason = AdminSupport.text(req.reason(), "사유", 200, true);
        UserStatus next;
        try {
            next = UserStatus.valueOf(req.status() == null ? "" : req.status().trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("상태는 ACTIVE(정상) 또는 BANNED(정지)만 고를 수 있어요.");
        }
        if (next == UserStatus.DELETED) {
            throw new IllegalArgumentException("탈퇴 처리는 관리자 사이트에서 할 수 없어요.");
        }
        if (u.getStatus() == UserStatus.DELETED) {
            throw new IllegalArgumentException("탈퇴한 계정은 상태를 바꿀 수 없어요.");
        }
        if (u.getId().equals(adminUserId)) {
            throw new IllegalArgumentException("내 계정은 정지할 수 없어요.");
        }
        if (u.getStatus() == next) {
            throw new IllegalArgumentException("이미 그 상태예요.");
        }

        UserStatus before = u.getStatus();
        u.changeStatusByAdmin(next);
        if (next == UserStatus.BANNED) {
            // 재발급도 막음. 이미 받은 access 토큰은 JwtFilter 가 요청마다 상태를 확인해 바로 403_001
            refreshTokenRepository.revokeAllByUserId(userId);
        }
        adminLogService.record(adminUserId, next == UserStatus.BANNED ? "USER_BAN" : "USER_UNBAN",
                "user#" + userId, before + " → " + next + " / 사유: " + reason, ip);
        return detail(userId);
    }

    // ── 재화 더하기·빼기 ──

    @Transactional
    public UserDetail adjustCurrency(Long adminUserId, Long userId, CurrencyRequest req, String ip) {
        User u = findUser(userId);
        if (u.getStatus() == UserStatus.DELETED) {
            throw new IllegalArgumentException("탈퇴한 계정에는 지급할 수 없어요.");
        }
        int gold = req.gold() == null ? 0 : AdminSupport.number(req.gold(), "골드", -1_000_000, 1_000_000);
        int coin = req.shoeCoin() == null ? 0
                : AdminSupport.number(req.shoeCoin(), "신발코인", -100_000, 100_000);
        if (gold == 0 && coin == 0) throw new IllegalArgumentException("바꿀 양을 입력해 주세요.");
        String reason = AdminSupport.text(req.reason(), "사유", 200, true);

        UserCurrency c = userCurrencyRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new IllegalArgumentException("이 유저의 재화 정보가 없어요. (앱에 한 번도 들어오지 않은 계정)"));
        int goldBefore = c.getGold();
        int coinBefore = c.getShoeCoin();
        if (gold != 0) c.addGold(gold);          // 0 아래로는 내려가지 않음 (UserCurrency)
        if (coin != 0) c.addShoeCoin(coin);
        userCurrencyRepository.flush();          // @Version 충돌이면 여기서 실패 → 기록도 남지 않음

        adminLogService.record(adminUserId, "USER_CURRENCY", "user#" + userId,
                new AdminSupport.Diff()
                        .add("골드", goldBefore, c.getGold())
                        .add("신발코인", coinBefore, c.getShoeCoin())
                        + " / 사유: " + reason, ip);
        return detail(userId);
    }

    // ── 아이템 지급·회수 ──

    @Transactional
    public UserDetail grantItem(Long adminUserId, Long userId, ItemGrantRequest req, String ip) {
        User u = findUser(userId);
        if (u.getStatus() == UserStatus.DELETED) {
            throw new IllegalArgumentException("탈퇴한 계정에는 지급할 수 없어요.");
        }
        String reason = AdminSupport.text(req.reason(), "사유", 200, true);
        if (req.itemId() == null) throw new IllegalArgumentException("아이템을 골라 주세요.");
        Item item = itemRepository.findById(req.itemId())
                .orElseThrow(() -> new IllegalArgumentException("아이템을 찾을 수 없어요."));
        if (Boolean.TRUE.equals(item.getIsDefault())) {
            throw new IllegalArgumentException("기본 아이템은 모두가 이미 가지고 있어요.");
        }
        if (Item.TYPE_MATERIAL.equals(item.getType())) { // 재료·조각은 이미 있어도 더 줄 수 있음
            int count = AdminSupport.number(req.count() == null ? Integer.valueOf(1) : req.count(), "개수", 1, 10_000);
            itemService.addMaterial(userId, item.getItemKey(), count, "ADMIN");
            adminLogService.record(adminUserId, "USER_ITEM_GRANT", "user#" + userId,
                    item.getName() + " (" + item.getItemKey() + ") " + count + "개 지급 / 사유: " + reason, ip);
            return detail(userId);
        }
        if (userItemRepository.findByUserIdAndItemId(userId, item.getId()).isPresent()) {
            throw new IllegalArgumentException("이미 가진 아이템이에요.");
        }
        userItemRepository.save(UserItem.builder()
                .user(u).item(item).quantity(1).equipped(false).source("ADMIN").build());
        adminLogService.record(adminUserId, "USER_ITEM_GRANT", "user#" + userId,
                item.getName() + " (" + item.getItemKey() + ") 지급 / 사유: " + reason, ip);
        return detail(userId);
    }

    @Transactional
    public UserDetail revokeItem(Long adminUserId, Long userId, Long itemId, String reason, String ip) {
        findUser(userId);
        String why = AdminSupport.text(reason, "사유", 200, true);
        UserItem ui = userItemRepository.findByUserIdAndItemId(userId, itemId)
                .orElseThrow(() -> new IllegalArgumentException("이 유저가 가진 아이템이 아니에요."));
        Item item = ui.getItem();
        boolean wasEquipped = Boolean.TRUE.equals(ui.getEquipped());
        userItemRepository.delete(ui);
        // 착용 중이었으면 착용 행이 없어져 기본 이펙트(불꽃 베기) 착용으로 돌아감 (ItemService 규칙)
        adminLogService.record(adminUserId, "USER_ITEM_REVOKE", "user#" + userId,
                item.getName() + " (" + item.getItemKey() + ") 회수"
                        + (wasEquipped ? ", 착용 중이었음 → 기본 이펙트" : "") + " / 사유: " + why, ip);
        return detail(userId);
    }

    // ── 공통 ──

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("유저를 찾을 수 없어요."));
    }

    private static UserRow row(User u, LocalDateTime lastTokenAt) {
        boolean guestKind = (u.isGuest() || u.isUnlinked()) && u.getStatus() != UserStatus.DELETED;
        String kind = u.isWithdrawPending() ? "PENDING" : u.isAnonymized() ? "DONE" : guestKind ? "GUEST" : "REAL";
        String guestType = !guestKind ? null : u.isUnlinked() ? "UNLINKED" : u.isLeftGuest() ? "LEFT" : "GUEST";
        // 마지막 사용 = 로그인·자동 로그인(토큰 새로 받음) 중 늦은 것
        LocalDateTime lastUsed = u.getLastLoginAt();
        if (lastTokenAt != null && (lastUsed == null || lastTokenAt.isAfter(lastUsed))) lastUsed = lastTokenAt;
        if (lastUsed == null) lastUsed = u.getCreatedAt();
        boolean candidate = guestKind && lastUsed != null
                && lastUsed.isBefore(LocalDateTime.now().minusDays(TokenService.GUEST_REFRESH_DAYS));
        LocalDateTime due = u.isWithdrawPending() && u.getDeletedAt() != null
                ? u.getDeletedAt().plusDays(User.WITHDRAW_KEEP_DAYS) : null;
        return new UserRow(u.getId(), u.getNickname(), u.getEmail(), u.getStatus().name(),
                u.getCreatedAt(), u.getLastLoginAt(), u.getTotalSteps(), kind, u.getDeletedAt(), due,
                guestType, guestKind ? u.pairUserId() : null, lastUsed, candidate);
    }
}
