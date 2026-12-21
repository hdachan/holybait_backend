package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.Battle;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface BattleRepository extends JpaRepository<Battle, Long> {

    // 처리 중인 배틀 (행 잠금: 카드·보상 버튼을 연달아 눌러도 한 번씩 처리)
    // 예전 방식 배틀(stateJson 없음)은 찾지 않음
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Battle b WHERE b.id = :id AND b.user.id = :userId AND b.stateJson IS NOT NULL")
    Optional<Battle> findForUpdate(Long id, Long userId);

    // 끝내지 않은 배틀 (싸우는 중이거나 보상을 안 받음)
    Optional<Battle> findTopByUserIdAndRewardsClaimedFalseAndStateJsonIsNotNullOrderByCreatedAtDesc(Long userId);

    // 미수령 + 7일 지난 배틀 삭제
    @Modifying
    @Transactional
    @Query("DELETE FROM Battle b WHERE b.rewardsClaimed = false AND b.createdAt < :cutoff")
    int deleteExpiredPendingBattles(LocalDateTime cutoff);

    // 보상 수령 완료 + 30일 지난 배틀 삭제
    @Modifying
    @Transactional
    @Query("DELETE FROM Battle b WHERE b.rewardsClaimed = true AND b.createdAt < :cutoff")
    int deleteOldCompletedBattles(LocalDateTime cutoff);
}