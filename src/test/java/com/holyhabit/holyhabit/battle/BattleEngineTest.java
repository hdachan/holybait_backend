package com.holyhabit.holyhabit.battle;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.battle.BattleState.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

class BattleEngineTest {

    private static BattleState state(int atk, int def, int hp, int mHp, int mAtk, int mSkill, int mDef) {
        BattleState s = new BattleState();
        s.setPlayerAtk(atk);
        s.setPlayerDef(def);
        s.setPlayerHp(hp);
        s.setPlayerMaxHp(hp);
        s.setDoubleChance(.1);
        s.setMonsterHp(mHp);
        s.setMonsterMaxHp(mHp);
        s.setMonsterAtk(mAtk);
        s.setSkillDamage(mSkill);
        s.setMonsterDef(mDef);
        s.setSkillChance(.3);
        s.setSkills(MonsterSkill.parse(null));
        return s;
    }

    // 카드를 아무거나 고르는 사람의 승률
    private static double randomWinRate(int[] v) {
        SplittableRandom rnd = new SplittableRandom(7);
        BattleEngine engine = new BattleEngine(rnd);
        int n = 20000, wins = 0;
        for (int i = 0; i < n; i++) {
            BattleState s = state(v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
            engine.start(s);
            while (s.getStatus() == Status.PICK) engine.pick(s, rnd.nextInt(3));
            if (s.getStatus() == Status.WIN) wins++;
        }
        return wins * 100.0 / n;
    }

    // 계산기(같은 규칙)의 "막 고름" 승률과 같아야 함
    @Test
    void 승률이_계산기와_같다() {
        double a = randomWinRate(new int[]{15, 5, 100, 49, 8, 30, 8});     // 1-1, 레벨 1
        double b = randomWinRate(new int[]{27, 17, 160, 100, 16, 50, 16}); // 1-4, 레벨 5
        double c = randomWinRate(new int[]{15, 5, 100, 65, 9, 30, 8});     // 시험판 불덩이
        System.out.printf("승률 1-1 %.1f / 1-4 %.1f / 시험판 %.1f%n", a, b, c);
        assertEquals(84, a, 3);
        assertEquals(39, b, 3);
        assertEquals(49, c, 3);
    }

    @Test
    void 규칙을_지킨다() {
        SplittableRandom rnd = new SplittableRandom(3);
        BattleEngine engine = new BattleEngine(rnd);
        for (int i = 0; i < 3000; i++) {
            BattleState s = state(15, 5, 100, 120, 9, 30, 8);
            List<Event> all = new ArrayList<>(engine.start(s));
            while (s.getStatus() == Status.PICK) {
                assertEquals(3, s.getCards().size());
                assertEquals(EventType.ROULETTE, all.get(all.size() - 1).getType());
                for (Card c : s.getCards()) {
                    if (c.getType() == CardType.MOVE) {
                        assertTrue(c.getRow() >= 0 && c.getRow() < 3 && c.getCol() >= 0 && c.getCol() < 3);
                        assertFalse(c.getRow() == s.getRow() && c.getCol() == s.getCol());
                    }
                    if (c.getType() == CardType.HEAL) assertTrue(s.getPlayerHp() < s.getPlayerMaxHp());
                }
                all.addAll(engine.pick(s, rnd.nextInt(3)));
            }
            assertEquals(EventType.PLAYER_HIT, all.get(0).getType());
            assertEquals(EventType.MONSTER_HIT, all.get(1).getType());
            int last = 0;
            for (Event e : all) {
                if (e.getType() != EventType.ROULETTE) continue;
                assertTrue(e.getTurn() - last <= 5, "5턴 안에 스킬");
                last = e.getTurn();
            }
            assertTrue(s.getMonsterHp() == 0 || s.getPlayerHp() == 0 || s.getTurn() == com.holyhabit.holyhabit.entity.GameRule.MAX_TURNS.get());
        }
    }

    @Test
    void 방패는_한_번만_막는다() {
        BattleEngine engine = new BattleEngine(new SplittableRandom(1));
        BattleState s = state(1, 5, 1000, 100000, 9, 30, 0);
        engine.start(s);
        s.setCards(List.of(new Card(CardType.SHIELD, null, null)));
        s.setAction(MonsterSkill.CROSS_PLAYER);
        s.setDangerCells(new ArrayList<>(List.of(new int[]{s.getRow(), s.getCol()})));
        s.setSkillChance(0);
        List<Event> events = engine.pick(s, 0);
        assertEquals(EventType.SHIELD, events.get(0).getType());
        assertEquals(EventType.SKILL, events.get(1).getType());
        assertEquals(25, events.get(1).getDamage());
        assertEquals(5, events.get(1).getBlocked());
        assertEquals(9, events.get(3).getDamage()); // 다음 기본 공격은 그대로 맞음
    }

    @Test
    void 저장했다_꺼내도_이어진다() throws Exception {
        ObjectMapper om = new ObjectMapper();
        BattleState s = state(15, 5, 100, 1000, 9, 30, 8);
        new BattleEngine(new SplittableRandom(5)).start(s);
        assertEquals(Status.PICK, s.getStatus());
        String json = om.writeValueAsString(s);
        BattleState back = om.readValue(json, BattleState.class);
        assertEquals(json, om.writeValueAsString(back));
        assertFalse(new BattleEngine(new SplittableRandom(6)).pick(back, 0).isEmpty());
    }
}
