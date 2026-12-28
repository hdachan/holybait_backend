package com.holyhabit.holyhabit.battle;

import com.holyhabit.holyhabit.battle.BattleState.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.*;

// 새 스킬 효과 (2026-12-24): 독 · 가시갑옷 · 단단해지기 · 공격력 강화 · 독 장판
class BattleEffectTest {

    // 스킬이 거의 안 나오는 판 (skillChance 0 → 정해진 턴까지 서로 공격만)
    private static BattleState calm() {
        BattleState s = new BattleState();
        s.setPlayerAtk(10);
        s.setPlayerDef(0);
        s.setPlayerHp(1000);
        s.setPlayerMaxHp(1000);
        s.setMonsterHp(100000);
        s.setMonsterMaxHp(100000);
        s.setMonsterAtk(0);
        s.setMonsterDef(0);
        s.setSkillDamage(10);
        s.setSkillChance(0);
        return s;
    }

    private static long count(List<Event> events, EventType type) {
        return events.stream().filter(e -> e.getType() == type).count();
    }

    @Test
    void 독은_정한_턴_수만큼_데미지() {
        BattleState s = calm();
        BattleEngine.addEffect(s, SkillDef.POISON, 5, 3); // 0턴에 걸림 → 1·2·3턴
        List<Event> events = new BattleEngine(new SplittableRandom(1)).start(s);
        List<Event> ticks = events.stream().filter(e -> e.getType() == EventType.POISON_TICK).toList();
        assertEquals(3, ticks.size());
        assertTrue(ticks.stream().allMatch(e -> e.getDamage() == 5));
        assertEquals(List.of(1, 2, 3), ticks.stream().map(Event::getTurn).toList());
    }

    @Test
    void 같은_효과는_겹치지_않고_턴만_처음부터() {
        BattleState s = calm();
        BattleEngine.addEffect(s, SkillDef.POISON, 5, 3);
        s.setTurn(2);
        BattleEngine.addEffect(s, SkillDef.POISON, 7, 3);
        assertEquals(1, s.getEffects().size());
        assertEquals(5, s.getEffects().get(0).getUntil()); // 2 + 3
        assertEquals(7, s.getEffects().get(0).getPower());
        assertEquals(0, s.getEffects().get(0).getStart()); // 독이 끊기지 않게 시작 턴은 그대로
    }

    @Test
    void 회복_카드는_독도_풀어줌() {
        BattleState s = calm();
        s.setPlayerHp(500);
        BattleEngine.addEffect(s, SkillDef.POISON, 5, 3);
        s.setTurn(2);
        s.setStatus(Status.PICK);
        s.setAction(SkillDef.AREA);
        s.setCards(new ArrayList<>(List.of(new Card(CardType.HEAL, null, null))));
        List<Event> events = new BattleEngine(new SplittableRandom(1)).pick(s, 0);
        Event heal = events.stream().filter(e -> e.getType() == EventType.HEAL).findFirst().orElseThrow();
        assertTrue(heal.isCured());
        assertTrue(s.getEffects().stream().noneMatch(x -> SkillDef.POISON.equals(x.getType())));
        assertEquals(0, count(events, EventType.POISON_TICK));
    }

    @Test
    void 가시갑옷은_데미지의_퍼센트를_돌려줌() {
        BattleState s = calm();
        BattleEngine.addEffect(s, SkillDef.THORNS, 50, 2); // 1·2턴
        List<Event> events = new BattleEngine(new SplittableRandom(1)).start(s);
        List<Event> back = events.stream().filter(e -> e.getType() == EventType.THORNS).toList();
        assertEquals(2, back.size());
        assertTrue(back.stream().allMatch(e -> e.getDamage() == 5)); // 10 의 50%
    }

    @Test
    void 단단해지기와_공격력_강화() {
        BattleState s = calm();
        s.setMonsterAtk(3);
        BattleEngine.addEffect(s, SkillDef.ARMOR, 4, 1);
        BattleEngine.addEffect(s, SkillDef.POWER, 4, 1);
        List<Event> events = new BattleEngine(new SplittableRandom(1)).start(s);
        Event mine = events.stream().filter(e -> e.getType() == EventType.PLAYER_HIT && e.getTurn() == 1).findFirst().orElseThrow();
        Event theirs = events.stream().filter(e -> e.getType() == EventType.MONSTER_HIT && e.getTurn() == 1).findFirst().orElseThrow();
        assertEquals(6, mine.getDamage());   // 10 - 4
        assertEquals(7, theirs.getDamage()); // 3 + 4
        Event mine2 = events.stream().filter(e -> e.getType() == EventType.PLAYER_HIT && e.getTurn() == 2).findFirst().orElseThrow();
        assertEquals(10, mine2.getDamage()); // 1턴만
    }

    @Test
    void 독_장판_위에_서_있으면_독() {
        BattleState s = calm();
        s.setZoneCells(new ArrayList<>(List.of(new int[]{2, 1}))); // 시작 자리 (뒷줄 가운데)
        s.setZoneUntil(2);
        s.setZonePower(4);
        s.setZonePoisonTurns(2);
        List<Event> events = new BattleEngine(new SplittableRandom(1)).start(s);
        Event got = events.stream().filter(e -> e.getType() == EventType.POISONED).findFirst().orElseThrow();
        assertEquals(1, got.getTurn());
        List<Event> ticks = events.stream().filter(e -> e.getType() == EventType.POISON_TICK).toList();
        // 1턴에 걸림, 2턴에 다시 밟아 턴만 처음부터(2 + 2 = 4턴까지) → 2·3·4턴 데미지
        assertEquals(List.of(2, 3, 4), ticks.stream().map(Event::getTurn).toList());
    }

    @Test
    void 독_던지기와_버프_스킬이_배틀에서_나옴() {
        SkillDef poison = new SkillDef(null, null, "독 던지기", SkillDef.POISON, null, new ArrayList<>(), 1, 3, null);
        poison.setEffect(SkillDef.POISON);
        poison.setEffectTurns(2);
        poison.setEffectPower(3);
        SkillDef buff = new SkillDef(null, null, "가시갑옷", SkillDef.BUFF, null, new ArrayList<>(), 1, 3, null);
        buff.setEffect(SkillDef.THORNS);
        buff.setEffectTurns(2);
        buff.setEffectPower(50);
        SplittableRandom rnd = new SplittableRandom(5);
        BattleEngine engine = new BattleEngine(rnd);
        boolean sawPoison = false, sawBuff = false;
        for (int i = 0; i < 50; i++) {
            BattleState s = calm();
            s.setSkillChance(1);
            s.setSkillDefs(new ArrayList<>(List.of(poison, buff)));
            List<Event> all = new ArrayList<>(engine.start(s));
            for (int k = 0; k < 5 && s.getStatus() == Status.PICK; k++) all.addAll(engine.pick(s, 0));
            sawPoison |= all.stream().anyMatch(e -> e.getType() == EventType.POISONED);
            sawBuff |= all.stream().anyMatch(e -> e.getType() == EventType.BUFF && SkillDef.THORNS.equals(e.getEffect()));
        }
        assertTrue(sawPoison);
        assertTrue(sawBuff);
    }
}
