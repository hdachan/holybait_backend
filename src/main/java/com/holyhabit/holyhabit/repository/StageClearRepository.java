package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.StageClear;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Set;

public interface StageClearRepository extends JpaRepository<StageClear, Long> {

    @Query("SELECT c.stageId FROM StageClear c WHERE c.userId = :userId")
    Set<Long> findStageIdsByUserId(Long userId);
}
