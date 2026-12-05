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

    private static final int MAX_LEVEL = 20;
    private static final Random random = new Random();

    // 경험치 필요량 공식: level * level * 18
    // Lv1→2: 18, Lv5→6: 450, Lv10→11: 1800, Lv19→20: 6498
    // Lv1→20 총합: 약 36,462 exp (하루 300 exp 기준 약 4개월)
    public int getRequiredExp() {
        return level * level * 18;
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

    // 레벨업 스탯 랜덤 성장 (범위는 growthRange, 관리자 사이트 캐릭터 화면도 같은 값을 보여 줌)
    // dragon: atk +3~+6, def +1~+2, hp +10~+18
    // knight: atk +1~+3, def +3~+6, hp +22~+35
    // 그 외(holy 등): atk +2~+4, def +2~+4, hp +18~+25
    public static int[] growthRange(String imageKey) {
        // {atkMin, atkMax, defMin, defMax, hpMin, hpMax}
        if ("char_dragon".equals(imageKey)) return new int[]{3, 6, 1, 2, 10, 18};
        if ("char_knight".equals(imageKey)) return new int[]{1, 3, 3, 6, 22, 35};
        return new int[]{2, 4, 2, 4, 18, 25};
    }

    private void applyLevelUpGrowth() {
        int[] g = growthRange(this.character.getImageKey());
        this.atk   += g[0] + random.nextInt(g[1] - g[0] + 1);
        this.def   += g[2] + random.nextInt(g[3] - g[2] + 1);
        this.maxHp += g[4] + random.nextInt(g[5] - g[4] + 1);

        // 레벨업 시 HP 전체 회복
        this.hp = this.maxHp;
    }

    public void activate()   { this.isActive = true; }
    public void deactivate() { this.isActive = false; }
}