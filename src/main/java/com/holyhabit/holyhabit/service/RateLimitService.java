package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.AppSetting;
import com.holyhabit.holyhabit.entity.RateLimitBlock;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.repository.AppSettingRepository;
import com.holyhabit.holyhabit.repository.RateLimitBlockRepository;
import com.holyhabit.holyhabit.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * 요청 횟수 제한 (2026-12-24 → 2026-12-26 관리자 기록·기준 바꾸기)
 *
 * 방식 = Fixed Window Counter (1분 창)
 * - 요청마다 세는 건 JVM 메모리(ConcurrentHashMap.compute = 키 단위 원자적), DB는 안 건드림
 * - 한 창에서 처음 기준을 넘는 순간에만 rate_limit_blocks 에 1줄 INSERT
 * - 창이 끝나면 1분마다 도는 flush 가 최종 횟수로 UPDATE 1번 하고 메모리에서 지움
 * - 서버 1대 기준 (늘리면 Redis 로 옮겨야 함). 서버가 꺼지면 메모리 횟수는 사라짐(INSERT 줄은 남음)
 *
 * 기준 숫자는 app_settings rate.login / rate.holly / rate.all (없으면 기본값), 관리자에서 바꾸면 바로 적용
 */
@Slf4j
@Service
public class RateLimitService {

    public static final long WINDOW_MS = 60_000;
    static final int KEEP_DAYS = 90;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    public enum Bucket {
        LOGIN("login", "로그인·토큰 재발급", "IP마다", 20, 5),
        HOLLY("holly", "홀리 채팅", "계정마다", 30, 5),
        ALL("all", "나머지 전부", "계정마다 (로그인 전이면 IP마다)", 300, 60);

        public final String key;
        public final String label;
        public final String basis;
        public final int defaultLimit;
        public final int min;

        Bucket(String key, String label, String basis, int defaultLimit, int min) {
            this.key = key;
            this.label = label;
            this.basis = basis;
            this.defaultLimit = defaultLimit;
            this.min = min;
        }

        String settingKey() {
            return "rate." + key;
        }

        static Bucket of(String key) {
            for (Bucket b : values()) if (b.key.equals(key)) return b;
            return null;
        }
    }

    static final int MAX = 100_000;

    /** 한 사람·한 기준의 1분 창 */
    static final class Window {
        final long start;
        final Bucket bucket;
        final Long userId;
        final String ip;
        int count;
        long last;
        String path;
        volatile Long rowId;
        final AtomicBoolean recorded = new AtomicBoolean();

        Window(long start, Bucket bucket, Long userId, String ip) {
            this.start = start;
            this.bucket = bucket;
            this.userId = userId;
            this.ip = ip;
        }
    }

    private final RateLimitBlockRepository blockRepository;
    private final AppSettingRepository appSettingRepository;
    private final UserRepository userRepository;
    private final AdminLogService adminLogService;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Map<Bucket, Integer> limits = new EnumMap<>(Bucket.class);

    public RateLimitService(RateLimitBlockRepository blockRepository, AppSettingRepository appSettingRepository,
                            UserRepository userRepository, AdminLogService adminLogService) {
        this.blockRepository = blockRepository;
        this.appSettingRepository = appSettingRepository;
        this.userRepository = userRepository;
        this.adminLogService = adminLogService;
        for (Bucket b : Bucket.values()) limits.put(b, b.defaultLimit);
    }

    @PostConstruct
    void load() {
        for (Bucket b : Bucket.values()) {
            String v = appSettingRepository.findById(b.settingKey()).map(AppSetting::getValue).orElse(null);
            if (v == null) continue;
            try {
                int n = Integer.parseInt(v.trim());
                if (n >= b.min && n <= MAX) limits.put(b, n);
                else log.warn("횟수 제한 {} 값이 범위 밖이라 기본값 {} 사용", b.settingKey(), b.defaultLimit);
            } catch (NumberFormatException e) {
                log.warn("횟수 제한 {} 값이 잘못돼 기본값 {} 사용", b.settingKey(), b.defaultLimit);
            }
        }
    }

    public int limitOf(Bucket b) {
        return limits.get(b);
    }

    /**
     * 요청 1번. 통과면 true, 막히면 false.
     * userId 가 있으면 계정 기준, 없으면 IP 기준. IP 는 로그인 전일 때만 기록에 남김
     */
    public boolean hit(Bucket bucket, Long userId, String ip, String path, long now) {
        String who = userId != null ? "u:" + userId : "ip:" + ip;
        Window w = windows.compute(bucket.key + "|" + who, (k, old) -> {
            Window cur = (old == null || now - old.start >= WINDOW_MS)
                    ? new Window(now, bucket, userId, userId == null ? ip : null) : old;
            cur.count++;
            cur.last = now;
            cur.path = path;
            return cur;
        });
        int limit = limitOf(bucket);
        if (w.count <= limit) return true;
        // 이 창에서 처음 막힐 때만 1줄 (여러 스레드가 동시에 와도 한 번)
        if (w.recorded.compareAndSet(false, true)) {
            log.warn("요청 횟수 초과 bucket={} {}", bucket.key, userId != null ? "userId=" + userId : "ip");
            try {
                w.rowId = blockRepository.save(RateLimitBlock.builder()
                        .bucket(bucket.key).userId(userId).ip(w.ip)
                        .path(cut(path, 200)).limitCount(limit).hitCount(w.count)
                        .startedAt(time(w.start)).lastAt(time(now)).build()).getId();
            } catch (Exception e) {
                log.warn("횟수 제한 기록 저장 실패: {}", e.getMessage());
            }
        }
        return false;
    }

