package com.holyhabit.holyhabit.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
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

    private static final Random random = new Random();

    // 레벨마다 필요한 경험치 (1→2, 2→3, …, 24→25). 계산기로 맞춘 기본값 — 경험치 = 이긴 판의 입장 코인
    private static final int[] DEFAULT_REQUIRED_EXP = {
            22, 22, 22, 22, 36, 36, 36, 56, 55, 56, 55, 92, 92, 92, 92, 92, 92, 92, 92,
            92, 92, 92, 92, 92};
    // 관리자 사이트 "게임 규칙"에서 바꾸면 GameRuleService 가 넣어 줌
    private static volatile int[] requiredExpTable = DEFAULT_REQUIRED_EXP;

    public static int[] defaultRequiredExp() { return DEFAULT_REQUIRED_EXP.clone(); }
    public static int[] requiredExpTable()   { return requiredExpTable.clone(); }
    public static void setRequiredExp(int[] table) { requiredExpTable = table.clone(); }

    public int getRequiredExp() {
        int[] table = requiredExpTable;
        return table[Math.min(level, table.length) - 1];
    }

    public int maxLevel() {
        return character == null || character.getMaxLevel() == null
                ? GameRule.BASE_MAX_LEVEL.get() : character.getMaxLevel();
    }

    // 전직: 레벨·스탯·레벨업 기록은 그대로, 캐릭터만 바뀜 (스킬·최고 레벨은 새 캐릭터 것)
    public void evolveTo(GameCharacter next) {
        this.character = next;
    }

    // 경험치 비율 (0.0 ~ 1.0) — Flutter 레벨 바 표시용
    public double getExpProgress() {
        return (double) exp / getRequiredExp();
    }

    // 경험치 추가 + 레벨업 처리
    public int addExpAndLevelUp(int gainExp) {
        this.exp += gainExp;
        int levelsGained = 0;

        while (this.exp >= getRequiredExp() && this.level < maxLevel()) {
            this.exp -= getRequiredExp();
            this.level++;
            applyLevelUpGrowth();
            levelsGained++;
        }

        // 최대 레벨 도달 시 exp 초과분 버림
        if (this.level >= maxLevel()) {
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

    public enum Growth { ATK, DEF, HP }

    public record Reroll(int level, int before, int after) {}

    // 레벨업마다 오른 양 {레벨, 공격, 방어, 체력}. 기록이 없는 레벨은 빠져 있음
    public List<int[]> getGains() {
        List<int[]> list = new ArrayList<>();
        if (growthLog == null || growthLog.isBlank()) return list;
        for (String one : growthLog.split(",")) {
            String[] p = one.split("[:/]");
            list.add(new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                    Integer.parseInt(p[2]), Integer.parseInt(p[3])});
        }
        return list;
    }

    // 다시 돌리기: 고른 능력치가 제일 낮게 오른 레벨업 한 번을 다시 뽑음 (지금보다 높은 숫자만 나옴)
    public Reroll reroll(Growth kind) {
        List<int[]> gains = getGains();
        if (gains.isEmpty()) {
            throw new RuntimeException("다시 돌릴 레벨업 기록이 없어요. 다음 레벨업부터 기록돼요.");
        }
        int i = kind.ordinal() + 1;
        int unit = kind == Growth.HP ? 5 : 1; // 체력은 5씩
        int[] low = gains.stream().min(Comparator.comparingInt(g -> g[i])).get();
        int before = low[i] / unit;
        if (before >= 5) throw new RuntimeException("이미 모두 최고로 올랐어요!");

        int after = before + 1 + random.nextInt(5 - before);
        low[i] = after * unit;
        int diff = (after - before) * unit;
        switch (kind) {
            case ATK -> this.atk += diff;
            case DEF -> this.def += diff;
            case HP -> { this.maxHp += diff; this.hp = this.maxHp; }
        }
        this.growthLog = gains.stream().map(g -> g[0] + ":" + g[1] + "/" + g[2] + "/" + g[3])
                .collect(Collectors.joining(","));
        return new Reroll(low[0], before * unit, after * unit);
    }

    public void activate()   { this.isActive = true; }
    public void deactivate() { this.isActive = false; }
}