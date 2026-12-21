package com.holyhabit.holyhabit.battle;

import java.util.ArrayList;
import java.util.List;

// 몬스터 스킬 종류. 맵이 커져도 되도록 칸 번호가 아니라 "기준 + 모양"으로 정함
// monsters.skills 에 이름을 쉼표로 적음 (비어 있으면 전부)
public enum MonsterSkill {
    CROSS_PLAYER,  // 내 자리를 지나는 가로줄 + 세로줄
    CROSS_CENTER,  // 맵 가운데를 지나는 가로줄 + 세로줄
    CORNERS,       // 가운데 줄·칸을 뺀 나머지 (3×3 이면 모서리 4칸)
    FLIP;          // 판 뒤집기 (데미지 없음, 뒷줄로 보냄)

    public boolean hits(BattleState s, int playerRow, int playerCol, int r, int c) {
        int midR = s.getRows() / 2, midC = s.getCols() / 2;
        return switch (this) {
            case CROSS_PLAYER -> r == playerRow || c == playerCol;
            case CROSS_CENTER -> r == midR || c == midC;
            case CORNERS -> r != midR && c != midC;
            case FLIP -> false;
        };
    }

    // "CROSS_PLAYER,FLIP" → 목록. 비었거나 아는 이름이 없으면 전부
    public static List<MonsterSkill> parse(String text) {
        List<MonsterSkill> list = new ArrayList<>();
        if (text != null) {
            for (String name : text.split(",")) {
                for (MonsterSkill k : values()) {
                    if (k.name().equalsIgnoreCase(name.trim()) && !list.contains(k)) list.add(k);
                }
            }
        }
        return list.isEmpty() ? new ArrayList<>(List.of(values())) : list;
    }
}
