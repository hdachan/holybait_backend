package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.Random;

@Entity
@Table(name = "character_stats",
        indexes = {
                @Index(
                        name = "idx_character_stats_user_active",
                        columnList = "user_id, is_active"
                )
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class CharacterStat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "character_id", nullable = false)
    private GameCharacter character;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false)
    private int exp;

    @Column(nullable = false)
    private int atk;

    @Column(nullable = false)
    private int def;

    @Column(nullable = false)
    private int hp;

    @Column(nullable = false)
    private int maxHp;

    @Column(nullable = false)
    private double doubleAttackChance;

    @Column(nullable = false)
    @Builder.Default
    private boolean isActive = false;

    // 레벨업 기록 (예: "2:3/1/15,3:5/2/25"). null = 새 규칙으로 레벨업한 적 없음
    @Column(name = "growth_log", columnDefinition = "TEXT")
    private String growthLog;

    public static final int MAX_LEVEL = 20;
    private static final Random random = new Random();

    // 레벨마다 필요한 경험치 (1→2, 2→3, …, 19→20). 계산기로 맞춘 값 — 경험치 = 이긴 판의 입장 코인
    private static final int[] REQUIRED_EXP = {
            22, 22, 22, 22, 36, 36, 36, 56, 55, 56, 55, 92, 92, 92, 92, 92, 92, 92, 92};

    public int getRequiredExp() {
        return REQUIRED_EXP[Math.min(level, REQUIRED_EXP.length) - 1];
    }

    // 경험치 비율 (0.0 ~ 1.0) — Flutter 레벨 바 표시용
    public double getExpProgress() {
        return (double) exp / getRequiredExp();
    }

    // 경험치 추가 + 레벨업 처리
    public int addExpAndLevelUp(int gainExp) {
        this.exp += gainExp;
        int levelsGained = 0;

        while (this.exp >= getRequiredExp() && this.level < MAX_LEVEL) {
            this.exp -= getRequiredExp();
            this.level++;
            applyLevelUpGrowth();
            levelsGained++;
        }

        // 최대 레벨 도달 시 exp 초과분 버림
        if (this.level >= MAX_LEVEL) {
            this.exp = 0;
        }

        return levelsGained;
    }

    // 레벨업마다 오르는 양 — 모든 캐릭터가 같음: 공격·방어 +1~+5, 체력 +5·10·15·20·25
    // {atkMin, atkMax, defMin, defMax, hpMin, hpMax} (앱 세부 스탯·관리자 사이트가 같은 값을 보여 줌)
    private static final int[] GROWTH = {1, 5, 1, 5, 5, 25};

    public static int[] growthRange() {
        return GROWTH.clone();
    }

    private void applyLevelUpGrowth() {
        int a = 1 + random.nextInt(5), d = 1 + random.nextInt(5), h = 5 * (1 + random.nextInt(5));
        this.atk   += a;
        this.def   += d;
        this.maxHp += h;
        // 레벨마다 얼마 올랐는지 기록 (나중에 "다시 돌리기"에서 씀): "레벨:공격/방어/체력"
        String gain = level + ":" + a + "/" + d + "/" + h;
        this.growthLog = growthLog == null ? gain : growthLog + "," + gain;

        // 레벨업 시 HP 전체 회복
        this.hp = this.maxHp;
    }

    public void activate()   { this.isActive = true; }
    public void deactivate() { this.isActive = false; }
}