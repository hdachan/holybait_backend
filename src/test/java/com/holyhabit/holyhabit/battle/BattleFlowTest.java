package com.holyhabit.holyhabit.battle;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.controller.dto.BattleResponse;
import com.holyhabit.holyhabit.controller.dto.CurrencyResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import com.holyhabit.holyhabit.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import java.io.File;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 시작 → 카드 → 이어하기 → 보상 (DB 없이 가짜 저장소로)
class BattleFlowTest {

    private final BattleRepository battles = mock(BattleRepository.class);
    private final StageRepository stages = mock(StageRepository.class);
    private final MonsterRepository monsters = mock(MonsterRepository.class);
    private final CharacterStatRepository stats = mock(CharacterStatRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final StageProgressService progress = mock(StageProgressService.class);
    private final CurrencyService currency = mock(CurrencyService.class);
    private final ObjectMapper json = Jackson2ObjectMapperBuilder.json().build(); // 서버와 같은 기본 설정
    private final AdventureService service = new AdventureService(stages, monsters,
            mock(CharacterRepository.class), stats, battles, users,
            mock(UserCurrencyRepository.class), mock(CurrencyLogRepository.class),
            currency, mock(QuestService.class), mock(ItemService.class), progress,
            mock(EvolutionService.class), mock(com.holyhabit.holyhabit.service.BattleSkillService.class), json);

    private Battle saved;

    @BeforeEach
    void setUp() {
        when(progress.progress(1L)).thenReturn(
                new StageProgressService.Progress(List.of(), java.util.Set.of(), java.util.Set.of(2L)));
        User user = User.builder().id(1L).build();
        CharacterStat stat = CharacterStat.builder().id(5L).user(user).level(1).atk(15).def(5)
                .hp(100).maxHp(100).doubleAttackChance(0.1).isActive(true).build();
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(stages.findById(2L)).thenReturn(Optional.of(
                Stage.builder().id(2L).minLevel(1).shoeCoinCost(2).build()));
        when(monsters.findRandomByStageId(2L)).thenReturn(Optional.of(Monster.builder()
                .id(3L).name("불덩이 몬스터").level(1).hp(400).atk(3).def(8).imageKey("monster_fire_blob").build()));
        when(stats.findByUserIdAndIsActiveTrue(1L)).thenReturn(Optional.of(stat));
        CurrencyResponse coins = mock(CurrencyResponse.class);
        when(coins.getShoeCoin()).thenReturn(20);
        when(currency.getCurrency(1L)).thenReturn(coins);
        when(battles.save(any())).thenAnswer(i -> saved = i.getArgument(0));
        when(battles.findForUpdate(any(), eq(1L))).thenAnswer(i -> Optional.ofNullable(saved));
        when(battles.findTopByUserIdAndRewardsClaimedFalseAndStateJsonIsNotNullOrderByCreatedAtDesc(1L))
                .thenAnswer(i -> Optional.ofNullable(saved).filter(b -> !b.isRewardsClaimed()));
    }

    @Test
    void 시작부터_끝까지() throws Exception {
        BattleResponse b = service.startBattle(1L, 2L);
        assertEquals("PICK", b.getStatus()); // 체력 400 이라 첫 룰렛 전에 끝날 수 없음
        assertEquals(3, b.getCards().size());
        File out = new File("target/battle-sample.json");
        json.writeValue(out, b); // 앱 모델이 읽는지 확인할 때 쓰는 예시

        // 앱이 꺼졌다 켜짐 → 같은 체력·자리·카드
        BattleResponse again = service.getPendingBattle(1L).orElseThrow();
        assertEquals(json.writeValueAsString(b.getCards()), json.writeValueAsString(again.getCards()));
        assertEquals(b.getPlayerHp(), again.getPlayerHp());
        assertEquals(b.getMonsterHp(), again.getMonsterHp());
        assertTrue(again.getEvents().isEmpty());

        // 싸우는 중에는 새로 시작·보상 받기 안 됨
        assertThrows(RuntimeException.class, () -> service.startBattle(1L, 2L));
        assertThrows(RuntimeException.class, () -> service.confirmRewards(1L, 9L));

        for (int guard = 0; b.getStatus().equals("PICK") && guard < 60; guard++) {
            int turn = b.getTurn();
            BattleResponse next = service.pickCard(1L, 9L, turn, 0);
            // 두 번 눌러도(다른 카드여도) 한 번만 처리하고 같은 결과
            assertEquals(json.writeValueAsString(next),
                    json.writeValueAsString(service.pickCard(1L, 9L, turn, 1)));
            b = next;
        }
        assertNotEquals("PICK", b.getStatus());
        assertEquals(b.getStatus(), saved.getResult().name());
        verify(currency, times(1)).spendShoeCoin(1L, 2); // 코인은 처음 한 번만
    }
}
