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
    void 다시_돌리기() {
        CharacterStat s = CharacterStat.builder().level(4).atk(21).def(12).hp(140).maxHp(140)
                .growthLog("2:1/3/5,3:1/2/25,4:4/2/10").build();
        CharacterStat.Reroll r = s.reroll(CharacterStat.Growth.ATK); // 제일 낮은 +1 (2레벨)
        assertEquals(2, r.level());
        assertEquals(1, r.before());
        assertTrue(r.after() >= 2 && r.after() <= 5);
        assertEquals(21 + r.after() - 1, s.getAtk());
        assertEquals(12, s.getDef());

        CharacterStat.Reroll h = s.reroll(CharacterStat.Growth.HP); // 체력은 5씩
        assertEquals(5, h.before());
        assertEquals(0, h.after() % 5);
        assertEquals(140 + h.after() - 5, s.getMaxHp());

        // 끝까지 돌리면 전부 +5, 그 뒤에는 안 됨
        int n = 0;
        while (s.getGains().stream().anyMatch(g -> g[1] < 5)) { s.reroll(CharacterStat.Growth.ATK); assertTrue(++n < 13); }
        assertEquals(15 + 15, s.getAtk());
        assertThrows(RuntimeException.class, () -> s.reroll(CharacterStat.Growth.ATK));
        // 예전 규칙으로만 키운 캐릭터는 기록이 없음
        assertThrows(RuntimeException.class,
                () -> CharacterStat.builder().level(7).build().reroll(CharacterStat.Growth.DEF));
    }

    @Test
    void 캐릭터_칸_가격() {
        assertEquals(500, AdventureService.getSlotCost(4));
        assertEquals(5000, AdventureService.getSlotCost(9));
        assertEquals(5000, AdventureService.getSlotCost(10));
        assertEquals(5000, AdventureService.getSlotCost(37));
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
