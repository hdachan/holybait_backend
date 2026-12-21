package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.StageClear;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface StageClearRepository extends JpaRepository<StageClear, Long> {

    @Query("SELECT c.stageId FROM StageClear c WHERE c.userId = :userId")
    Set<Long> findStageIdsByUserId(Long userId);

    // 이긴 스테이지 번호 (1-1 …)
    @Query("SELECT s.code FROM StageClear c JOIN Stage s ON s.id = c.stageId " +
            "WHERE c.userId = :userId AND s.code IS NOT NULL")
    Set<String> findStageCodesByUserId(Long userId);
}
