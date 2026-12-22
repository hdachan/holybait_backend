package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.battle.BattleEngine;
import com.holyhabit.holyhabit.battle.BattleState;
import com.holyhabit.holyhabit.battle.MonsterSkill;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.GameRulesRequest;
import com.holyhabit.holyhabit.entity.AppSetting;
import com.holyhabit.holyhabit.entity.CharacterStat;
import com.holyhabit.holyhabit.entity.GameCharacter;
import com.holyhabit.holyhabit.entity.GameRule;
import com.holyhabit.holyhabit.repository.AppSettingRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// 관리자 사이트 "게임 규칙" · 뽑기 비율 · 맵 크기 (DB 없이)
class GameRuleTest {

    private final Map<String, AppSetting> db = new HashMap<>();
    private final AppSettingRepository repo = mock(AppSettingRepository.class);
    private final GameRuleService service = new GameRuleService(repo, mock(AdminLogService.class));

    GameRuleTest() {
        when(repo.findAll()).thenAnswer(i -> new ArrayList<>(db.values()));
        when(repo.findById(any())).thenAnswer(i -> Optional.ofNullable(db.get(i.<String>getArgument(0))));
        when(repo.save(any())).thenAnswer(i -> {
            AppSetting s = i.getArgument(0);
            db.put(s.getKey(), s);
            return s;
        });
    }

    @AfterEach
    void 기본값으로() {
        db.clear();
        service.reload();
    }

    @Test
    void 저장하고_다시_읽으면_반영() {
        service.update(1L, new GameRulesRequest(Map.of("EVOLVE_NEXT_COST", 25), "10, 20,30"), "ip");
        assertEquals(30, GameRule.EVOLVE_NEXT_COST.get()); // reload 전에는 그대로
        service.reload();
        assertEquals(25, GameRule.EVOLVE_NEXT_COST.get());
        assertEquals(8, GameRule.EVOLVE_FIRST_COST.get());
        assertEquals("10,20,30", service.rules().requiredExp());
        // 표보다 높은 레벨은 마지막 값
        assertEquals(30, CharacterStat.builder().level(9).build().getRequiredExp());
        assertEquals(10, CharacterStat.builder().level(1).build().getRequiredExp());
    }

    @Test
    void 잘못된_값은_거절() {
        assertThrows(IllegalArgumentException.class, () -> service.update(1L, new GameRulesRequest(Map.of(), null), "ip"));
        assertThrows(IllegalArgumentException.class,
                () -> service.update(1L, new GameRulesRequest(Map.of("DAILY_COIN", 0), null), "ip"));
        assertThrows(IllegalArgumentException.class, () -> service.update(1L, new GameRulesRequest(
                Map.of("CARD_MOVE", 0, "CARD_ATTACK", 0, "CARD_SHIELD", 0), null), "ip"));
        for (String bad : List.of("", "22,,3", "22,0", "abc", "22,")) {
            assertThrows(IllegalArgumentException.class, () -> GameRuleService.parseExp(bad), bad);
        }
        // DB에 이상한 값이 있어도 서버는 기본값으로 켜짐
        db.put("game.daily_coin", AppSetting.builder().key("game.daily_coin").value("많이").build());
        db.put("game.required_exp", AppSetting.builder().key("game.required_exp").value("x").build());
        service.reload();
        assertEquals(20, GameRule.DAILY_COIN.get());
        assertEquals(22, CharacterStat.builder().level(1).build().getRequiredExp());
    }

    @Test
    void 뽑기_비율과_숨기기() {
        GameCharacter holy = GameCharacter.builder().id(1L).gachaWeight(3).build();
        GameCharacter knight = GameCharacter.builder().id(2L).build(); // 비워 두면 1
        GameCharacter hidden = GameCharacter.builder().id(3L).gachaWeight(100).isHidden(true).build();
        GameCharacter zero = GameCharacter.builder().id(4L).gachaWeight(0).build();
        Map<Long, Integer> count = new HashMap<>();
        Random rnd = new Random(1);
        for (int i = 0; i < 20_000; i++) {
            count.merge(GameCharacter.pickRandom(List.of(holy, knight, hidden, zero), rnd).getId(), 1, Integer::sum);
        }
        assertEquals(Set.of(1L, 2L), count.keySet());
        assertEquals(0.75, count.get(1L) / 20_000.0, 0.02);
        assertNull(GameCharacter.pickRandom(List.of(hidden, zero), rnd));
    }

    @Test
    void 카드_비율과_큰_맵() {
        GameRule.CARD_MOVE.set(0);
        GameRule.CARD_ATTACK.set(0);
        GameRule.CARD_HEAL.set(0);
        BattleState s = state(3, 3);
        new BattleEngine(new SplittableRandom(3)).start(s);
        assertTrue(s.getCards().stream().allMatch(c -> c.getType() == BattleState.CardType.SHIELD));
        service.reload();

        for (int[] size : new int[][]{{3, 5}, {4, 4}, {5, 3}, {5, 5}}) {
            SplittableRandom rnd = new SplittableRandom(size[0] * 10L + size[1]);
            for (int n = 0; n < 500; n++) {
                BattleState b = state(size[0], size[1]);
                BattleEngine engine = new BattleEngine(rnd);
                engine.start(b);
                assertEquals(size[0] - 1, b.getLastPickTurn() == 0 ? b.getRow() : size[0] - 1); // 뒷줄에서 시작
                while (b.getStatus() == BattleState.Status.PICK) {
                    assertTrue(b.getAction() == MonsterSkill.FLIP || !b.getDangerCells().isEmpty());
                    engine.pick(b, rnd.nextInt(3));
                    assertTrue(b.getRow() >= 0 && b.getRow() < size[0] && b.getCol() >= 0 && b.getCol() < size[1]);
                }
            }
        }
    }

    private static BattleState state(int rows, int cols) {
        BattleState s = new BattleState();
        s.setRows(rows);
        s.setCols(cols);
        s.setPlayerHp(100);
        s.setPlayerMaxHp(100);
        s.setPlayerAtk(15);
        s.setPlayerDef(5);
        s.setDoubleChance(0.1);
        s.setMonsterHp(120);
        s.setMonsterMaxHp(120);
        s.setMonsterAtk(5);
        s.setMonsterDef(8);
        s.setSkillDamage(20);
        s.setSkillChance(0.3);
        s.setSkills(MonsterSkill.parse(null));
        return s;
    }
}
