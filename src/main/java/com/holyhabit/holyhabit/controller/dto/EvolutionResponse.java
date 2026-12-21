package com.holyhabit.holyhabit.controller.dto;

import java.util.List;

// 전직 창
public record EvolutionResponse(
        int minLevel,
        int cost,            // 이번 전직에 필요한 조각 (첫 전직 8, 그다음 30)
        boolean firstDone,   // 첫 전직을 했는지 (했으면 흔한 재료를 조각으로 바꿀 수 있음)
        int common,          // 가진 흔한 재료
        int exchangeCost,    // 흔한 재료 몇 개 = 조각 1개
        List<Option> options // 비어 있으면 아직 전직이 없는 캐릭터
) {
    public record Option(Long characterId, String name, String description, String imageKey,
                         Integer skillDamage, Integer maxLevel,
                         Long pieceId, String pieceName, int pieceOwned) {}
}
