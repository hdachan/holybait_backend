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
    private int minLevel;          // 예전 입장 레벨 (지금은 안 씀: 앞 스테이지를 이기면 열림)

    @Column(nullable = false)
    private int maxLevel;          // 권장 레벨 (표시용)

    @Column(nullable = false)
    private int shoeCoinCost;      // 입장 신발코인 비용

    // 예전 입장 조건: 누적 걸음수 (지금은 안 씀)
    @Column(name = "required_steps", nullable = false)
    @Builder.Default
    private long requiredSteps = 0L;

    private String imageKey;       // Flutter 이미지 키

    // 화면에 보이는 번호 (예: 1-1). null = 예전 구역
    @Column(name = "code", length = 10)
    private String code;

    // 흔한 재료 보상 (이기면 / 지면). null = 없음
    @Column(name = "material_win")
    private Integer materialWin;

    @Column(name = "material_lose")
    private Integer materialLose;

    // 조각: 이겼을 때 나올 확률(0.05 = 5%)과 종류(items.item_key, 쉼표로 여러 개면 그중 랜덤 1개). null = 안 나옴
    @Column(name = "piece_chance")
    private Double pieceChance;

    @Column(name = "piece_keys", length = 255)
    private String pieceKeys;

    // 배틀 맵 크기 (줄 × 칸). null = 3
    @Column(name = "map_rows")
    private Integer mapRows;

    @Column(name = "map_cols")
    private Integer mapCols;

    // 관리자 사이트에서 수정
    public void adminUpdate(String name, String description, int minLevel, int maxLevel,
                            int shoeCoinCost, long requiredSteps, String imageKey,
                            String code, Integer materialWin, Integer materialLose,
                            Double pieceChance, String pieceKeys, Integer mapRows, Integer mapCols) {
        this.name = name;
        this.description = description;
        this.minLevel = minLevel;
        this.maxLevel = maxLevel;
        this.shoeCoinCost = shoeCoinCost;
        this.requiredSteps = requiredSteps;
        this.imageKey = imageKey;
        this.code = code;
        this.materialWin = materialWin;
        this.materialLose = materialLose;
        this.pieceChance = pieceChance;
        this.pieceKeys = pieceKeys;
        this.mapRows = mapRows;
        this.mapCols = mapCols;
    }

    // 관리자: 맵 크기만 바꾸기 (몬스터 화면에서)
    public void changeMapSize(int size) {
        this.mapRows = size;
        this.mapCols = size;
    }
}
