package com.holyhabit.holyhabit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.battle.BattleEngine;
import com.holyhabit.holyhabit.battle.BattleState;
import com.holyhabit.holyhabit.controller.dto.AdventureConfirmResponse;
import com.holyhabit.holyhabit.controller.dto.BattleResponse;
import com.holyhabit.holyhabit.controller.dto.CharacterStatResponse;
import com.holyhabit.holyhabit.controller.dto.RerollResponse;
import com.holyhabit.holyhabit.controller.dto.SlotExpandResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdventureService {

    private final StageRepository stageRepository;
    private final MonsterRepository monsterRepository;
    private final CharacterRepository characterRepository;
    private final CharacterStatRepository characterStatRepository;
    private final BattleRepository battleRepository;
    private final UserRepository userRepository;
    private final UserCurrencyRepository userCurrencyRepository;
    private final CurrencyLogRepository currencyLogRepository;
    private final CurrencyService currencyService;
    private final QuestService questService;
    private final ItemService itemService;
    private final StageProgressService stageProgressService;
    private final EvolutionService evolutionService;
    private final BattleSkillService battleSkillService;
    private final ObjectMapper objectMapper;

    // 배틀 규칙 계산. SecureRandom = 다음에 나올 카드를 짐작할 수 없음
    private final BattleEngine battleEngine = new BattleEngine(new java.security.SecureRandom());

    private static final Random random = new Random();

    // 신규 유저가 처음 받는 캐릭터 번호 (characters.id, 기본 16 = 홀리)
    // 운영 DB 번호가 다르면 yml에 game.starter-character-id 로 덮어씀
    @Value("${game.starter-character-id:16}")
    private Long starterCharacterId;

    // 캐릭터 삭제 (마지막 1마리 삭제 불가, 활성 캐릭터 삭제 불가)
    @Transactional
    public void deleteCharacter(Long userId, Long statId) {
        CharacterStat stat = characterStatRepository.findById(statId)
                .orElseThrow(() -> new RuntimeException("캐릭터를 찾을 수 없습니다."));

        if (!stat.getUser().getId().equals(userId)) {
            throw new RuntimeException("본인 캐릭터가 아닙니다.");
        }
        if (stat.isActive()) {
            throw new RuntimeException("착용 중인 캐릭터는 삭제할 수 없습니다.");
        }
        int count = characterStatRepository.countByUserId(userId);
        if (count <= 1) {
            throw new RuntimeException("마지막 캐릭터는 삭제할 수 없습니다.");
        }
        characterStatRepository.delete(stat);
        log.info("userId={} statId={} 캐릭터 삭제", userId, statId);
    }

    // 다시 돌리기: 같은 캐릭터 1마리를 넣고(사라짐) 고른 능력치의 제일 낮은 레벨업을 다시 뽑음
    @Transactional
    public RerollResponse reroll(Long userId, Long statId, Long materialId, CharacterStat.Growth kind) {
        // 같은 재료를 두 번 쓰지 못하게 유저 단위로 한 줄로 처리
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        CharacterStat target = myCharacter(userId, statId);
        CharacterStat material = myCharacter(userId, materialId);

        if (statId.equals(materialId)) {
            throw new RuntimeException("자기 자신은 넣을 수 없어요.");
        }
        // 전직한 캐릭터에는 전직 전 캐릭터를 넣음 (예: 전직 홀리 ← 홀리). 전직한 캐릭터는 재료로 못 씀
        Long base = target.getCharacter().getBaseCharacterId();
        if (base == null) base = target.getCharacter().getId();
        if (!base.equals(material.getCharacter().getId())) {
            throw new RuntimeException("같은 기본 캐릭터만 넣을 수 있어요.");
        }
        if (material.isActive()) {
            throw new RuntimeException("착용 중인 캐릭터는 넣을 수 없어요.");
        }

        CharacterStat.Reroll r = target.reroll(kind); // 돌릴 게 없으면 여기서 멈춤 (재료는 그대로)
        characterStatRepository.delete(material);
        log.info("userId={} 다시 돌리기 statId={} {} Lv{} {}→{} (재료 statId={} Lv{})",
                userId, statId, kind, r.level(), r.before(), r.after(), materialId, material.getLevel());
        return new RerollResponse(r.level(), r.before(), r.after(), new CharacterStatResponse(target));
    }

    private CharacterStat myCharacter(Long userId, Long statId) {
        return characterStatRepository.findById(statId)
                .filter(s -> s.getUser().getId().equals(userId))
                .orElseThrow(() -> new RuntimeException("캐릭터를 찾을 수 없습니다."));
    }

    @Transactional(readOnly = true)
    public int getSlotCount(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        return user.getSlotCount();
    }

    // 슬롯 확장 가격표
    private static final int[] SLOT_COSTS = {
            0,     // 1번째 (기본)
            0,     // 2번째 (기본)
            0,     // 3번째 (기본)
            0,     // 4번째 (기본)
            500,   // 5번째
            1000,  // 6번째
            1500,  // 7번째
            2500,  // 8번째
            3500,  // 9번째
            5000,  // 10번째
    };

    // 전체 가격표 (앱은 GET /shop/prices로 받아서 표시)
    public static List<Integer> getSlotCosts() {
        return java.util.Arrays.stream(SLOT_COSTS).boxed().toList();
    }

    // 11칸부터는 한 칸에 같은 가격(기본 5,000골드)으로 계속 열 수 있음
    public static int getSlotCost(int currentSlotCount) {
        return currentSlotCount < SLOT_COSTS.length ? SLOT_COSTS[currentSlotCount] : GameRule.EXTRA_SLOT_COST.get();
    }

    @Transactional
    public SlotExpandResponse expandSlot(Long userId) {
        // 연달아 눌러도 한 칸씩 (유저 행 잠금)
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));

        int currentSlot = user.getSlotCount();
        int cost = getSlotCost(currentSlot);

        // 골드 차감
        UserCurrency currency = userCurrencyRepository
                .findByUserIdWithLock(userId)
                .orElseThrow(() -> new RuntimeException("재화 정보를 찾을 수 없습니다."));

        if (currency.getGold() < cost) {
            throw new RuntimeException("골드가 부족합니다.");
        }

        currency.spendGold(cost);

        // currency_logs 기록
        currencyLogRepository.save(CurrencyLog.builder()
                .user(user)
                .currencyType(CurrencyType.GOLD)
                .amount(-cost)
                .source(CurrencySource.SPEND)
                .build());

        // 슬롯 확장
        user.expandSlot();

        int nextCost = getSlotCost(user.getSlotCount());

        log.info("userId={} 슬롯 확장 {} → {} (골드 {}개 소모)",
                userId, currentSlot, user.getSlotCount(), cost);

        return new SlotExpandResponse(
                user.getSlotCount(), currency.getGold(), nextCost);
    }

    @Transactional(readOnly = true)
    public List<Stage> getStages() {
        return stageRepository.findAllByOrderByIdAsc();
    }

    @Transactional
    public List<CharacterStat> getAllStats(Long userId) {
        List<CharacterStat> stats = characterStatRepository.findAllByUserId(userId);
        if (stats.isEmpty()) {
            try {
                stats = createStarterStat(userId);
            } catch (Exception e) {
                stats = characterStatRepository.findAllByUserId(userId);
            }
        }
        return stats;
    }

    @Transactional
    public CharacterStat getActiveStat(Long userId) {
        return characterStatRepository.findByUserIdAndIsActiveTrue(userId)
                .orElseGet(() -> getAllStats(userId).get(0));
    }

    @Transactional
    public CharacterStat selectCharacter(Long userId, Long characterStatId) {
        CharacterStat target = characterStatRepository.findById(characterStatId)
                .orElseThrow(() -> new RuntimeException("캐릭터를 찾을 수 없습니다."));
        if (!target.getUser().getId().equals(userId)) {
            throw new RuntimeException("본인 캐릭터가 아닙니다.");
        }
        characterStatRepository.deactivateAll(userId);
        target.activate();

        // 퀘스트 진행도 갱신 (캐릭터 확인하기)
        questService.progressQuest(userId, "check_character");

        return target;
    }

    // 끝내지 않은 배틀 — 지금 체력·자리·카드 그대로 내려줌 (장면은 다시 보여 주지 않음)
    @Transactional(readOnly = true)
    public Optional<BattleResponse> getPendingBattle(Long userId) {
        return battleRepository
                .findTopByUserIdAndRewardsClaimedFalseAndStateJsonIsNotNullOrderByCreatedAtDesc(userId)
                .map(battle -> battleResponse(battle, readState(battle), List.of()));
    }

    // 배틀한 캐릭터 — 기록이 없거나(이전 배틀) 캐릭터가 삭제됐으면 현재 착용 캐릭터
    private CharacterStat getBattleStat(Long userId, Battle battle) {
        Long statId = battle.getCharacterStatId();
        if (statId != null) {
            Optional<CharacterStat> stat = characterStatRepository.findById(statId)
                    .filter(s -> s.getUser().getId().equals(userId));
            if (stat.isPresent()) return stat.get();
        }
        return getActiveStat(userId);
    }

    // 배틀 포기
    @Transactional
    public void abandonBattle(Long userId, Long battleId) {
        Battle battle = battleRepository.findForUpdate(battleId, userId)
                .orElseThrow(() -> new RuntimeException("배틀을 찾을 수 없습니다."));
        battleRepository.delete(battle);
        log.info("userId={} battleId={} 배틀 포기", userId, battleId);
    }

    // 모험 시작 → 첫 룰렛(또는 끝)까지 계산해서 내려줌
    @Transactional
    public BattleResponse startBattle(Long userId, Long stageId) {
        // 같은 유저의 동시 시작을 한 줄로 (잠금이 트랜잭션의 첫 조회여야 함)
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));

        if (battleRepository
                .findTopByUserIdAndRewardsClaimedFalseAndStateJsonIsNotNullOrderByCreatedAtDesc(userId)
                .isPresent()) {
            throw new RuntimeException("끝내지 않은 배틀이 있어요.");
        }

        Stage stage = stageRepository.findById(stageId)
                .orElseThrow(() -> new RuntimeException("스테이지를 찾을 수 없습니다."));

        CharacterStat stat = getActiveStat(userId);

        // 앞 스테이지를 이겨야 열림 (숨긴 행성의 스테이지도 여기서 막힘)
        if (!stageProgressService.progress(userId).open().contains(stageId)) {
            throw new RuntimeException("아직 열리지 않은 스테이지예요.");
        }

        var currency = currencyService.getCurrency(userId);
        if (currency.getShoeCoin() < stage.getShoeCoinCost()) {
            throw new RuntimeException("신발코인이 부족합니다.");
        }
        currencyService.spendShoeCoin(userId, stage.getShoeCoinCost());

        Monster monster = monsterRepository.findRandomByStageId(stageId)
                .orElseThrow(() -> new RuntimeException("몬스터를 찾을 수 없습니다."));

        BattleState state = new BattleState();
        if (stage.getMapRows() != null) state.setRows(stage.getMapRows());
        if (stage.getMapCols() != null) state.setCols(stage.getMapCols());
        state.setPlayerHp(stat.getMaxHp());
        state.setPlayerMaxHp(stat.getMaxHp());
        state.setPlayerAtk(stat.getAtk());
        state.setPlayerDef(stat.getDef());
        state.setDoubleChance(stat.getDoubleAttackChance());
        if (stat.getCharacter() != null && stat.getCharacter().getSkillDamage() != null) {
            state.setPlayerSkillDamage(stat.getCharacter().getSkillDamage()); // 전직 캐릭터의 스킬
        }
        state.setMonsterHp(monster.getHp());
        state.setMonsterMaxHp(monster.getHp());
        state.setMonsterAtk(monster.getAtk());
        state.setMonsterDef(monster.getDef());
        state.setSkillDamage(monster.battleSkillDamage());
        state.setSkillChance(monster.battleSkillChance());
        state.setSkillDefs(battleSkillService.forMonster(monster.getId(), monster.getSkills(), state.getRows()));
        List<BattleState.Event> events = battleEngine.start(state);

        Battle battle = Battle.builder()
                .user(user)
                .monster(monster)
                .characterStatId(stat.getId())
                .playerMaxHp(stat.getMaxHp())
                .playerAtk(stat.getAtk())
                .playerDef(stat.getDef())
                .build();
        saveState(battle, state);
        battleRepository.save(battle);

        return battleResponse(battle, state, events);
    }

    // 룰렛에서 카드 고르기 → 다음 룰렛(또는 끝)까지
    // turn = 그 룰렛이 나온 턴. 응답을 못 받아 같은 요청을 다시 보내면 같은 결과를 다시 줌
    @Transactional
    public BattleResponse pickCard(Long userId, Long battleId, int turn, int card) {
        Battle battle = battleRepository.findForUpdate(battleId, userId)
                .orElseThrow(() -> new RuntimeException("배틀을 찾을 수 없습니다."));
        BattleState state = readState(battle);

        if (turn == state.getLastPickTurn()) {
            return battleResponse(battle, state, state.getLastEvents());
        }
        if (battle.getResult() != null || turn != state.getTurn()) {
            return battleResponse(battle, state, List.of()); // 이미 지나간 룰렛 → 지금 상태만
        }
        List<BattleState.Event> events = battleEngine.pick(state, card);
        saveState(battle, state);
        return battleResponse(battle, state, events);
    }

    private BattleResponse battleResponse(Battle battle, BattleState state, List<BattleState.Event> events) {
        return new BattleResponse(battle, state, events,
                itemService.getEquippedEffectKey(battle.getUser().getId()));
    }

    private void saveState(Battle battle, BattleState state) {
        try {
            battle.saveProgress(objectMapper.writeValueAsString(state), switch (state.getStatus()) {
                case WIN -> BattleResult.WIN;
                case LOSE -> BattleResult.LOSE;
                case PICK -> null;
            });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("배틀 상태 저장 실패", e);
        }
    }

    private BattleState readState(Battle battle) {
        try {
            return objectMapper.readValue(battle.getStateJson(), BattleState.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("배틀 상태 읽기 실패 battleId=" + battle.getId(), e);
        }
    }

    // 보상 수령
    @Transactional
    public AdventureConfirmResponse confirmRewards(Long userId, Long battleId) {
        Battle battle = battleRepository.findForUpdate(battleId, userId)
                .orElseThrow(() -> new RuntimeException("배틀을 찾을 수 없습니다."));

        if (battle.isRewardsClaimed()) {
            throw new RuntimeException("이미 보상을 수령했습니다.");
        }
        if (battle.getResult() == null) {
            throw new RuntimeException("아직 끝나지 않은 배틀입니다.");
        }

        battle.claimRewards();

        // 보상은 배틀한 캐릭터에게 (도중에 착용 캐릭터를 바꿨어도)
        CharacterStat stat = getBattleStat(userId, battle);
        // 레벨업 팝업에서 "37 → 40 (+3)"을 보여 주려고 레벨업 전 값을 기억
        int prevLevel = stat.getLevel();
        int prevAtk = stat.getAtk();
        int prevDef = stat.getDef();
        int prevMaxHp = stat.getMaxHp();
        int expGained = 0;
        int goldGained = 0;
        int levelsGained = 0;
        GameCharacter droppedCharacter = null;
        Stage openedStage = null; // 이번에 이겨서 새로 열린 스테이지
        Stage stage = battle.getMonster().getStage();
        boolean win = battle.getResult() == BattleResult.WIN;
        Integer material = win ? stage.getMaterialWin() : stage.getMaterialLose();
        int materialGained = itemService.addMaterial(userId, Item.KEY_COMMON_MATERIAL, material == null ? 0 : material, "BATTLE");
        String pieceGained = null; // 조각 이름 (안 나왔으면 null)

        if (win) {
            openedStage = stageProgressService.recordWin(userId, stage.getId());
            // 조각은 첫 전직을 한 뒤부터 나옴
            if (battle.getUser().getFirstEvolvedAt() != null) {
                pieceGained = evolutionService.tryDropPiece(userId, stage);
            }
            Monster monster = battle.getMonster();
            expGained = monster.getExpReward();
            goldGained = monster.getGoldReward();
            levelsGained = stat.addExpAndLevelUp(expGained);
            currencyService.grantGold(userId, goldGained,
                    CurrencySource.BATTLE, battle.getId());

            // 퀘스트 진행도 갱신 (첫 탐험 떠나기 - 배틀 승리)
            questService.progressQuest(userId, "battle_win");

            // 레벨업 발생 시 퀘스트 진행도 갱신 (캐릭터 레벨업 확인)
            if (levelsGained > 0) {
                questService.progressQuest(userId, "level_up");
            }

            // 캐릭터 드롭 (확률은 몬스터마다 dropChance)
            droppedCharacter = tryDropCharacter(userId, battle.getMonster());
            if (droppedCharacter != null) {
                log.info("userId={} 캐릭터 드롭 발생: characterId={}",
                        userId, droppedCharacter.getId());
            }
        }

        log.info("userId={} battleId={} 보상 수령 완료", userId, battleId);

        return new AdventureConfirmResponse(
                battle.getResult(), expGained, goldGained,
                levelsGained, stat, droppedCharacter,
                prevLevel, prevAtk, prevDef, prevMaxHp,
                materialGained, openedStage, pieceGained);
    }

    // 캐릭터 드롭 처리
    // dropChance 확률로 드롭. dropCharacter가 비어 있으면 기본 캐릭터 중 하나가 랜덤으로 나옴
    private GameCharacter tryDropCharacter(Long userId, Monster monster) {
        // 몬스터별 드롭 확률 체크
        if (random.nextDouble() >= monster.getDropChance()) return null;

        // 슬롯 꽉 찼으면 드롭 안 함
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        int currentCharCount = characterStatRepository.countByUserId(userId);
        if (currentCharCount >= user.getSlotCount()) {
            log.info("userId={} 슬롯 꽉 참 ({}/{}), 캐릭터 드롭 스킵",
                    userId, currentCharCount, user.getSlotCount());
            return null;
        }

        GameCharacter dropped = monster.getDropCharacter();
        if (dropped == null) {
            dropped = GameCharacter.pickRandom(
                    characterRepository.findAllByBaseCharacterIdIsNullOrderByIdAsc(), random);
            if (dropped == null) return null;
        }

        // CharacterStat 새로 생성 (중복 보유 가능)
        CharacterStat newStat = CharacterStat.builder()
                .user(user)
                .character(dropped)
                .level(1).exp(0)
                .atk(dropped.getBaseAtk())
                .def(dropped.getBaseDef())
                .hp(dropped.getBaseHp())
                .maxHp(dropped.getBaseHp())
                .doubleAttackChance(dropped.getDoubleAttackChance())
                .isActive(false)
                .build();
        characterStatRepository.save(newStat);

        return dropped;
    }

    // 신규 유저에게 시작 캐릭터 1개만 지급 (착용 상태)
    // 시작 캐릭터 번호를 못 찾으면 번호가 가장 작은 캐릭터를 대신 줌
    private List<CharacterStat> createStarterStat(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));

        GameCharacter gc = characterRepository.findById(starterCharacterId)
                .orElseGet(() -> {
                    log.warn("시작 캐릭터 id={} 없음 → 번호가 가장 작은 캐릭터로 지급", starterCharacterId);
                    return characterRepository.findAllByBaseCharacterIdIsNullOrderByIdAsc().stream().findFirst()
                            .orElseThrow(() -> new RuntimeException("기본 캐릭터가 없습니다."));
                });

        CharacterStat stat = CharacterStat.builder()
                .user(user)
                .character(gc)
                .level(1).exp(0)
                .atk(gc.getBaseAtk())
                .def(gc.getBaseDef())
                .hp(gc.getBaseHp())
                .maxHp(gc.getBaseHp())
                .doubleAttackChance(gc.getDoubleAttackChance())
                .isActive(true)
                .build();
        return new ArrayList<>(List.of(characterStatRepository.save(stat)));
    }
}
