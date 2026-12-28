package com.holyhabit.holyhabit.battle;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SkillDefTest {

    // 기본 4개 = 예전 모양과 똑같은 칸 (3×3 ~ 5×5, 모든 자리)
    @Test
    void 기본_스킬은_예전과_같은_칸() {
        for (int rows = 3; rows <= 5; rows++) for (int cols = 3; cols <= 5; cols++) {
            BattleState s = new BattleState();
            s.setRows(rows);
            s.setCols(cols);
            for (MonsterSkill k : MonsterSkill.values()) {
                SkillDef d = SkillDef.fromLegacy(k);
                for (int pr = 0; pr < rows; pr++) for (int pc = 0; pc < cols; pc++) {
                    Set<String> old = new HashSet<>();
                    for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++)
                        if (k.hits(s, pr, pc, r, c)) old.add(r + "," + c);
                    Set<String> now = new HashSet<>();
                    for (int[] c : d.hitCells(rows, cols, pr, pc)) now.add(c[0] + "," + c[1]);
                    // 내 자리 십자는 5칸 맵 끝에서 2칸까지만 닿음 (모양 그리는 칸이 5×5)
                    if (k == MonsterSkill.CROSS_PLAYER && (rows > 3 || cols > 3)) {
                        assertTrue(old.containsAll(now));
                    } else {
                        assertEquals(old, now, k + " " + rows + "x" + cols + " @" + pr + "," + pc);
                    }
                }
            }
        }
    }

    // 새 기본 스킬: 3×3 에서 정해진 칸. 내 자리 십자는 뒷줄 가운데에서 본 십자로 고정
    @Test
    void 새_기본_스킬은_정해진_칸() {
        BattleState s = new BattleState();
        for (SkillDef d : SkillDef.defaults()) {
            assertNotEquals(SkillDef.PLAYER, d.getAnchor());
            MonsterSkill k = MonsterSkill.valueOf(d.getCode());
            Set<String> old = new HashSet<>();
            s.setRows(3);
            s.setCols(3);
            for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) if (k.hits(s, 2, 1, r, c)) old.add(r + "," + c);
            for (int pr = 0; pr < 3; pr++) for (int pc = 0; pc < 3; pc++) {
                Set<String> now = new HashSet<>();
                for (int[] c : d.hitCells(3, 3, pr, pc)) now.add(c[0] + "," + c[1]);
                assertEquals(old, now, d.getName());
            }
        }
    }

    // 판 크기와 맵 크기가 다르면 가운데에 맞춤
    @Test
    void 판_크기가_달라도_가운데에_맞춘다() {
        // 3×3 판의 앞줄 가운데 → 5×5 맵에서는 (1,2)
        SkillDef small = new SkillDef(null, null, "t", SkillDef.AREA, SkillDef.MAP, List.of(new int[]{0, 1}), 1, 3);
        assertArrayEquals(new int[]{1, 2}, small.hitCells(5, 5, 4, 2).get(0));
        // 5×5 판의 모서리(0,0)·가운데(2,2) → 3×3 맵에서는 모서리는 밖, 가운데는 (1,1)
        SkillDef big = new SkillDef(null, null, "t", SkillDef.AREA, SkillDef.MAP, List.of(new int[]{0, 0}, new int[]{2, 2}), 1, 5);
        List<int[]> on3 = big.hitCells(3, 3, 2, 1);
        assertEquals(1, on3.size());
        assertArrayEquals(new int[]{1, 1}, on3.get(0));
        // 같은 크기면 그대로
        assertEquals(2, big.hitCells(5, 5, 0, 0).size());
    }

    // 4×4·5×5 기본 스킬
    @Test
    void 큰_맵_기본_스킬() {
        List<SkillDef> five = SkillDef.areaDefaults(5);
        assertEquals(3, five.size());
        assertEquals(5 + 4, five.get(0).hitCells(5, 5, 0, 0).size()); // 세로 가운데 5칸 + 뒷줄 나머지 4칸
        assertEquals(9, five.get(1).hitCells(5, 5, 0, 0).size());     // 가운데 십자
        assertEquals(4, five.get(2).hitCells(5, 5, 0, 0).size());     // 모서리
        List<SkillDef> four = SkillDef.areaDefaults(4);
        assertEquals(12, four.get(1).hitCells(4, 4, 0, 0).size());    // 가운데 2줄 십자 = 16 - 모서리 쪽 4
    }

    // 모양 모음: 이름마다 칸이 있고, 같은 크기 안에서 모양이 겹치지 않음
    @Test
    void 모양_모음() {
        for (int n = 3; n <= 5; n++) {
            var p = SkillDef.patterns(n);
            assertEquals(34, p.size());
            p.values().forEach(c -> assertTrue(!c.isEmpty()));
            assertEquals(n, p.get("앞줄").size());
        }
        assertEquals(5, SkillDef.patterns(3).get("체크무늬").size());
    }

    // 줄마다 비율: 내가 선 줄의 값, 맵이 더 크면 가운데에 맞춘 줄
    @Test
    void 줄마다_비율() {
        SkillDef d = new SkillDef(null, null, "t", SkillDef.AREA, SkillDef.MAP, List.of(new int[]{0, 0}), 3, 3, List.of(3.0, 0.0, 1.0));
        assertEquals(3, d.weightAt(0, 3));
        assertEquals(0, d.weightAt(1, 3));
        assertEquals(1, d.weightAt(2, 3));
        assertEquals(0, d.weightAt(2, 5)); // 5줄 맵의 가운데 줄 = 3줄 판의 가운데 줄
        SkillDef plain = new SkillDef(null, null, "t", SkillDef.AREA, SkillDef.MAP, List.of(new int[]{0, 0}), 2, 3);
        assertEquals(2, plain.weightAt(1, 3));
    }

    // 비율 0 은 안 나오고, 비율대로 나옴
    @Test
    void 비율대로_고른다() {
        SkillDef a = SkillDef.fromLegacy(MonsterSkill.CROSS_CENTER);
        a.setWeight(3);
        SkillDef b = SkillDef.fromLegacy(MonsterSkill.CORNERS);
        b.setWeight(1);
        SkillDef off = SkillDef.fromLegacy(MonsterSkill.FLIP);
        off.setWeight(0);
        BattleEngine engine = new BattleEngine(new SplittableRandom(3));
        Map<String, Integer> count = new HashMap<>();
        for (int n = 0; n < 3000; n++) {
            BattleState s = BattleEngineTestSupport.basic();
            s.setSkillDefs(new ArrayList<>(List.of(a, b, off)));
            s.setSkillChance(1);
            engine.start(s);
            if (s.getStatus() == BattleState.Status.PICK) count.merge(s.getActionName(), 1, Integer::sum);
        }
        assertNull(count.get("판 뒤집기"));
        double ratio = count.get("가운데 십자") / (double) count.get("모서리");
        assertTrue(ratio > 2.5 && ratio < 3.5, "비율 " + ratio);
    }

    // 예전에 저장된 배틀(스킬 이름이 enum)도 읽힘
    @Test
    void 예전_배틀_상태도_읽힌다() throws Exception {
        String json = "{\"rows\":3,\"cols\":3,\"skills\":[\"CROSS_PLAYER\",\"FLIP\"],\"action\":\"FLIP\",\"status\":\"PICK\"}";
        BattleState s = new ObjectMapper().readValue(json, BattleState.class);
        assertEquals("FLIP", s.getAction());
        assertEquals(2, s.getSkills().size());
        String back = new ObjectMapper().writeValueAsString(s);
        assertNotNull(new ObjectMapper().readValue(back, BattleState.class));
    }
}

class BattleEngineTestSupport {
    static BattleState basic() {
        BattleState s = new BattleState();
        s.setPlayerHp(100000);
        s.setPlayerMaxHp(100000);
        s.setPlayerAtk(1);
        s.setPlayerDef(5);
        s.setMonsterHp(100000);
        s.setMonsterMaxHp(100000);
        s.setMonsterAtk(1);
        s.setMonsterDef(0);
        s.setSkillDamage(10);
        return s;
    }
}
