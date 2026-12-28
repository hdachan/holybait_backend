package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.RateLimitBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface RateLimitBlockRepository extends JpaRepository<RateLimitBlock, Long> {

    List<RateLimitBlock> findTop200ByOrderByIdDesc();

    long countByStartedAtAfter(LocalDateTime from);

    // 창이 끝났을 때 최종 횟수로 한 번 고침
    @Modifying
    @Transactional
    @Query("UPDATE RateLimitBlock b SET b.hitCount = :hits, b.lastAt = :lastAt WHERE b.id = :id")
    int updateHits(Long id, int hits, LocalDateTime lastAt);

    @Modifying
    @Transactional
    @Query("DELETE FROM RateLimitBlock b WHERE b.startedAt < :cutoff")
    int deleteOlderThan(LocalDateTime cutoff);
}
