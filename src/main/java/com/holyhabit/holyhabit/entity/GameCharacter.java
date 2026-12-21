package com.holyhabit.holyhabit.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "characters")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
@JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
public class GameCharacter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String description;

    private String imageKey;

    @Column(nullable = false)
    private int baseAtk;

    @Column(nullable = false)
    private int baseDef;

    @Column(nullable = false)
    private int baseHp;

    @Column(nullable = false)
    private double doubleAttackChance;

    // ── 전직 (전직 캐릭터만 채움. 전직 종류 = 이 표의 행을 추가) ──
    // 어떤 캐릭터가 전직한 모습인지. null = 기본 캐릭터 (뽑기·배틀 드롭·시작 캐릭터는 기본만)
    @Column(name = "base_character_id")
    private Long baseCharacterId;

    // 전직에 쓰는 조각 (items.item_key)
    @Column(name = "piece_key", length = 50)
    private String pieceKey;

    // 공격 카드 3장 스킬의 데미지. null = 45
    @Column(name = "skill_damage")
    private Integer skillDamage;

    // 최고 레벨. null = 20
    @Column(name = "max_level")
    private Integer maxLevel;
}
