package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "stages")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Stage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;           // 생명의 숲

    private String description;    // 설명

    @Column(nullable = false)
    private int minLevel;          // 입장 가능 최소 레벨

    @Column(nullable = false)
    private int maxLevel;          // 권장 최대 레벨

    @Column(nullable = false)
    private int shoeCoinCost;      // 입장 신발코인 비용

    // 입장에 필요한 누적 걸음수 (기본 0 = 제한 없음)
    @Column(name = "required_steps", nullable = false)
    @Builder.Default
    private long requiredSteps = 0L;

    private String imageKey;       // Flutter 이미지 키

    // 관리자 사이트에서 수정
    public void adminUpdate(String name, String description, int minLevel, int maxLevel,
                            int shoeCoinCost, long requiredSteps, String imageKey) {
        this.name = name;
        this.description = description;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.shoeCoinCost = shoeCoinCost;
        this.requiredSteps = requiredSteps;
        this.imageKey = imageKey;
    }
}