package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.CurrencySource;
import com.holyhabit.holyhabit.entity.CurrencyType;
import com.holyhabit.holyhabit.entity.GameRule;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 관리자 경제: 신발코인 의심 유저 (2026-12-22)
 * 신발코인은 유저가 적은 운동 세트 수로 주므로(1회짜리 세트도 1개) 기록 모양으로 찾음. 찾기만 하고 막지는 않음
 * ① 상한 채운 날: 기간 안에 운동·걸음 코인이 하루 상한까지 찬 날 수
 * ② 가짜 같은 세트: 기간 안 운동 기록의 본 세트 중 1회 이하 비율 (0kg은 맨몸 운동도 있어 참고로만)
 * ③ 너무 빠름: 그날 첫 운동 코인부터 상한이 찰 때까지 걸린 시간 (가장 짧은 날)
 * ④ 장부: 지금 가진 양 ≠ 재화 기록(currency_logs) 합. 관리자 사이트 조정은 기록에 안 남아서 '관리자 조정 있음'으로 따로 표시
 */
@Service
@RequiredArgsConstructor
public class AdminCoinSuspectService {

    private final EntityManager em;

    // 의심 기준 (화면에도 같이 보냄)
    public static final double CAP_DAYS_RATE = 0.8;   // 코인 받은 날의 80% 이상 상한
    public static final double ONE_REP_RATE = 0.5;    // 본 세트의 50% 이상이 1회 이하
    public static final int FAST_MINUTES = 5;          // 상한까지 5분 이하

    public record Suspect(Long userId, String nickname, String status, int score, List<String> flags,
                          long coinDays, long capDays, Integer fastestCapMinutes, long fastCapDays,
                          long sets, long oneRepSets, long zeroKgSets,
                          int coinNow, long coinLedger, int goldNow, long goldLedger, boolean adminAdjusted) {}

    public record Suspects(int days, int cap, double capDaysRate, double oneRepRate, int fastMinutes,
                           List<Suspect> users) {}