    /** 끝난 창: 기록이 있으면 최종 횟수로 고치고 메모리에서 지움 */
    @Scheduled(fixedDelay = WINDOW_MS)
    public void flush() {
        flush(System.currentTimeMillis());
    }

    void flush(long now) {
        for (Map.Entry<String, Window> e : windows.entrySet()) {
            Window w = e.getValue();
            if (now - w.start < WINDOW_MS) continue;
            if (!windows.remove(e.getKey(), w)) continue;
            if (w.rowId != null) {
                try {
                    blockRepository.updateHits(w.rowId, w.count, time(w.last));
                } catch (Exception ex) {
                    log.warn("횟수 제한 기록 고치기 실패: {}", ex.getMessage());
                }
            }
        }
    }

    // 매일 03:50, 90일 지난 기록 삭제 (처리방침 접속 로그 3개월)
    @Scheduled(cron = "0 50 3 * * *", zone = "Asia/Seoul")
    public void cleanup() {
        int n = blockRepository.deleteOlderThan(LocalDateTime.now(KST).minusDays(KEEP_DAYS));
        if (n > 0) log.info("횟수 제한 기록 {}줄 삭제 (90일 지남)", n);
    }

    // ══════════ 관리자 ══════════

    public record Rule(String bucket, String label, String basis, int limit, int defaultLimit, int min) {}

    public record BlockView(Long id, String bucket, String bucketLabel, Long userId, String nickname, String ip,
                            String path, int limitCount, int hitCount, LocalDateTime startedAt,
                            LocalDateTime lastAt, boolean live) {}

    public record View(List<Rule> rules, List<BlockView> blocks, long today, long week, int keepDays) {}

    public record Update(Integer login, Integer holly, Integer all, String reason) {}

    public View view() {
        List<Rule> rules = Arrays.stream(Bucket.values())
                .map(b -> new Rule(b.key, b.label, b.basis, limitOf(b), b.defaultLimit, b.min)).toList();
        List<RateLimitBlock> rows = blockRepository.findTop200ByOrderByIdDesc();
        Set<Long> ids = rows.stream().map(RateLimitBlock::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, User::getNickname, (a, b) -> a));
        // 아직 끝나지 않은 창은 메모리의 지금 횟수를 보여 줌
        Map<Long, Window> live = new HashMap<>();
        for (Window w : windows.values()) if (w.rowId != null) live.put(w.rowId, w);
        List<BlockView> blocks = rows.stream().map(r -> {
            Window w = live.get(r.getId());
            Bucket b = Bucket.of(r.getBucket());
            return new BlockView(r.getId(), r.getBucket(), b != null ? b.label : r.getBucket(),
                    r.getUserId(), r.getUserId() != null ? names.get(r.getUserId()) : null, r.getIp(), r.getPath(),
                    r.getLimitCount(), w != null ? w.count : r.getHitCount(), r.getStartedAt(),
                    w != null ? time(w.last) : r.getLastAt(), w != null);
        }).toList();
        LocalDateTime todayStart = LocalDateTime.now(KST).toLocalDate().atStartOfDay();
        return new View(rules, blocks,
                blockRepository.countByStartedAtAfter(todayStart),
                blockRepository.countByStartedAtAfter(todayStart.minusDays(6)), KEEP_DAYS);
    }

    public View update(Long adminUserId, Update body, String ipAddress) {
        Map<Bucket, Integer> next = new EnumMap<>(limits);
        put(next, Bucket.LOGIN, body.login());
        put(next, Bucket.HOLLY, body.holly());
        put(next, Bucket.ALL, body.all());
        AdminSupport.Diff diff = new AdminSupport.Diff();
        for (Bucket b : Bucket.values()) diff.add(b.label, limits.get(b), next.get(b));
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        String reason = AdminSupport.text(body.reason(), "사유", 200, false);
        for (Bucket b : Bucket.values()) {
            String v = String.valueOf(next.get(b));
            appSettingRepository.findById(b.settingKey()).ifPresentOrElse(
                    s -> {
                        s.change(v, adminUserId);
                        appSettingRepository.save(s);
                    },
                    () -> appSettingRepository.save(AppSetting.builder()
                            .key(b.settingKey()).value(v).updatedBy(adminUserId).build()));
        }
        limits.putAll(next);
        adminLogService.record(adminUserId, "RATE_LIMIT_UPDATE", "app_settings",
                diff + (reason != null ? " / 사유: " + reason : ""), ipAddress);
        return view();
    }

    private static void put(Map<Bucket, Integer> m, Bucket b, Integer v) {
        if (v == null) return;
        if (v < b.min || v > MAX) {
            throw new IllegalArgumentException(b.label + "는 " + b.min + "~" + MAX + " 사이로 적어 주세요.");
        }
        m.put(b, v);
    }

    private static LocalDateTime time(long ms) {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), KST);
    }

    private static String cut(String s, int n) {
        return s == null || s.length() <= n ? s : s.substring(0, n);
    }

    int windowCount() {
        return windows.size();
    }
}
