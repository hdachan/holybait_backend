package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 전직 · 조각 · 스테이지 퀘스트 (DB 없이 가짜 저장소로)
class EvolutionTest {

    private final CharacterRepository characters = mock(CharacterRepository.class);
    private final CharacterStatRepository stats = mock(CharacterStatRepository.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ItemRepository items = mock(ItemRepository.class);
    private final UserItemRepository userItems = mock(UserItemRepository.class);
    private final EvolutionService service = new EvolutionService(characters, stats, users, items,
            new ItemService(items, userItems, users));

    private final User user = User.builder().id(1L).build();
    private final GameCharacter holy = GameCharacter.builder().id(16L).name("홀리").build();
    private final GameCharacter holy2 = GameCharacter.builder().id(20L).name("전직 홀리").baseCharacterId(16L)
            .pieceKey("piece_holy").skillDamage(70).maxLevel(25).build();
    private final UserItem piece = have(30L, "piece_holy", 8);
    private final UserItem common = have(31L, Item.KEY_COMMON_MATERIAL, 25);

    private UserItem have(Long id, String key, int n) {
        Item item = Item.builder().id(id).type(Item.TYPE_MATERIAL).itemKey(key).name(key).build();
        UserItem ui = UserItem.builder().user(user).item(item).quantity(n).build();
        when(items.findByItemKey(key)).thenReturn(Optional.of(item));
        when(items.findById(id)).thenReturn(Optional.of(item));
        when(userItems.findForUpdate(1L, id)).thenReturn(Optional.of(ui));
        when(userItems.findByUserIdAndItemId(1L, id)).thenReturn(Optional.of(ui));
        return ui;
    }

    private CharacterStat hero(int level) {
        CharacterStat s = CharacterStat.builder().id(5L).user(user).character(holy).level(level)
                .atk(27).def(17).hp(160).maxHp(160).growthLog("2:3/3/15").build();
        when(stats.findById(5L)).thenReturn(Optional.of(s));
        return s;
    }

    @BeforeEach
    void setUp() {
        when(users.findByIdForUpdate(1L)).thenReturn(Optional.of(user));
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(characters.findById(20L)).thenReturn(Optional.of(holy2));
        when(characters.findAllByBaseCharacterIdOrderByIdAsc(16L)).thenReturn(List.of(holy2));
    }

    @Test
    void 첫_전직은_조각_8개_레벨과_스탯은_그대로() {
        CharacterStat s = hero(5);
        assertThrows(RuntimeException.class, () -> service.exchange(1L, 30L, 1)); // 첫 전직 전에는 못 바꿈
        assertEquals(8, service.getEvolutions(1L, 5L).cost());

        service.evolve(1L, 5L, 20L);
        assertEquals("전직 홀리", s.getCharacter().getName());
        assertEquals(List.of(5, 27, 17, 160), List.of(s.getLevel(), s.getAtk(), s.getDef(), s.getMaxHp()));
        assertEquals(1, s.getGains().size());
        assertEquals(0, piece.getQuantity());
        assertNotNull(user.getFirstEvolvedAt());

        // 두 번 눌러도 한 번만 (이미 전직한 캐릭터는 같은 전직을 못 함)
        assertThrows(RuntimeException.class, () -> service.evolve(1L, 5L, 20L));
    }

    @Test
    void 그다음_전직은_30개_흔한_재료로_바꿀_수_있음() {
        user.markEvolved();
        hero(5);
        assertThrows(RuntimeException.class, () -> service.evolve(1L, 5L, 20L)); // 8개뿐
        assertEquals(8, piece.getQuantity());
        assertEquals(30, service.getEvolutions(1L, 5L).cost());

        service.exchange(1L, 30L, 2); // 흔한 20 → 조각 2
        assertEquals(10, piece.getQuantity());
        assertEquals(5, common.getQuantity());
        assertThrows(RuntimeException.class, () -> service.exchange(1L, 30L, 1));  // 5개로는 모자람
        assertThrows(RuntimeException.class, () -> service.exchange(1L, 31L, 1));  // 흔한 재료로는 못 바꿈
        assertThrows(RuntimeException.class, () -> service.exchange(1L, 30L, -1));
        assertEquals(5, common.getQuantity());
    }

    @Test
    void 레벨이_모자라면_안_됨() {
        hero(4);
        assertThrows(RuntimeException.class, () -> service.evolve(1L, 5L, 20L));
        assertEquals(8, piece.getQuantity());
        assertNull(user.getFirstEvolvedAt());
    }

    @Test
    void 최고_레벨은_기본_20_전직_25() {
        CharacterStat s = hero(1);
        s.addExpAndLevelUp(100_000);
        assertEquals(20, s.getLevel());
        s.evolveTo(holy2);
        s.addExpAndLevelUp(91);
        assertEquals(20, s.getLevel());
        s.addExpAndLevelUp(1);
        assertEquals(21, s.getLevel());
        s.addExpAndLevelUp(100_000);
        assertEquals(25, s.getLevel());
        assertEquals(0, s.getExp());
    }

    @Test
    void 조각_확률() {
        Random rnd = new Random(1);
        Map<String, Integer> got = new HashMap<>();
        for (int i = 0; i < 100_000; i++) {
            String k = EvolutionService.rollPiece(.25, "a, b,c", rnd);
            if (k != null) got.merge(k, 1, Integer::sum);
        }
        assertEquals(Set.of("a", "b", "c"), got.keySet());
        assertEquals(25_000, got.values().stream().mapToInt(i -> i).sum(), 700);
        assertNull(EvolutionService.rollPiece(null, "a", rnd));
        assertNull(EvolutionService.rollPiece(1.0, null, rnd));
    }

    @Test
    void 이미_깬_스테이지도_퀘스트로_인정() {
        List<UserQuest> list = new ArrayList<>();
        for (String code : List.of("1-1", "1-2")) {
            list.add(UserQuest.builder().quest(Quest.builder().actionType("stage_clear").targetCode(code)
                    .targetCount(1).build()).build());
        }
        QuestService.applyStageClears(list, Set.of("1-1"));
        assertTrue(list.get(0).isCompleted());
        assertFalse(list.get(1).isCompleted());
    }
}
