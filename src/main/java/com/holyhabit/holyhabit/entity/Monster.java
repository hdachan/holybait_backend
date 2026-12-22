package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "monsters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Monster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "stage_id", nullable = false)
    private Stage stage;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private int level;

    @Column(nullable = false)
    private int hp;

    @Column(nullable = false)
    private int atk;

    @Column(nullable = false)
    private int def;

    @Column(nullable = false)
    private int expReward;

    @Column(nullable = false)
    private int goldReward;

    @Column(nullable = false)
    private double doubleAttackChance;

    private String imageKey;

    // 몬스터가 공격할 때 이펙트 (앱 assets/images/effects/{값}, 예: bite). null이면 앱 기본값(발톱 3줄)
    @Column(name = "attack_effect", length = 50)
    private String attackEffect;

    // 스킬 (모두 비워 두면 기본값: 데미지 = 공격력 × 2.5 + 10, 확률 30%, 스킬 전부)
    @Column(name = "skill_damage")
    private Integer skillDamage;

    @Column(name = "skill_chance")
    private Double skillChance;

    // 쓰는 스킬 이름을 쉼표로 (battle/MonsterSkill: CROSS_PLAYER,CROSS_CENTER,CORNERS,FLIP)
    @Column(name = "skills", length = 200)
    private String skills;

    public int battleSkillDamage() {
        return skillDamage != null ? skillDamage : (int) Math.round(atk * 2.5) + 10;
    }

    public double battleSkillChance() {
        return skillChance != null ? skillChance : 0.3;
    }

    // 처치 시 드롭되는 캐릭터 (null이면 드롭 없음)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "drop_character_id", nullable = true)
    private GameCharacter dropCharacter;

    // 캐릭터 드롭 확률 (0.0 ~ 1.0, 기본값 0%)
    @Column(nullable = false)
    @Builder.Default
    private double dropChance = 0.0;

    // 관리자 사이트에서 수정
    public void adminUpdate(Stage stage, String name, int level, int hp, int atk, int def,
                            int expReward, int goldReward, double doubleAttackChance,
                            String imageKey, String attackEffect,
                            GameCharacter dropCharacter, double dropChance,
                            Integer skillDamage, Double skillChance, String skills) {
        this.stage = stage;
        this.name = name;
        this.level = level;
        this.hp = hp;
        this.atk = atk;
        this.def = def;
        this.expReward = expReward;
        this.goldReward = goldReward;
        this.doubleAttackChance = doubleAttackChance;
        this.imageKey = imageKey;
        this.attackEffect = attackEffect;
        this.dropCharacter = dropCharacter;
        this.dropChance = dropChance;
        this.skillDamage = skillDamage;
        this.skillChance = skillChance;
        this.skills = skills;
    }
}