    @Transactional(readOnly = true)
    public Suspects suspects(int days) {
        int d = Math.max(1, Math.min(days, 90));
        int cap = GameRule.DAILY_COIN.get();
        LocalDateTime from = LocalDate.now().minusDays(d - 1L).atStartOfDay();

        // 운동·걸음 코인 (하루 상한에 들어가는 것만), 시간순
        Map<Long, Map<LocalDate, List<Object[]>>> grants = new HashMap<>();
        em.createQuery("SELECT cl.user.id, cl.createdAt, cl.amount, cl.source FROM CurrencyLog cl " +
                        "WHERE cl.currencyType = :coin AND cl.amount > 0 AND cl.source IN :src AND cl.createdAt >= :f " +
                        "ORDER BY cl.createdAt", Object[].class)
                .setParameter("coin", CurrencyType.SHOE_COIN)
                .setParameter("src", List.of(CurrencySource.WORKOUT, CurrencySource.STEP))
                .setParameter("f", from).getResultList()
                .forEach(r -> grants.computeIfAbsent((Long) r[0], k -> new TreeMap<>())
                        .computeIfAbsent(((LocalDateTime) r[1]).toLocalDate(), k -> new ArrayList<>()).add(r));
        if (grants.isEmpty()) return new Suspects(d, cap, CAP_DAYS_RATE, ONE_REP_RATE, FAST_MINUTES, List.of());
        Set<Long> ids = grants.keySet();

        // 기간 안 운동 기록의 본 세트 (드롭세트 제외)
        Map<Long, long[]> sets = new HashMap<>(); // [전체, 1회 이하, 0kg]
        em.createQuery("SELECT s.workoutLog.user.id, s.reps, s.weightKg FROM WorkoutSet s " +
                        "WHERE s.workoutLog.user.id IN :ids AND s.workoutLog.loggedAt >= :f AND s.isDropset = false",
                        Object[].class)
                .setParameter("ids", ids).setParameter("f", from).getResultList()
                .forEach(r -> {
                    long[] a = sets.computeIfAbsent((Long) r[0], k -> new long[3]);
                    a[0]++;
                    Integer reps = (Integer) r[1];
                    if (reps == null || reps <= 1) a[1]++;
                    BigDecimal w = (BigDecimal) r[2];
                    if (w == null || w.signum() == 0) a[2]++;
                });

        // 장부: 전체 기간 재화 기록 합
        Map<String, Long> ledger = new HashMap<>();
        em.createQuery("SELECT cl.user.id, cl.currencyType, SUM(cl.amount) FROM CurrencyLog cl " +
                        "WHERE cl.user.id IN :ids GROUP BY cl.user.id, cl.currencyType", Object[].class)
                .setParameter("ids", ids).getResultList()
                .forEach(r -> ledger.put(r[0] + "/" + r[1], ((Number) r[2]).longValue()));
        Map<Long, int[]> now = new HashMap<>();
        em.createQuery("SELECT uc.user.id, uc.gold, uc.shoeCoin FROM UserCurrency uc WHERE uc.user.id IN :ids",
                        Object[].class)
                .setParameter("ids", ids).getResultList()
                .forEach(r -> now.put((Long) r[0], new int[]{(Integer) r[1], (Integer) r[2]}));
        Set<String> adjusted = new HashSet<>(em.createQuery(
                        "SELECT DISTINCT l.target FROM AdminLog l WHERE l.action = 'USER_CURRENCY'", String.class)
                .getResultList());

        Map<Long, Object[]> users = new HashMap<>();
        em.createQuery("SELECT u.id, u.nickname, u.status, u.providerId FROM User u WHERE u.id IN :ids", Object[].class)
                .setParameter("ids", ids).getResultList().forEach(r -> users.put((Long) r[0], r));

        List<Suspect> list = new ArrayList<>();
        for (var e : grants.entrySet()) {
            Long id = e.getKey();
            Object[] u = users.get(id);
            if (u == null || (u[3] != null && u[3].toString().startsWith("deleted-"))) continue;

            long coinDays = e.getValue().size(), capDays = 0, fastDays = 0;
            Integer fastest = null;
            for (List<Object[]> day : e.getValue().values()) {
                int sum = 0;
                LocalDateTime first = null;
                for (Object[] g : day) {
                    if (first == null && g[3] == CurrencySource.WORKOUT) first = (LocalDateTime) g[1];
                    sum += (Integer) g[2];
                    if (sum >= cap) {
                        capDays++;
                        if (first != null) {
                            int min = (int) Duration.between(first, (LocalDateTime) g[1]).toMinutes();
                            if (fastest == null || min < fastest) fastest = min;
                            if (min <= FAST_MINUTES) fastDays++;
                        }
                        break;
                    }
                }
            }
            long[] s = sets.getOrDefault(id, new long[3]);
            int[] n = now.getOrDefault(id, new int[2]);
            long goldLedger = ledger.getOrDefault(id + "/" + CurrencyType.GOLD, 0L);
            long coinLedger = ledger.getOrDefault(id + "/" + CurrencyType.SHOE_COIN, 0L);
            boolean adminAdj = adjusted.contains("user#" + id);

            List<String> flags = new ArrayList<>();
            if (capDays >= 3 && capDays >= coinDays * CAP_DAYS_RATE) flags.add("CAP");
            if (s[0] >= 10 && s[1] >= s[0] * ONE_REP_RATE) flags.add("ONE_REP");
            if (fastDays > 0) flags.add("FAST");
            if (!adminAdj && (n[0] != goldLedger || n[1] != coinLedger)) flags.add("LEDGER");

            list.add(new Suspect(id, (String) u[1], u[2].toString(), flags.size(), flags,
                    coinDays, capDays, fastest, fastDays, s[0], s[1], s[2],
                    n[1], coinLedger, n[0], goldLedger, adminAdj));
        }
        list.sort(Comparator.comparingInt(Suspect::score).reversed()
                .thenComparing(Comparator.comparingLong(Suspect::capDays).reversed())
                .thenComparing(Suspect::userId));
        return new Suspects(d, cap, CAP_DAYS_RATE, ONE_REP_RATE, FAST_MINUTES,
                list.size() > 200 ? list.subList(0, 200) : list);
    }
}
