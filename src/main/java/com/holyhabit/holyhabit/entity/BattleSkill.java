package com.holyhabit.holyhabit.entity;

import com.holyhabit.holyhabit.battle.SkillDef;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

// 몬스터 스킬 (모양·비율). monster_id 가 있으면 그 몬스터 전용, NULL 이면 기본 스킬
// 서버가 켜질 때 기본 스킬이 하나도 없으면 예전 4개를 넣음
@Entity
@Table(name = "battle_skills")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class BattleSkill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 처음부터 있던 4개만 (CROSS_PLAYER, CROSS_CENTER, CORNERS, FLIP). 예전 monsters.skills 값과 맞추는 데 씀
    // 이 몬스터 전용 스킬이면 몬스터 번호. NULL = 기본 스킬 (전용 스킬이 없는 몬스터가 씀)
    @Column(name = "monster_id")
    private Long monsterId;

    @Column(length = 30)
    private String code;

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, length = 10)
    private String kind;   // AREA / FLIP / BUFF / POISON / ZONE

    @Column(length = 10)
    private String anchor; // MAP / PLAYER (FLIP 이면 NULL)

    @Column(length = 500)
    private String cells;  // "줄,칸;줄,칸" grid_size 판의 칸 번호 (0 = 앞줄)

    // 그린 판 크기 3·4·5. NULL = 예전 값 (서버가 켜질 때 3×3 칸 번호로 바꿈)
    @Column(name = "grid_size")
    private Integer gridSize;

    @Column(nullable = false)
    @Builder.Default
    private Double weight = 1.0; // 줄마다 비율이 있으면 그중 가장 큰 값 (0 = 어느 줄에서도 안 나옴)

    // 줄마다 비율 "1,1,0" (0 = 앞줄). NULL = 모든 줄이 weight
    @Column(name = "row_weights", length = 100)
    private String rowWeights;

    // 새 스킬 효과 (2026-12-24, 모두 NULL 허용). 뜻은 battle/SkillDef 참고
    @Column(length = 10)
    private String effect;          // AREA: NULL 또는 POISON(맞으면 독) / BUFF: THORNS·ARMOR·POWER

    @Column(name = "effect_turns")
    private Integer effectTurns;

    @Column(name = "effect_power")
    private Integer effectPower;

    @Column(name = "zone_turns")
    private Integer zoneTurns;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(name = "is_hidden", nullable = false)
    @Builder.Default
    private Boolean hidden = false;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    public void adminUpdate(String name, String kind, String anchor, String cells, Integer gridSize, double weight,
                            String rowWeights, int sortOrder, boolean hidden,
                            String effect, Integer effectTurns, Integer effectPower, Integer zoneTurns) {
        this.effect = effect;
        this.effectTurns = effectTurns;
        this.effectPower = effectPower;
        this.zoneTurns = zoneTurns;
        this.rowWeights = rowWeights;
        this.gridSize = gridSize;
        this.name = name;
        this.kind = kind;
        this.anchor = anchor;
        this.cells = cells;
        this.weight = weight;
        this.sortOrder = sortOrder;
        this.hidden = hidden;
    }

    public SkillDef toDef(double weight) {
        // 몬스터가 비율을 따로 적은 경우(예전 monsters.skills)는 모든 줄이 그 비율
        List<Double> rows = this.weight != null && this.weight == weight ? SkillDef.parseRowWeights(rowWeights) : null;
        SkillDef d = new SkillDef(id, code, name, kind, anchor, SkillDef.parseCells(cells), weight,
                gridSize == null ? 0 : gridSize, rows);
        d.setEffect(effect);
        d.setEffectTurns(effectTurns == null ? 0 : effectTurns);
        d.setEffectPower(effectPower == null ? 0 : effectPower);
        d.setZoneTurns(zoneTurns == null ? 0 : zoneTurns);
        return d;
    }
}
