package com.holyhabit.holyhabit.scheduler;

import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserStatus;
import com.holyhabit.holyhabit.service.UserDeletionService;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

// 탈퇴 신청 뒤 30일이 지난 계정의 데이터를 지움 (UserDeletionService)
// 한 명씩 따로 처리 → 한 명이 실패해도 나머지는 지워짐, 실패한 사람은 다음 날 다시
@Slf4j
@Component
@RequiredArgsConstructor
public class WithdrawalCleanupScheduler {

    private final EntityManager em;
    private final UserDeletionService userDeletionService;

    // 매일 새벽 3시 40분
    @Scheduled(cron = "0 40 3 * * *")
    public void deleteExpiredWithdrawals() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(User.WITHDRAW_KEEP_DAYS);
        List<Long> ids = em.createQuery("SELECT u.id FROM User u WHERE u.status = :deleted"
                        + " AND u.deletedAt < :cutoff AND u.providerId NOT LIKE 'deleted-%'", Long.class)
                .setParameter("deleted", UserStatus.DELETED)
                .setParameter("cutoff", cutoff)
                .getResultList();
        int done = 0;
        for (Long id : ids) {
            try {
                userDeletionService.deleteUserData(id);
                done++;
            } catch (Exception e) {
                log.error("[스케줄러] 탈퇴 데이터 삭제 실패 userId={}", id, e);
            }
        }
        log.info("[스케줄러] 탈퇴 30일 지난 계정 정리 — {}명 중 {}명 삭제", ids.size(), done);
    }
}
