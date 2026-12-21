package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.entity.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 관리자 사이트: 통계 (2026-12-05) — 모두 읽기 전용
 * - 밸런스: 몬스터별 승패 (배틀은 30일 뒤 지워지고, 포기한 배틀은 바로 지워져서 빠짐)
 * - 경제: 골드·신발코인 총량, 최근 7일 들어오고 나간 양, 하루 상한 채운 사람
 * - 걸음 의심: 하루 걸음이 아주 많은 사람
 * - 퀘스트 완료율
 * '오늘'·날짜는 서버 시간대 기준 (운영 JVM Asia/Seoul)
 */
@Service
@RequiredArgsConstructor
public class AdminInsightService {

    private final EntityManager em;

    // ══════════ 밸런스 ══════════

    @Transactional(readOnly = true)
    public Balance balance(int days) {
        int d = Math.max(1, Math.min(days, 30));
        LocalDateTime t = LocalDate.now().minusDays(d - 1L).atStartOfDay();

        Map<Long, long[]> counts = new HashMap<>(); // {wins, losses, unclaimed}
        em.createQuery("SELECT b.monster.id, b.result, COUNT(b), " +
                        "SUM(CASE WHEN b.rewardsClaimed = false THEN 1 ELSE 0 END) " +
                        "FROM Battle b WHERE b.createdAt >= :t AND b.result IS NOT NULL " +
                        "GROUP BY b.monster.id, b.result", Object[].class)
                .setParameter("t", t).getResultList().forEach(r -> {
                    long[] c = counts.computeIfAbsent((Long) r[0], k -> new long[3]);
                    long n = ((Number) r[2]).longValue();
                    if (r[1] == BattleResult.WIN) c[0] += n;
                    else c[1] += n;
                    c[2] += r[3] == null ? 0 : ((Number) r[3]).longValue();
                });

        Map<Long, Object[]> players = new HashMap<>();
        em.createQuery("SELECT b.monster.id, COUNT(DISTINCT b.user.id), AVG(b.playerMaxHp), AVG(b.playerAtk), " +
                        "AVG(b.playerDef) FROM Battle b WHERE b.createdAt >= :t AND b.result IS NOT NULL " +
                        "GROUP BY b.monster.id", Object[].class)
                .setParameter("t", t).getResultList().forEach(r -> players.put((Long) r[0], r));

        List<MonsterBalance> list = em.createQuery(
                        "SELECT m FROM Monster m JOIN FETCH m.stage ORDER BY m.stage.id, m.level, m.id", Monster.class)
                .getResultList().stream().map(m -> {
                    long[] c = counts.getOrDefault(m.getId(), new long[3]);
                    Object[] p = players.get(m.getId());
                    return new MonsterBalance(m.getId(), m.getName(), m.getLevel(), m.getHp(), m.getAtk(), m.getDef(),
                            m.getStage().getId(), m.getStage().getName(),
                            c[0] + c[1], c[0], c[1], c[2],
                            p == null ? 0 : ((Number) p[1]).longValue(),
                            p == null ? null : toDouble(p[2]),
                            p == null ? null : toDouble(p[3]),
                            p == null ? null : toDouble(p[4]));
                }).toList();
        return new Balance(d, list);
    }

    // ══════════ 경제 ══════════

    @Transactional(readOnly = true)
    public Economy economy() {
        Object[] totals = em.createQuery("SELECT COALESCE(SUM(uc.gold), 0), COALESCE(SUM(uc.shoeCoin), 0), COUNT(uc) " +
                        "FROM UserCurrency uc WHERE uc.user.status <> :deleted", Object[].class)
                .setParameter("deleted", UserStatus.DELETED).getSingleResult();

        LocalDate today = LocalDate.now();
        LocalDateTime todayStart = today.atStartOfDay();
        int cap = CurrencyService.DAILY_SHOE_COIN_CAP;

        List<Long> earnedToday = em.createQuery("SELECT SUM(cl.amount) FROM CurrencyLog cl " +
                        "WHERE cl.currencyType = :coin AND cl.amount > 0 AND cl.createdAt >= :t GROUP BY cl.user.id", Long.class)
                .setParameter("coin", CurrencyType.SHOE_COIN).setParameter("t", todayStart).getResultList();
        long coinUsers = earnedToday.size();
        long capUsers = earnedToday.stream().filter(v -> v != null && v >= cap).count();

        List<EconomyDay> days = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            LocalDateTime from = day.atStartOfDay();
            LocalDateTime to = day.plusDays(1).atStartOfDay();
            Map<String, Long> sum = new HashMap<>();
            em.createQuery("SELECT cl.currencyType, cl.source, SUM(cl.amount) FROM CurrencyLog cl " +
                            "WHERE cl.createdAt >= :f AND cl.createdAt < :to GROUP BY cl.currencyType, cl.source", Object[].class)
                    .setParameter("f", from).setParameter("to", to).getResultList()
                    .forEach(r -> sum.put(r[0] + "/" + r[1], ((Number) r[2]).longValue()));
            Object[] gacha = em.createQuery("SELECT COUNT(cl), COALESCE(SUM(cl.amount), 0) FROM CurrencyLog cl " +
                            "WHERE cl.currencyType = :gold AND cl.source = :spend AND cl.amount = :cost " +
                            "AND cl.createdAt >= :f AND cl.createdAt < :to", Object[].class)
                    .setParameter("gold", CurrencyType.GOLD).setParameter("spend", CurrencySource.SPEND)
                    .setParameter("cost", -ShopService.GACHA_COST)
                    .setParameter("f", from).setParameter("to", to).getSingleResult();
            long gachaCount = ((Number) gacha[0]).longValue();
            long gachaGold = -((Number) gacha[1]).longValue();
            long goldSpent = -sum.getOrDefault("GOLD/SPEND", 0L);
            days.add(new EconomyDay(day,
                    sum.getOrDefault("SHOE_COIN/WORKOUT", 0L),
                    sum.getOrDefault("SHOE_COIN/STEP", 0L),
                    -sum.getOrDefault("SHOE_COIN/SPEND", 0L),
                    sum.getOrDefault("GOLD/BATTLE", 0L),
                    sum.getOrDefault("GOLD/QUEST", 0L),
                    gachaGold,
                    Math.max(0, goldSpent - gachaGold),
                    gachaCount));
        }

