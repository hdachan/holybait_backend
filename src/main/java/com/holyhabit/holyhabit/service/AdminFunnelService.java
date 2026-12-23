package com.holyhabit.holyhabit.service;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 관리자 현황: 단계별로 몇 명이 남았는지 (2026-12-22)
 * 앱 수정 없이 이미 있는 DB 기록으로 셈
 * - 대상: 기간 안에 가입한 사람 (데이터가 지워진 탈퇴 유저 제외, 30일 대기는 포함)
 * - 배틀 기록(battles)은 30일 지나면 지워짐 → 첫 배틀은 스테이지를 깬 기록도 같이 봄
 * - 다시 왔는지는 운동 저장·배틀 날짜로 봄 (로그인 기록은 자동 로그인이 빠져서 안 씀)
 */
@Service
@RequiredArgsConstructor
public class AdminFunnelService {

    private final EntityManager em;

    public record Step(String key, String label, String help, long users) {}
    public record Retention(String label, long base, long users) {}
    public record Funnel(int days, LocalDate from, long signups, List<Step> steps, List<Retention> retention) {}

    /** days = 최근 며칠 가입자 (0 = 전체) */
    @Transactional(readOnly = true)
    public Funnel funnel(int days) {
        LocalDate today = LocalDate.now();
        LocalDate from = days > 0 ? today.minusDays(days - 1L) : null;

        String where = "u.providerId NOT LIKE 'deleted-%'" + (from != null ? " AND u.createdAt >= :t" : "");
        var q = em.createQuery("SELECT u.id, u.createdAt, u.consentCompleted, u.firstEvolvedAt FROM User u WHERE " + where,
                Object[].class);
        if (from != null) q.setParameter("t", from.atStartOfDay());

        Map<Long, LocalDate> joined = new HashMap<>();
        long consent = 0, evolved = 0;
        for (Object[] r : q.getResultList()) {
            joined.put((Long) r[0], ((LocalDateTime) r[1]).toLocalDate());
            if (Boolean.TRUE.equals(r[2])) consent++;
            if (r[3] != null) evolved++;
        }
        Set<Long> ids = joined.keySet();

        Set<Long> routine = idSet("SELECT DISTINCT r.user.id FROM Routine r WHERE r.user.id IN :ids", ids);
        Set<Long> workout = idSet("SELECT DISTINCT w.user.id FROM WorkoutLog w WHERE w.user.id IN :ids", ids);
        Set<Long> battle = idSet("SELECT DISTINCT b.user.id FROM Battle b WHERE b.user.id IN :ids", ids);
        Map<Long, Long> clears = new HashMap<>();
        if (!ids.isEmpty()) {
            em.createQuery("SELECT c.userId, COUNT(DISTINCT c.stageId) FROM StageClear c WHERE c.userId IN :ids GROUP BY c.userId",
                            Object[].class)
                    .setParameter("ids", ids).getResultList()
                    .forEach(r -> clears.put((Long) r[0], (Long) r[1]));
        }
        battle.addAll(clears.keySet());
        long clear4 = clears.values().stream().filter(n -> n >= 4).count();

        List<Step> steps = List.of(
                new Step("signup", "가입", "구글 로그인으로 계정이 만들어짐", ids.size()),
                new Step("consent", "약관 동의", "동의 화면에서 시작하기를 누름", consent),
                new Step("routine", "첫 루틴 만듦", "지금 루틴이 1개 이상 있음 (지운 루틴은 안 셈)", routine.size()),
                new Step("workout", "첫 운동 기록", "운동 기록을 1번 이상 저장 (따라하기 저장은 안 셈)", workout.size()),
                new Step("battle", "첫 배틀", "배틀을 1번 이상 시작했거나 스테이지를 깸", battle.size()),
                new Step("clear1", "첫 스테이지 깸", "스테이지를 1개 이상 이김", clears.size()),
                new Step("clear4", "스테이지 4개 깸", "1번 행성(스테이지 4개)을 끝낸 정도", clear4),
                new Step("evolve", "첫 전직", "캐릭터를 1번 이상 전직", evolved));

        // 마지막으로 활동한 날 (운동 저장 / 배틀 시작)
        Map<Long, LocalDate> last = new HashMap<>();
        lastActive("SELECT w.user.id, MAX(w.loggedAt) FROM WorkoutLog w WHERE w.user.id IN :ids GROUP BY w.user.id", ids, last);
        lastActive("SELECT b.user.id, MAX(b.createdAt) FROM Battle b WHERE b.user.id IN :ids GROUP BY b.user.id", ids, last);

        List<Retention> retention = new ArrayList<>();
        for (int n : new int[]{1, 3, 7, 14, 30}) {
            long base = 0, back = 0;
            for (var e : joined.entrySet()) {
                LocalDate due = e.getValue().plusDays(n);
                if (due.isAfter(today)) continue; // 아직 그날이 안 온 사람은 빼고 셈
                base++;
                LocalDate l = last.get(e.getKey());
                if (l != null && !l.isBefore(due)) back++;
            }
            retention.add(new Retention(n == 1 ? "다음 날에도 옴" : n + "일 뒤에도 옴", base, back));
        }
        return new Funnel(days, from, ids.size(), steps, retention);
    }

    private Set<Long> idSet(String jpql, Set<Long> ids) {
        if (ids.isEmpty()) return new HashSet<>();
        return new HashSet<>(em.createQuery(jpql, Long.class).setParameter("ids", ids).getResultList());
    }

    private void lastActive(String jpql, Set<Long> ids, Map<Long, LocalDate> last) {
        if (ids.isEmpty()) return;
        em.createQuery(jpql, Object[].class).setParameter("ids", ids).getResultList().forEach(r -> {
            if (r[1] == null) return;
            LocalDate d = ((LocalDateTime) r[1]).toLocalDate();
            last.merge((Long) r[0], d, (a, b) -> a.isAfter(b) ? a : b);
        });
    }
}
