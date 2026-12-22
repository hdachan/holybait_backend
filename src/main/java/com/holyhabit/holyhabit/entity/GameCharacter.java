package com.holyhabit.holyhabit.entity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;

import java.util.List;
import java.util.Random;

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

    // 숨기기: 뽑기·드롭·전직에 새로 안 나옴 (이미 가진 사람은 그대로). null = 보임
    @Column(name = "is_hidden")
    private Boolean isHidden;

    // 뽑기·랜덤 드롭에서 나오는 비율. null = 1 (모두 같으면 같은 확률), 0 = 안 나옴
    @Column(name = "gacha_weight")
    private Integer gachaWeight;

    public boolean hidden() {
        return Boolean.TRUE.equals(isHidden);
    }

    public int weight() {
        return hidden() ? 0 : gachaWeight == null ? 1 : gachaWeight;
    }

    // 비율대로 하나 고르기. 나올 수 있는 캐릭터가 없으면 null
    public static GameCharacter pickRandom(List<GameCharacter> list, Random random) {
        int sum = list.stream().mapToInt(GameCharacter::weight).sum();
        if (sum <= 0) return null;
        int x = random.nextInt(sum);
        for (GameCharacter c : list) {
            x -= c.weight();
            if (x < 0) return c;
        }
        return null;
    }

    // 관리자 사이트에서 수정 (어떤 캐릭터의 전직인지는 가진 사람이 있어서 바꾸지 않음)
    public void adminUpdate(String name, String description, String imageKey, int baseHp, int baseAtk, int baseDef,
                            double doubleAttackChance, String pieceKey, Integer skillDamage, Integer maxLevel,
                            Integer gachaWeight, boolean hidden) {
        this.name = name;
        this.description = description;
        this.imageKey = imageKey;
        this.baseHp = baseHp;
        this.baseAtk = baseAtk;
        this.baseDef = baseDef;
        this.doubleAttackChance = doubleAttackChance;
        this.pieceKey = pieceKey;
        this.skillDamage = skillDamage;
        this.maxLevel = maxLevel;
        this.gachaWeight = gachaWeight;
        this.isHidden = hidden;
    }
}
