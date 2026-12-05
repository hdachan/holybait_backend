package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.DailyCount;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.Stats;
import com.holyhabit.holyhabit.entity.LoginHistory;
import com.holyhabit.holyhabit.entity.UserStatus;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 관리자 사이트: 현황 숫자 (2026-12-05)
 * '오늘' = 서버 시간대 기준 (운영 JVM 은 Asia/Seoul, CLAUDE.md 8번)
 * 참고: 구글 로그인 수는 "로그인 버튼을 누른 횟수"라 저장된 토큰으로 자동 로그인한 사람은 빠짐
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private final EntityManager em;

    @Transactional(readOnly = true)
    public Stats stats() {
        LocalDate today = LocalDate.now();
        LocalDateTime start = today.atStartOfDay();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (UserStatus s : UserStatus.values()) byStatus.put(s.name(), 0L);
        em.createQuery("SELECT u.status, COUNT(u) FROM User u GROUP BY u.status", Object[].class)
                .getResultList().forEach(r -> byStatus.put(((UserStatus) r[0]).name(), (Long) r[1]));

        long signupsToday = count("SELECT COUNT(u) FROM User u WHERE u.createdAt >= :t", start);
        long loginsToday = em.createQuery(
                        "SELECT COUNT(DISTINCT l.user.id) FROM LoginHistory l WHERE l.createdAt >= :t AND l.status = :s",
                        Long.class)
                .setParameter("t", start).setParameter("s", LoginHistory.LoginStatus.SUCCESS)
                .getSingleResult();
        long workoutUsers = count("SELECT COUNT(DISTINCT w.user.id) FROM WorkoutLog w WHERE w.loggedAt >= :t", start);
        long workoutLogs = count("SELECT COUNT(w) FROM WorkoutLog w WHERE w.loggedAt >= :t", start);
        long battles = count("SELECT COUNT(b) FROM Battle b WHERE b.createdAt >= :t", start);
        long stepUsers = count("SELECT COUNT(DISTINCT s.user.id) FROM StepLog s WHERE s.createdAt >= :t", start);

        // 최근 14일 가입 수 (오늘 포함)
        LocalDate from = today.minusDays(13);
        Map<LocalDate, Long> perDay = new TreeMap<>();
        for (int i = 0; i < 14; i++) perDay.put(from.plusDays(i), 0L);
        em.createQuery("SELECT u.createdAt FROM User u WHERE u.createdAt >= :t", LocalDateTime.class)
                .setParameter("t", from.atStartOfDay()).getResultList()
                .forEach(t -> perDay.merge(t.toLocalDate(), 1L, Long::sum));
        List<DailyCount> signups = perDay.entrySet().stream()
                .map(e -> new DailyCount(e.getKey(), e.getValue())).toList();

        return new Stats(byStatus, signupsToday, loginsToday, workoutUsers, workoutLogs, battles,
                stepUsers, signups, LocalDateTime.now());
    }

    private long count(String jpql, LocalDateTime start) {
        return em.createQuery(jpql, Long.class).setParameter("t", start).getSingleResult();
    }
}
