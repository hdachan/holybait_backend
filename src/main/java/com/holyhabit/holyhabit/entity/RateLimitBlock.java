package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 요청 횟수 제한에 걸린 기록 (2026-12-26)
 * - 1분 창(window)마다 처음 막힐 때 1줄 INSERT, 창이 끝나면 hit_count 를 최종값으로 UPDATE
 * - 로그인한 사람은 user_id 만, 로그인 전(로그인·재발급 연타)만 ip 저장 (보안 목적)
 * - 90일 지나면 자동 삭제 (RateLimitService.cleanup)
 */
@Entity
@Table(name = "rate_limit_blocks", indexes = @Index(name = "idx_rate_limit_started", columnList = "started_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class RateLimitBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // login / holly / all
    @Column(nullable = false, length = 10)
    private String bucket;

    @Column(name = "user_id")
    private Long userId;

    @Column(length = 45)
    private String ip;

    // 막힌 요청의 주소 (쿼리 없이)
    @Column(length = 200)
    private String path;

    // 그때 기준 (1분에 N번)
    @Column(name = "limit_count", nullable = false)
    private Integer limitCount;

    // 그 1분 동안 들어온 총 횟수
    @Column(name = "hit_count", nullable = false)
    private Integer hitCount;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "last_at", nullable = false)
    private LocalDateTime lastAt;
}