        return new Economy(((Number) totals[0]).longValue(), ((Number) totals[1]).longValue(),
                ((Number) totals[2]).longValue(), coinUsers, capUsers, cap, ShopService.GACHA_COST,
                days, holders("uc.gold"), holders("uc.shoeCoin"));
    }

    private List<Holder> holders(String field) {
        return em.createQuery("SELECT u.id, u.nickname, " + field + " FROM UserCurrency uc JOIN uc.user u " +
                        "WHERE u.status <> :deleted ORDER BY " + field + " DESC, u.id", Object[].class)
                .setParameter("deleted", UserStatus.DELETED).setMaxResults(10).getResultList().stream()
                .map(r -> new Holder((Long) r[0], (String) r[1], ((Number) r[2]).longValue()))
                .toList();
    }

    // ══════════ 걸음 의심 ══════════

    @Transactional(readOnly = true)
    public StepSuspects stepSuspects(int days, int minSteps) {
        int d = Math.max(1, Math.min(days, 365));
        int cap = StepService.MAX_DAILY_STEPS;
        int min = Math.max(1, Math.min(minSteps, cap));
        LocalDate from = LocalDate.now().minusDays(d - 1L);

        List<Object[]> rows = em.createQuery("SELECT s.user.id, COUNT(s), " +
                        "SUM(CASE WHEN s.stepCount >= 90000 THEN 1 ELSE 0 END), " +
                        "SUM(CASE WHEN s.stepCount >= :cap THEN 1 ELSE 0 END), MAX(s.stepCount), AVG(s.stepCount) " +
                        "FROM StepLog s WHERE s.loggedDate >= :from GROUP BY s.user.id " +
                        "HAVING MAX(s.stepCount) >= :min", Object[].class)
                .setParameter("cap", cap).setParameter("from", from).setParameter("min", min)
                .getResultList();
        if (rows.isEmpty()) return new StepSuspects(d, min, cap, List.of());

        Map<Long, User> users = new HashMap<>();
        em.createQuery("SELECT u FROM User u WHERE u.id IN :ids", User.class)
                .setParameter("ids", rows.stream().map(r -> (Long) r[0]).toList())
                .getResultList().forEach(u -> users.put(u.getId(), u));

        List<StepSuspect> list = rows.stream().map(r -> {
                    User u = users.get((Long) r[0]);
                    return new StepSuspect((Long) r[0], u == null ? null : u.getNickname(),
                            u == null ? null : u.getStatus().name(),
                            ((Number) r[1]).longValue(), ((Number) r[2]).longValue(), ((Number) r[3]).longValue(),
                            ((Number) r[4]).longValue(), toDouble(r[5]),
                            u == null ? null : u.getTotalSteps());
                })
                .sorted(Comparator.comparingLong(StepSuspect::daysAtCap).reversed()
                        .thenComparing(Comparator.comparingLong(StepSuspect::daysOver90k).reversed())
                        .thenComparing(Comparator.comparingDouble(StepSuspect::avgSteps).reversed()))
                .limit(100)
                .toList();
        return new StepSuspects(d, min, cap, list);
    }

    // ══════════ 퀘스트 완료율 ══════════

    @Transactional(readOnly = true)
    public List<QuestRate> questRates() {
        LocalDateTime t = LocalDate.now().minusDays(6).atStartOfDay();
        Map<Long, long[]> map = new TreeMap<>();
        em.createQuery("SELECT uq.quest.id, uq.status, COUNT(uq) FROM UserQuest uq JOIN uq.quest q " +
                        "WHERE q.type IN ('tutorial', 'achievement') OR uq.createdAt >= :t " +
                        "GROUP BY uq.quest.id, uq.status", Object[].class)
                .setParameter("t", t).getResultList().forEach(r -> {
                    long[] c = map.computeIfAbsent((Long) r[0], k -> new long[3]);
                    long n = ((Number) r[2]).longValue();
                    switch (String.valueOf(r[1])) {
                        case "completed" -> c[1] += n;
                        case "claimed" -> c[2] += n;
                        default -> c[0] += n;
                    }
                });
        return map.entrySet().stream()
                .map(e -> new QuestRate(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2]))
                .toList();
    }

    private static Double toDouble(Object v) {
        return v == null ? null : ((Number) v).doubleValue();
    }
}
