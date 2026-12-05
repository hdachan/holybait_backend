package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 관리자 사이트: 게임 데이터 수정 (2026-12-05)
 * - 아이템, 몬스터, 퀘스트, 구역(stages), 행성(planets) + 행성에 구역 연결(planet_stages)
 * - 지우기는 없음: 배틀·유저 기록이 이 행들을 가리키고 있어서. 대신 숨기기(is_active)·연결 끊기
 * - 바꾸면 admin_logs 에 바뀐 칸만 기록
 */
@Service
@RequiredArgsConstructor
public class AdminGameService {

    // 퀘스트 종류·행동 (QuestService, 각 서비스의 progress 호출 값)
    public static final List<String> QUEST_TYPES = List.of("tutorial", "daily", "weekly", "achievement");
    public static final List<String> QUEST_ACTIONS = List.of(
            "create_routine", "log_workout", "battle_win", "check_character", "level_up", "total_steps");
    public static final List<String> ITEM_TYPES = List.of(Item.TYPE_EFFECT);

    private final EntityManager em;
    private final ItemRepository itemRepository;
    private final MonsterRepository monsterRepository;
    private final QuestRepository questRepository;
    private final StageRepository stageRepository;
    private final PlanetRepository planetRepository;
    private final PlanetStageRepository planetStageRepository;
    private final CharacterRepository characterRepository;
    private final AdminLogService adminLogService;

    // AdventureService 와 같은 설정 (신규 유저 시작 캐릭터)
    @org.springframework.beans.factory.annotation.Value("${game.starter-character-id:16}")
    private Long starterCharacterId;

    @Transactional(readOnly = true)
    public GameOptions options() {
        List<CharacterDto> characters = characterRepository.findAll().stream()
                .sorted(Comparator.comparing(GameCharacter::getId))
                .map(c -> new CharacterDto(c.getId(), c.getName(), c.getImageKey()))
                .toList();
        return new GameOptions(characters, QUEST_TYPES, QUEST_ACTIONS, ITEM_TYPES);
    }

    // ══════════ 캐릭터 (보기 전용) ══════════
    // 수정·추가는 없음: 뽑기가 DB 캐릭터 전부에서 고르고(숨기기 칸 없음), 앱 그림 연결이 코드에 고정이라

    @Transactional(readOnly = true)
    public List<CharacterInfoDto> characters() {
        Map<Long, Long> owners = new HashMap<>();
        Map<Long, Long> stats = new HashMap<>();
        em.createQuery("SELECT cs.character.id, COUNT(DISTINCT cs.user.id), COUNT(cs) FROM CharacterStat cs " +
                        "GROUP BY cs.character.id", Object[].class)
                .getResultList().forEach(r -> {
                    owners.put((Long) r[0], (Long) r[1]);
                    stats.put((Long) r[0], (Long) r[2]);
                });
        Map<Long, List<String>> drops = new HashMap<>();
        em.createQuery("SELECT m.dropCharacter.id, m.name FROM Monster m WHERE m.dropCharacter IS NOT NULL " +
                        "ORDER BY m.id", Object[].class)
                .getResultList().forEach(r -> drops.computeIfAbsent((Long) r[0], k -> new ArrayList<>())
                        .add((String) r[1]));
        return characterRepository.findAll().stream()
                .sorted(Comparator.comparing(GameCharacter::getId))
                .map(c -> new CharacterInfoDto(c.getId(), c.getName(), c.getDescription(), c.getImageKey(),
                        c.getBaseHp(), c.getBaseAtk(), c.getBaseDef(), c.getDoubleAttackChance(),
                        CharacterStat.growthRange(c.getImageKey()),
                        c.getId().equals(starterCharacterId),
                        owners.getOrDefault(c.getId(), 0L), stats.getOrDefault(c.getId(), 0L),
                        drops.getOrDefault(c.getId(), List.of())))
                .toList();
    }

    // ══════════ 아이템 ══════════

    @Transactional(readOnly = true)
    public List<ItemDto> items() {
        Map<Long, Long> owners = new HashMap<>();
        em.createQuery("SELECT ui.item.id, COUNT(ui) FROM UserItem ui GROUP BY ui.item.id", Object[].class)
                .getResultList().forEach(r -> owners.put((Long) r[0], (Long) r[1]));
        return em.createQuery("SELECT i FROM Item i ORDER BY i.type, i.sortOrder, i.id", Item.class)
                .getResultList().stream()
                .map(i -> itemDto(i, owners.getOrDefault(i.getId(), 0L)))
                .toList();
    }

