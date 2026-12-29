package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.ErrorLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ErrorLogRepository extends JpaRepository<ErrorLog, Long> {

    Optional<ErrorLog> findByFingerprint(String fingerprint);

    List<ErrorLog> findTop200ByOrderByLastAtDesc();

    @Query("SELECT COUNT(e) FROM ErrorLog e WHERE e.checkedAt IS NULL OR e.lastAt > e.checkedAt")
    long countNew();

    @Query("SELECT e FROM ErrorLog e WHERE e.checkedAt IS NULL OR e.lastAt > e.checkedAt")
    List<ErrorLog> findAllNew();

    @Modifying
    @Query("DELETE FROM ErrorLog e WHERE e.lastAt < :cutoff")
    int deleteOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
