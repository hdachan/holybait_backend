package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.CharacterStat;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StageProgressTest {

    private final List<Long> route = List.of(11L, 12L, 13L, 14L, 21L, 22L); // 1-1 … 1-4, 2-1, 2-2

    @Test
    void 앞_스테이지를_이기면_다음이_열림() {
        assertEquals(Set.of(11L), StageProgressService.openStages(route, Set.of()));
        assertEquals(Set.of(11L, 12L), StageProgressService.openStages(route, Set.of(11L)));
        // 1-4를 이기면 2번 행성 첫 스테이지가 열림
        assertEquals(Set.of(11L, 12L, 13L, 14L, 21L),
                StageProgressService.openStages(route, Set.of(11L, 12L, 13L, 14L)));
    }

    @Test
    void 레벨업_규칙() {
        CharacterStat s = CharacterStat.builder().level(1).exp(0).atk(15).def(5).hp(100).maxHp(100).build();
        assertEquals(0, s.addExpAndLevelUp(21));
        assertEquals(1, s.addExpAndLevelUp(1)); // 22 → 2레벨
        assertEquals(3, s.addExpAndLevelUp(66)); // 22씩 3번 → 5레벨
        assertEquals(5, s.getLevel());
        assertEquals(36, s.getRequiredExp());
        assertTrue(s.getAtk() >= 19 && s.getAtk() <= 35);
        assertTrue(s.getMaxHp() >= 120 && s.getMaxHp() <= 200 && s.getMaxHp() % 5 == 0);
        assertEquals(4, s.getGrowthLog().split(",").length);
        s.addExpAndLevelUp(100_000);
        assertEquals(20, s.getLevel());
        assertEquals(0, s.getExp());
    }
}
