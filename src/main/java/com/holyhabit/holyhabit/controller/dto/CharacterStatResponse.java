package com.holyhabit.holyhabit.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.holyhabit.holyhabit.entity.CharacterStat;

public class CharacterStatResponse {
    private final Long statId;
    private final Long characterId;
    private final String characterName;
    private final String imageKey;
    private final boolean isActive;
    private final int level;
    private final int exp;
    private final int requiredExp;
    private final int atk;
    private final int def;
    private final int hp;
    private final int maxHp;
    private final double doubleAttackChance; // 더블어택 확률 (0.1 = 10%)

    // 세부 스탯 화면용: 시작 능력치(캐릭터 종류별) + 레벨업 1번당 오르는 범위 + 최대 레벨
    // 만렙 최대치 = 시작 + (maxLevel - 1) × 최대 상승 (앱에서 계산)
    private final int baseAtk;
    private final int baseDef;
    private final int baseHp;
    private final int[] growth; // {atkMin, atkMax, defMin, defMax, hpMin, hpMax}
    private final int maxLevel;
    private final Long baseCharacterId; // 전직한 캐릭터면 전직 전 캐릭터 번호, 아니면 null
    private final java.util.List<int[]> gains; // 레벨업마다 오른 양 {레벨, 공격, 방어, 체력} (다시 돌리기)

    public CharacterStatResponse(CharacterStat stat) {
        this.baseAtk = stat.getCharacter().getBaseAtk();
        this.baseDef = stat.getCharacter().getBaseDef();
        this.baseHp = stat.getCharacter().getBaseHp();
        this.growth = CharacterStat.growthRange();
        this.maxLevel = stat.maxLevel();
        this.baseCharacterId = stat.getCharacter().getBaseCharacterId();
        this.gains = stat.getGains();
        this.statId = stat.getId();
        this.characterId = stat.getCharacter().getId();
        this.characterName = stat.getCharacter().getName();
        this.imageKey = stat.getCharacter().getImageKey();
        this.isActive = stat.isActive();
        this.level = stat.getLevel();
        this.exp = stat.getExp();
        this.requiredExp = stat.getRequiredExp();
        this.atk = stat.getAtk();
        this.def = stat.getDef();
        this.hp = stat.getHp();
        this.maxHp = stat.getMaxHp();
        this.doubleAttackChance = stat.getDoubleAttackChance();
    }

    public Long getStatId() { return statId; }
    public Long getCharacterId() { return characterId; }
    public String getCharacterName() { return characterName; }
    public String getImageKey() { return imageKey; }

    // isActive → Jackson 이 "active" 로 직렬화하는 걸 방지
    @JsonProperty("isActive")
    public boolean isActive() { return isActive; }

    public int getLevel() { return level; }
    public int getExp() { return exp; }
    public int getRequiredExp() { return requiredExp; }
    public int getAtk() { return atk; }
    public int getDef() { return def; }
    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public double getDoubleAttackChance() { return doubleAttackChance; }
    public int getBaseAtk() { return baseAtk; }
    public int getBaseDef() { return baseDef; }
    public int getBaseHp() { return baseHp; }
    public int[] getGrowth() { return growth; }
    public int getMaxLevel() { return maxLevel; }
    public Long getBaseCharacterId() { return baseCharacterId; }
    public java.util.List<int[]> getGains() { return gains; }
}