    @Transactional
    public ItemDto createItem(Long adminId, ItemRequest r, String ip) {
        String type = AdminSupport.text(r.type(), "종류", 20, true);
        if (!ITEM_TYPES.contains(type)) throw new IllegalArgumentException("종류는 " + ITEM_TYPES + " 중에서 골라 주세요.");
        String key = AdminSupport.text(r.itemKey(), "아이템 키", 50, true);
        if (!key.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("아이템 키는 영어 소문자·숫자·_ 만 쓸 수 있어요. (예: ice_slash)");
        }
        boolean dup = !em.createQuery("SELECT i.id FROM Item i WHERE i.itemKey = :k", Long.class)
                .setParameter("k", key).setMaxResults(1).getResultList().isEmpty();
        if (dup) throw new IllegalArgumentException("이미 있는 아이템 키예요.");

        Item item = itemRepository.save(Item.builder()
                .type(type).itemKey(key)
                .name(AdminSupport.text(r.name(), "이름", 50, true))
                .description(AdminSupport.text(r.description(), "설명", 255, false))
                .priceKrw(r.priceKrw() == null ? null : AdminSupport.number(r.priceKrw(), "가격", 0, 1_000_000))
                .productId(AdminSupport.text(r.productId(), "상품 ID", 100, false))
                .isDefault(false)
                .sortOrder(AdminSupport.number(r.sortOrder(), "순서", 0, 10_000))
                .isActive(AdminSupport.flag(r.isActive()))
                .build());
        adminLogService.record(adminId, "ITEM_CREATE", "item#" + item.getId(),
                item.getName() + " (" + key + ")", ip);
        return itemDto(item, 0);
    }

