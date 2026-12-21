package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.BattleLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

// 예전 방식 배틀의 턴 기록. 새 배틀은 쓰지 않고, 남은 행 정리에만 사용 (battle_logs 표를 지울 때 같이 삭제)
public interface BattleLogRepository extends JpaRepository<BattleLog, Long> {

    // 스케줄러용 — 미수령 7일 지난 배틀의 로그 삭제
    @Modifying
    @Transactional
    @Query("""
        DELETE FROM BattleLog bl
        WHERE bl.battle.id IN (
            SELECT b.id FROM Battle b
            WHERE b.rewardsClaimed = false
            AND b.createdAt < :cutoff
        )
        """)
    int deleteLogsOfExpiredPendingBattles(LocalDateTime cutoff);
}