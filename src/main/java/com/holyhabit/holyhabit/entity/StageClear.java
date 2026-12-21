package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// 유저가 이긴 스테이지 (처음 이겼을 때 1번만 저장) → 다음 스테이지 열기
@Entity
@Table(name = "stage_clears",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "stage_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StageClear {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "stage_id", nullable = false)
    private Long stageId;

    @Column(name = "cleared_at", nullable = false)
    private LocalDateTime clearedAt;

    public StageClear(Long userId, Long stageId) {
        this.userId = userId;
        this.stageId = stageId;
        this.clearedAt = LocalDateTime.now();
    }
}