    @Transactional
    public ItemDto updateItem(Long adminId, Long id, ItemRequest r, String ip) {
        Item i = itemRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("아이템을 찾을 수 없어요."));
        String name = AdminSupport.text(r.name(), "이름", 50, true);
        String desc = AdminSupport.text(r.description(), "설명", 255, false);
        Integer price = r.priceKrw() == null ? null : AdminSupport.number(r.priceKrw(), "가격", 0, 1_000_000);
        String productId = AdminSupport.text(r.productId(), "상품 ID", 100, false);
        int sort = AdminSupport.number(r.sortOrder(), "순서", 0, 10_000);
        boolean active = AdminSupport.flag(r.isActive());
        if (Boolean.TRUE.equals(i.getIsDefault()) && !active) {
            throw new IllegalArgumentException("기본 아이템은 숨길 수 없어요. (모든 유저의 기본 이펙트)");
        }
        var diff = new AdminSupport.Diff()
                .add("이름", i.getName(), name).add("설명", i.getDescription(), desc)
                .add("가격", i.getPriceKrw(), price).add("상품ID", i.getProductId(), productId)
                .add("순서", i.getSortOrder(), sort).add("판매", i.getIsActive(), active);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        i.adminUpdate(name, desc, price, productId, sort, active);
        adminLogService.record(adminId, "ITEM_UPDATE", "item#" + id + " " + i.getItemKey(), diff.toString(), ip);
        long owners = em.createQuery("SELECT COUNT(ui) FROM UserItem ui WHERE ui.item.id = :id", Long.class)
                .setParameter("id", id).getSingleResult();
        return itemDto(i, owners);
    }

    private static ItemDto itemDto(Item i, long owners) {
        return new ItemDto(i.getId(), i.getType(), i.getItemKey(), i.getName(), i.getDescription(),
                i.getPriceKrw(), i.getProductId(), i.getIsDefault(), i.getSortOrder(), i.getIsActive(), owners);
    }

    // ══════════ 몬스터 ══════════

    @Transactional(readOnly = true)
    public List<MonsterDto> monsters() {
        return em.createQuery("SELECT m FROM Monster m JOIN FETCH m.stage LEFT JOIN FETCH m.dropCharacter " +
                        "ORDER BY m.stage.id, m.level, m.id", Monster.class)
                .getResultList().stream().map(AdminGameService::monsterDto).toList();
    }

    @Transactional
    public MonsterDto createMonster(Long adminId, MonsterRequest r, String ip) {
        MonsterValues v = monsterValues(r);
        Monster m = monsterRepository.save(Monster.builder()
                .stage(v.stage).name(v.name).level(v.level).hp(v.hp).atk(v.atk).def(v.def)
                .expReward(v.exp).goldReward(v.gold).doubleAttackChance(v.doubleChance)
                .imageKey(v.imageKey).attackEffect(v.attackEffect)
                .dropCharacter(v.dropCharacter).dropChance(v.dropChance)
                .build());
        adminLogService.record(adminId, "MONSTER_CREATE", "monster#" + m.getId(),
                m.getName() + " → 구역 " + v.stage.getName() + ", Lv" + v.level, ip);
        return monsterDto(m);
    }

    @Transactional
    public MonsterDto updateMonster(Long adminId, Long id, MonsterRequest r, String ip) {
        Monster m = monsterRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("몬스터를 찾을 수 없어요."));
        MonsterValues v = monsterValues(r);
        var diff = new AdminSupport.Diff()
                .add("구역", m.getStage().getId(), v.stage.getId()).add("이름", m.getName(), v.name)
                .add("레벨", m.getLevel(), v.level).add("HP", m.getHp(), v.hp)
                .add("공격", m.getAtk(), v.atk).add("방어", m.getDef(), v.def)
                .add("경험치", m.getExpReward(), v.exp).add("골드", m.getGoldReward(), v.gold)
                .add("더블어택", m.getDoubleAttackChance(), v.doubleChance)
                .add("그림", m.getImageKey(), v.imageKey).add("공격이펙트", m.getAttackEffect(), v.attackEffect)
                .add("드롭캐릭터", m.getDropCharacter() == null ? null : m.getDropCharacter().getId(),
                        v.dropCharacter == null ? null : v.dropCharacter.getId())
                .add("드롭확률", m.getDropChance(), v.dropChance);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        m.adminUpdate(v.stage, v.name, v.level, v.hp, v.atk, v.def, v.exp, v.gold, v.doubleChance,
                v.imageKey, v.attackEffect, v.dropCharacter, v.dropChance);
        adminLogService.record(adminId, "MONSTER_UPDATE", "monster#" + id + " " + m.getName(), diff.toString(), ip);
        return monsterDto(m);
    }

    private record MonsterValues(Stage stage, String name, int level, int hp, int atk, int def, int exp,
                                 int gold, double doubleChance, String imageKey, String attackEffect,
                                 GameCharacter dropCharacter, double dropChance) {}

    private MonsterValues monsterValues(MonsterRequest r) {
        if (r.stageId() == null) throw new IllegalArgumentException("구역을 골라 주세요.");
        Stage stage = stageRepository.findById(r.stageId())
                .orElseThrow(() -> new IllegalArgumentException("구역을 찾을 수 없어요."));
        GameCharacter drop = null;
        if (r.dropCharacterId() != null) {
            drop = characterRepository.findById(r.dropCharacterId())
                    .orElseThrow(() -> new IllegalArgumentException("드롭 캐릭터를 찾을 수 없어요."));
        }
        double dropChance = AdminSupport.chance(r.dropChance() == null ? 0.0 : r.dropChance(), "드롭 확률");
        if (drop == null && dropChance > 0) {
            throw new IllegalArgumentException("드롭 캐릭터를 고르지 않았으면 드롭 확률은 0이어야 해요.");
        }
        String attackEffect = AdminSupport.text(r.attackEffect(), "공격 이펙트", 50, false);
        if (attackEffect != null && !attackEffect.matches("[a-z0-9_]+")) {
            throw new IllegalArgumentException("공격 이펙트는 영어 소문자·숫자·_ 만 쓸 수 있어요. (예: bite)");
        }
        return new MonsterValues(stage,
                AdminSupport.text(r.name(), "이름", 100, true),
                AdminSupport.number(r.level(), "레벨", 1, 999),
                AdminSupport.number(r.hp(), "HP", 1, 1_000_000),
                AdminSupport.number(r.atk(), "공격", 0, 100_000),
                AdminSupport.number(r.def(), "방어", 0, 100_000),
                AdminSupport.number(r.expReward(), "경험치 보상", 0, 1_000_000),
                AdminSupport.number(r.goldReward(), "골드 보상", 0, 1_000_000),
                AdminSupport.chance(r.doubleAttackChance(), "더블어택 확률"),
                AdminSupport.text(r.imageKey(), "그림 키", 100, true),
                attackEffect, drop, dropChance);
    }

    private static MonsterDto monsterDto(Monster m) {
        GameCharacter d = m.getDropCharacter();
        return new MonsterDto(m.getId(), m.getStage().getId(), m.getStage().getName(), m.getName(),
                m.getLevel(), m.getHp(), m.getAtk(), m.getDef(), m.getExpReward(), m.getGoldReward(),
                m.getDoubleAttackChance(), m.getImageKey(), m.getAttackEffect(),
                d == null ? null : d.getId(), d == null ? null : d.getName(), m.getDropChance());
    }

    // ══════════ 퀘스트 ══════════

    @Transactional(readOnly = true)
    public List<QuestDto> quests() {
        return em.createQuery("SELECT q FROM Quest q ORDER BY q.type, q.sortOrder, q.id", Quest.class)
                .getResultList().stream().map(AdminGameService::questDto).toList();
    }

    @Transactional
    public QuestDto createQuest(Long adminId, QuestRequest r, String ip) {
        String type = AdminSupport.text(r.type(), "종류", 20, true);
        if (!QUEST_TYPES.contains(type)) throw new IllegalArgumentException("종류는 " + QUEST_TYPES + " 중에서 골라 주세요.");
        String action = AdminSupport.text(r.actionType(), "행동", 50, true);
        if (!QUEST_ACTIONS.contains(action)) throw new IllegalArgumentException("행동은 " + QUEST_ACTIONS + " 중에서 골라 주세요.");
        Quest q = questRepository.save(Quest.builder()
                .type(type).actionType(action)
                .title(AdminSupport.text(r.title(), "제목", 100, true))
                .description(AdminSupport.text(r.description(), "설명", 255, false))
                .targetCount(AdminSupport.number(r.targetCount(), "목표 횟수", 1, 100_000_000))
                .rewardGold(AdminSupport.number(r.rewardGold(), "골드 보상", 0, 1_000_000))
                .rewardExp(AdminSupport.number(r.rewardExp(), "경험치 보상", 0, 1_000_000))
                .sortOrder(AdminSupport.number(r.sortOrder(), "순서", 0, 10_000))
                .isActive(AdminSupport.flag(r.isActive()))
                .build());
        adminLogService.record(adminId, "QUEST_CREATE", "quest#" + q.getId(),
                type + " / " + action + " / " + q.getTitle(), ip);
        return questDto(q);
    }

    @Transactional
    public QuestDto updateQuest(Long adminId, Long id, QuestRequest r, String ip) {
        Quest q = questRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("퀘스트를 찾을 수 없어요."));
        String title = AdminSupport.text(r.title(), "제목", 100, true);
        String desc = AdminSupport.text(r.description(), "설명", 255, false);
        int target = AdminSupport.number(r.targetCount(), "목표 횟수", 1, 100_000_000);
        int gold = AdminSupport.number(r.rewardGold(), "골드 보상", 0, 1_000_000);
        int exp = AdminSupport.number(r.rewardExp(), "경험치 보상", 0, 1_000_000);
        int sort = AdminSupport.number(r.sortOrder(), "순서", 0, 10_000);
        boolean active = AdminSupport.flag(r.isActive());
        var diff = new AdminSupport.Diff()
                .add("제목", q.getTitle(), title).add("설명", q.getDescription(), desc)
                .add("목표", q.getTargetCount(), target).add("골드", q.getRewardGold(), gold)
                .add("경험치", q.getRewardExp(), exp).add("순서", q.getSortOrder(), sort)
                .add("사용", q.getIsActive(), active);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        q.adminUpdate(title, desc, target, gold, exp, sort, active);
        adminLogService.record(adminId, "QUEST_UPDATE", "quest#" + id + " " + q.getActionType(), diff.toString(), ip);
        return questDto(q);
    }

    private static QuestDto questDto(Quest q) {
        return new QuestDto(q.getId(), q.getType(), q.getTitle(), q.getDescription(), q.getActionType(),
                q.getTargetCount(), q.getRewardGold(), q.getRewardExp(), q.getSortOrder(), q.getIsActive());
    }

    // ══════════ 구역 (stages) ══════════

    @Transactional(readOnly = true)
    public List<StageDto> stages() {
        Map<Long, Long> monsterCounts = new HashMap<>();
        em.createQuery("SELECT m.stage.id, COUNT(m) FROM Monster m GROUP BY m.stage.id", Object[].class)
                .getResultList().forEach(r -> monsterCounts.put((Long) r[0], (Long) r[1]));
        return stageRepository.findAllByOrderByIdAsc().stream()
                .map(s -> stageDto(s, monsterCounts.getOrDefault(s.getId(), 0L)))
                .toList();
    }

    @Transactional
    public StageDto createStage(Long adminId, StageRequest r, String ip) {
        StageValues v = stageValues(r);
        Stage s = stageRepository.save(Stage.builder()
                .name(v.name).description(v.description).minLevel(v.minLevel).maxLevel(v.maxLevel)
                .shoeCoinCost(v.cost).requiredSteps(v.steps).imageKey(v.imageKey).build());
        adminLogService.record(adminId, "STAGE_CREATE", "stage#" + s.getId(), s.getName(), ip);
        return stageDto(s, 0);
    }

    @Transactional
    public StageDto updateStage(Long adminId, Long id, StageRequest r, String ip) {
        Stage s = stageRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("구역을 찾을 수 없어요."));
        StageValues v = stageValues(r);
        var diff = new AdminSupport.Diff()
                .add("이름", s.getName(), v.name).add("설명", s.getDescription(), v.description)
                .add("최소레벨", s.getMinLevel(), v.minLevel).add("권장최대레벨", s.getMaxLevel(), v.maxLevel)
                .add("신발코인", s.getShoeCoinCost(), v.cost).add("필요걸음", s.getRequiredSteps(), v.steps)
                .add("그림", s.getImageKey(), v.imageKey);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        s.adminUpdate(v.name, v.description, v.minLevel, v.maxLevel, v.cost, v.steps, v.imageKey);
        adminLogService.record(adminId, "STAGE_UPDATE", "stage#" + id + " " + s.getName(), diff.toString(), ip);
        long monsters = em.createQuery("SELECT COUNT(m) FROM Monster m WHERE m.stage.id = :id", Long.class)
                .setParameter("id", id).getSingleResult();
        return stageDto(s, monsters);
    }

    private record StageValues(String name, String description, int minLevel, int maxLevel, int cost,
                               long steps, String imageKey) {}

    private StageValues stageValues(StageRequest r) {
        int min = AdminSupport.number(r.minLevel(), "최소 레벨", 1, 999);
        int max = AdminSupport.number(r.maxLevel(), "권장 최대 레벨", 1, 999);
        if (min > max) throw new IllegalArgumentException("최소 레벨이 권장 최대 레벨보다 클 수 없어요.");
        return new StageValues(
                AdminSupport.text(r.name(), "이름", 100, true),
                AdminSupport.text(r.description(), "설명", 255, false),
                min, max,
                AdminSupport.number(r.shoeCoinCost(), "신발코인 비용", 0, 10_000),
                AdminSupport.bigNumber(r.requiredSteps() == null ? 0L : r.requiredSteps(), "필요 누적 걸음", 0, 100_000_000L),
                AdminSupport.text(r.imageKey(), "그림 키", 100, false));
    }

    private static StageDto stageDto(Stage s, long monsters) {
        return new StageDto(s.getId(), s.getName(), s.getDescription(), s.getMinLevel(), s.getMaxLevel(),
                s.getShoeCoinCost(), s.getRequiredSteps(), s.getImageKey(), monsters);
    }

    // ══════════ 행성 (planets) + 구역 연결 ══════════

    @Transactional(readOnly = true)
    public List<PlanetDto> planets() {
        Map<Long, List<PlanetStageDto>> links = em.createQuery(
                        "SELECT ps FROM PlanetStage ps JOIN FETCH ps.stage ORDER BY ps.sortOrder, ps.id", PlanetStage.class)
                .getResultList().stream()
                .collect(Collectors.groupingBy(ps -> ps.getPlanet().getId(), LinkedHashMap::new,
                        Collectors.mapping(ps -> new PlanetStageDto(ps.getId(), ps.getStage().getId(),
                                ps.getStage().getName(), ps.getSortOrder()), Collectors.toList())));
        return em.createQuery("SELECT p FROM Planet p ORDER BY p.id", Planet.class).getResultList().stream()
                .map(p -> planetDto(p, links.getOrDefault(p.getId(), List.of())))
                .toList();
    }

    @Transactional
    public List<PlanetDto> createPlanet(Long adminId, PlanetRequest r, String ip) {
        Planet p = planetRepository.save(Planet.builder()
                .name(AdminSupport.text(r.name(), "이름", 100, true))
                .description(AdminSupport.text(r.description(), "설명", 2000, false))
                .imageKey(AdminSupport.text(r.imageKey(), "그림 키", 100, false))
                .theme(AdminSupport.text(r.theme(), "테마", 100, false))
                .isActive(AdminSupport.flag(r.isActive()))
                .build());
        adminLogService.record(adminId, "PLANET_CREATE", "planet#" + p.getId(), p.getName(), ip);
        return planets();
    }

    @Transactional
    public List<PlanetDto> updatePlanet(Long adminId, Long id, PlanetRequest r, String ip) {
        Planet p = findPlanet(id);
        String name = AdminSupport.text(r.name(), "이름", 100, true);
        String desc = AdminSupport.text(r.description(), "설명", 2000, false);
        String image = AdminSupport.text(r.imageKey(), "그림 키", 100, false);
        String theme = AdminSupport.text(r.theme(), "테마", 100, false);
        boolean active = AdminSupport.flag(r.isActive());
        var diff = new AdminSupport.Diff()
                .add("이름", p.getName(), name).add("설명", p.getDescription(), desc)
                .add("그림", p.getImageKey(), image).add("테마", p.getTheme(), theme)
                .add("공개", p.isActive(), active);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        p.adminUpdate(name, desc, image, theme, active);
        adminLogService.record(adminId, "PLANET_UPDATE", "planet#" + id + " " + p.getName(), diff.toString(), ip);
        return planets();
    }

    @Transactional
    public List<PlanetDto> linkStage(Long adminId, Long planetId, PlanetStageRequest r, String ip) {
        Planet p = findPlanet(planetId);
        if (r.stageId() == null) throw new IllegalArgumentException("구역을 골라 주세요.");
        Stage s = stageRepository.findById(r.stageId())
                .orElseThrow(() -> new IllegalArgumentException("구역을 찾을 수 없어요."));
        boolean exists = planetStageRepository.findAllByPlanetIdOrderBySortOrderAsc(planetId).stream()
                .anyMatch(ps -> ps.getStage().getId().equals(s.getId()));
        if (exists) throw new IllegalArgumentException("이미 이 행성에 연결된 구역이에요.");
        int sort = AdminSupport.number(r.sortOrder(), "순서", 1, 1000);
        planetStageRepository.save(PlanetStage.builder().planet(p).stage(s).sortOrder(sort).build());
        adminLogService.record(adminId, "PLANET_STAGE_LINK", "planet#" + planetId,
                s.getName() + " (stage#" + s.getId() + ") 연결, 순서 " + sort, ip);
        return planets();
    }

    @Transactional
    public List<PlanetDto> changeLinkOrder(Long adminId, Long linkId, PlanetStageRequest r, String ip) {
        PlanetStage ps = planetStageRepository.findById(linkId)
                .orElseThrow(() -> new IllegalArgumentException("연결을 찾을 수 없어요."));
        int sort = AdminSupport.number(r.sortOrder(), "순서", 1, 1000);
        if (ps.getSortOrder() == sort) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        int before = ps.getSortOrder();
        ps.changeSortOrder(sort);
        adminLogService.record(adminId, "PLANET_STAGE_ORDER", "planet#" + ps.getPlanet().getId(),
                ps.getStage().getName() + " 순서 " + before + " → " + sort, ip);
        return planets();
    }

    @Transactional
    public List<PlanetDto> unlinkStage(Long adminId, Long linkId, String ip) {
        PlanetStage ps = planetStageRepository.findById(linkId)
                .orElseThrow(() -> new IllegalArgumentException("연결을 찾을 수 없어요."));
        // 연결만 지움. 구역·몬스터·배틀 기록은 그대로 (배틀은 stage 가 아니라 monster 를 가리킴)
        String detail = ps.getStage().getName() + " (stage#" + ps.getStage().getId() + ") 연결 끊기";
        Long planetId = ps.getPlanet().getId();
        planetStageRepository.delete(ps);
        planetStageRepository.flush();
        adminLogService.record(adminId, "PLANET_STAGE_UNLINK", "planet#" + planetId, detail, ip);
        return planets();
    }

    private Planet findPlanet(Long id) {
        return planetRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("행성을 찾을 수 없어요."));
    }

    private static PlanetDto planetDto(Planet p, List<PlanetStageDto> stages) {
        return new PlanetDto(p.getId(), p.getName(), p.getDescription(), p.getImageKey(), p.getTheme(),
                p.isActive(), stages);
    }
}
