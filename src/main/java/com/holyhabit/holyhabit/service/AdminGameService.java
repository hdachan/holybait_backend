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
            "create_routine", "log_workout", "battle_win", "check_character", "level_up", "total_steps",
            QuestService.ACTION_STAGE_CLEAR, QuestService.ACTION_WORKOUT_DAYS, QuestService.ACTION_WORKOUT_EXERCISES,
            QuestService.ACTION_WORKOUT_PARTS, QuestService.ACTION_WORKOUT_PARTS_DAYS, QuestService.ACTION_WORKOUT_STREAK);
    public static final List<String> ITEM_TYPES = List.of(Item.TYPE_EFFECT, Item.TYPE_MATERIAL);

    private final EntityManager em;
    private final ItemRepository itemRepository;
    private final MonsterRepository monsterRepository;
    private final QuestRepository questRepository;
    private final StageRepository stageRepository;
    private final PlanetRepository planetRepository;
    private final PlanetStageRepository planetStageRepository;
    private final CharacterRepository characterRepository;
    private final AdminLogService adminLogService;
    private final BattleSkillService battleSkillService;

    // AdventureService 와 같은 설정 (신규 유저 시작 캐릭터)
    @org.springframework.beans.factory.annotation.Value("${game.starter-character-id:16}")
    private Long starterCharacterId;

    @Transactional(readOnly = true)
    public GameOptions options() {
        List<CharacterDto> characters = characterRepository.findAll().stream()
                .sorted(Comparator.comparing(GameCharacter::getId))
                .map(c -> new CharacterDto(c.getId(), c.getName(), c.getImageKey(), c.getBaseCharacterId()))
                .toList();
        List<MaterialDto> materials = em.createQuery(
                        "SELECT i FROM Item i WHERE i.type = :t ORDER BY i.sortOrder, i.id", Item.class)
                .setParameter("t", Item.TYPE_MATERIAL).getResultList().stream()
                .map(i -> new MaterialDto(i.getItemKey(), i.getName())).toList();
        return new GameOptions(characters, QUEST_TYPES, QUEST_ACTIONS, ITEM_TYPES, materials,
                battleSkillService.list());
    }

    // ══════════ 캐릭터 ══════════
    // 전직 캐릭터 = baseCharacterId 가 있는 캐릭터. 앱에 그림이 없으면 이름을 적은 네모로 보임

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
        List<GameCharacter> all = characterRepository.findAll();
        Map<Long, String> names = all.stream().collect(Collectors.toMap(GameCharacter::getId, GameCharacter::getName));
        return all.stream()
                .sorted(Comparator.comparing(GameCharacter::getId))
                .map(c -> new CharacterInfoDto(c.getId(), c.getName(), c.getDescription(), c.getImageKey(),
                        c.getBaseHp(), c.getBaseAtk(), c.getBaseDef(), c.getDoubleAttackChance(),
                        CharacterStat.growthRange(),
                        c.getId().equals(starterCharacterId),
                        owners.getOrDefault(c.getId(), 0L), stats.getOrDefault(c.getId(), 0L),
                        drops.getOrDefault(c.getId(), List.of()),
                        c.getBaseCharacterId(), names.get(c.getBaseCharacterId()),
                        c.getPieceKey(), c.getSkillDamage(), c.getMaxLevel(), c.getGachaWeight(), c.hidden()))
                .toList();
    }

    @Transactional
    public List<CharacterInfoDto> createCharacter(Long adminId, CharacterRequest r, String ip) {
        Long base = r.baseCharacterId();
        if (base != null) {
            GameCharacter b = characterRepository.findById(base)
                    .orElseThrow(() -> new IllegalArgumentException("전직 전 캐릭터를 찾을 수 없어요."));
            if (b.getBaseCharacterId() != null) {
                throw new IllegalArgumentException("전직한 캐릭터가 또 전직하는 건 아직 안 돼요. 기본 캐릭터를 골라 주세요.");
            }
        }
        CharacterValues v = characterValues(r, base);
        GameCharacter c = characterRepository.save(GameCharacter.builder()
                .name(v.name).description(v.description).imageKey(v.imageKey)
                .baseHp(v.hp).baseAtk(v.atk).baseDef(v.def).doubleAttackChance(v.doubleChance)
                .baseCharacterId(base).pieceKey(v.pieceKey).skillDamage(v.skill).maxLevel(v.maxLevel)
                .gachaWeight(v.weight).isHidden(v.hidden).build());
        adminLogService.record(adminId, "CHARACTER_CREATE", "character#" + c.getId(),
                c.getName() + (base == null ? " (기본)" : " (캐릭터 #" + base + "의 전직)"), ip);
        return characters();
    }

    @Transactional
    public List<CharacterInfoDto> updateCharacter(Long adminId, Long id, CharacterRequest r, String ip) {
        GameCharacter c = characterRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("캐릭터를 찾을 수 없어요."));
        CharacterValues v = characterValues(r, c.getBaseCharacterId());
        if (v.hidden && id.equals(starterCharacterId)) {
            throw new IllegalArgumentException("시작 캐릭터는 숨길 수 없어요.");
        }
        var diff = new AdminSupport.Diff()
                .add("이름", c.getName(), v.name).add("설명", c.getDescription(), v.description)
                .add("그림", c.getImageKey(), v.imageKey).add("시작체력", c.getBaseHp(), v.hp)
                .add("시작공격", c.getBaseAtk(), v.atk).add("시작방어", c.getBaseDef(), v.def)
                .add("더블어택", c.getDoubleAttackChance(), v.doubleChance).add("조각", c.getPieceKey(), v.pieceKey)
                .add("스킬데미지", c.getSkillDamage(), v.skill).add("최고레벨", c.getMaxLevel(), v.maxLevel)
                .add("뽑기비율", c.getGachaWeight(), v.weight).add("숨김", c.hidden(), v.hidden);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        c.adminUpdate(v.name, v.description, v.imageKey, v.hp, v.atk, v.def, v.doubleChance,
                v.pieceKey, v.skill, v.maxLevel, v.weight, v.hidden);
        if (c.getBaseCharacterId() == null && GameCharacter.pickRandom(
                characterRepository.findAllByBaseCharacterIdIsNullOrderByIdAsc(), new Random()) == null) {
            throw new IllegalArgumentException("뽑기에 나올 캐릭터가 하나도 없게 돼요.");
        }
        adminLogService.record(adminId, "CHARACTER_UPDATE", "character#" + id + " " + c.getName(), diff.toString(), ip);
        return characters();
    }

    private record CharacterValues(String name, String description, String imageKey, int hp, int atk, int def,
                                   double doubleChance, String pieceKey, Integer skill, Integer maxLevel,
                                   Integer weight, boolean hidden) {}

    private CharacterValues characterValues(CharacterRequest r, Long baseCharacterId) {
        boolean evolved = baseCharacterId != null;
        String piece = AdminSupport.text(r.pieceKey(), "전직 조각", 50, false);
        if (evolved) {
            if (piece == null) throw new IllegalArgumentException("전직에 쓸 조각을 골라 주세요.");
            requireMaterial(piece);
            if (Item.KEY_COMMON_MATERIAL.equals(piece)) throw new IllegalArgumentException("흔한 재료로는 전직할 수 없어요.");
        }
        String image = AdminSupport.text(r.imageKey(), "그림 키", 100, true);
        if (!image.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("그림 키는 영어·숫자·_ 만 쓸 수 있어요. (예: char_holy_evo2)");
        }
        return new CharacterValues(
                AdminSupport.text(r.name(), "이름", 100, true),
                AdminSupport.text(r.description(), "설명", 255, false), image,
                AdminSupport.number(r.baseHp(), "시작 체력", 1, 1_000_000),
                AdminSupport.number(r.baseAtk(), "시작 공격력", 1, 100_000),
                AdminSupport.number(r.baseDef(), "시작 방어력", 0, 100_000),
                AdminSupport.chance(r.doubleAttackChance(), "더블어택 확률"),
                evolved ? piece : null,
                optional(r.skillDamage(), "스킬 데미지", 0, 100_000),
                optional(r.maxLevel(), "최고 레벨", 2, 100),
                evolved ? null : optional(r.gachaWeight(), "뽑기 비율", 0, 1000),
                AdminSupport.flag(r.isHidden()));
    }

    /** 비워 두면 null (= 기본값 사용) */
    private static Integer optional(Integer value, String label, int min, int max) {
        return value == null ? null : AdminSupport.number(value, label, min, max);
    }

    private void requireMaterial(String key) {
        if (itemRepository.findByItemKey(key).filter(i -> Item.TYPE_MATERIAL.equals(i.getType())).isEmpty()) {
            throw new IllegalArgumentException("재료를 찾을 수 없어요: " + key);
        }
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
        if (Item.KEY_COMMON_MATERIAL.equals(i.getItemKey()) && !active) {
            throw new IllegalArgumentException("흔한 재료는 숨길 수 없어요.");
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
        List<Monster> list = em.createQuery("SELECT m FROM Monster m JOIN FETCH m.stage LEFT JOIN FETCH m.dropCharacter " +
                        "ORDER BY m.stage.id, m.level, m.id", Monster.class)
                .getResultList();
        Map<Long, List<SkillDto>> own = battleSkillService.ownByMonster();
        return list.stream().map(m -> monsterDto(m, own.getOrDefault(m.getId(), List.of()))).toList();
    }

    @Transactional
    public MonsterDto createMonster(Long adminId, MonsterRequest r, String ip) {
        MonsterValues v = monsterValues(r);
        Monster m = monsterRepository.save(Monster.builder()
                .stage(v.stage).name(v.name).level(v.level).hp(v.hp).atk(v.atk).def(v.def)
                .expReward(v.exp).goldReward(v.gold).doubleAttackChance(v.doubleChance)
                .imageKey(v.imageKey).attackEffect(v.attackEffect)
                .dropCharacter(v.dropCharacter).dropChance(v.dropChance)
                .skillDamage(v.skillDamage).skillChance(v.skillChance).skills(v.skills)
                .build());
        adminLogService.record(adminId, "MONSTER_CREATE", "monster#" + m.getId(),
                m.getName() + " → 구역 " + v.stage.getName() + ", Lv" + v.level, ip);
        return monsterDto(m, battleSkillService.listForMonster(m.getId()));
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
                .add("드롭확률", m.getDropChance(), v.dropChance)
                .add("스킬데미지", m.getSkillDamage(), v.skillDamage).add("스킬확률", m.getSkillChance(), v.skillChance)
                .add("스킬", m.getSkills(), v.skills);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        m.adminUpdate(v.stage, v.name, v.level, v.hp, v.atk, v.def, v.exp, v.gold, v.doubleChance,
                v.imageKey, v.attackEffect, v.dropCharacter, v.dropChance,
                v.skillDamage, v.skillChance, v.skills);
        adminLogService.record(adminId, "MONSTER_UPDATE", "monster#" + id + " " + m.getName(), diff.toString(), ip);
        return monsterDto(m, battleSkillService.listForMonster(m.getId()));
    }

    private record MonsterValues(Stage stage, String name, int level, int hp, int atk, int def, int exp,
                                 int gold, double doubleChance, String imageKey, String attackEffect,
                                 GameCharacter dropCharacter, double dropChance,
                                 Integer skillDamage, Double skillChance, String skills) {}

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
        // 드롭 캐릭터를 안 고르고 확률만 있으면 = 기본 캐릭터 중 하나가 랜덤으로 나옴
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
                attackEffect, drop, dropChance,
                optional(r.skillDamage(), "스킬 데미지", 0, 100_000),
                r.skillChance() == null ? null : AdminSupport.chance(r.skillChance(), "스킬 확률"),
                monsterSkills(r.skills()));
    }

    // "스킬번호:비율,..." 검사 (BattleSkillService). 비우면 null = 숨기지 않은 스킬 전부, 각 스킬 기본 비율
    private String monsterSkills(String text) {
        return battleSkillService.normalizeMonsterSkills(text);
    }

    private static MonsterDto monsterDto(Monster m, List<SkillDto> ownSkills) {
        GameCharacter d = m.getDropCharacter();
        return new MonsterDto(m.getId(), m.getStage().getId(), m.getStage().getName(), m.getName(),
                m.getLevel(), m.getHp(), m.getAtk(), m.getDef(), m.getExpReward(), m.getGoldReward(),
                m.getDoubleAttackChance(), m.getImageKey(), m.getAttackEffect(),
                d == null ? null : d.getId(), d == null ? null : d.getName(), m.getDropChance(),
                m.getSkillDamage(), m.getSkillChance(), m.getSkills(), m.battleSkillDamage(), ownSkills,
                BattleSkillService.mapSize(m.getStage()));
    }

    // 몬스터 화면에서 맵 크기 바꾸기 = 그 몬스터의 스테이지 맵 크기 (같은 스테이지 몬스터 모두)
    @Transactional
    public MonsterDto changeMonsterMapSize(Long adminId, Long monsterId, Integer size, String ip) {
        Monster m = monsterRepository.findById(monsterId).orElseThrow(() -> new IllegalArgumentException("몬스터를 찾을 수 없어요."));
        int n = AdminSupport.number(size, "맵 크기", 3, 5);
        Stage stage = m.getStage();
        int before = BattleSkillService.mapSize(stage);
        if (before == n) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        stage.changeMapSize(n);
        adminLogService.record(adminId, "STAGE_MAP_SIZE", "stage#" + stage.getId() + " " + stage.getName(),
                "맵 " + before + "×" + before + " → " + n + "×" + n + " (몬스터 화면에서)", ip);
        return monsterDto(m, battleSkillService.listForMonster(m.getId()));
    }

    // 몬스터 전용 스킬: 지금 쓰는 기본 스킬을 복사해서 시작
    @Transactional
    public List<SkillDto> copySkillsToMonster(Long adminId, Long monsterId, String ip) {
        Monster m = monsterRepository.findById(monsterId).orElseThrow(() -> new IllegalArgumentException("몬스터를 찾을 수 없어요."));
        return battleSkillService.copyDefaultsToMonster(adminId, monsterId, m.getSkills(), BattleSkillService.mapSize(m.getStage()), ip);
    }

    @Transactional
    public List<SkillDto> importSkillsToMonster(Long adminId, Long monsterId, List<Long> skillIds, String ip) {
        Monster m = monsterRepository.findById(monsterId).orElseThrow(() -> new IllegalArgumentException("몬스터를 찾을 수 없어요."));
        return battleSkillService.importToMonster(adminId, monsterId, skillIds, BattleSkillService.mapSize(m.getStage()), ip);
    }

    @Transactional
    public SkillDto createMonsterSkill(Long adminId, Long monsterId, SkillRequest r, String ip) {
        Monster m = monsterRepository.findById(monsterId).orElseThrow(() -> new IllegalArgumentException("몬스터를 찾을 수 없어요."));
        return battleSkillService.create(adminId, monsterId, r, BattleSkillService.mapSize(m.getStage()), ip);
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
        String code = null;
        if (QuestService.ACTION_STAGE_CLEAR.equals(action)) {
            code = AdminSupport.text(r.targetCode(), "깰 스테이지", 10, true);
            requireStageCode(code);
        }
        QuestReward reward = questReward(r);
        Quest q = questRepository.save(Quest.builder()
                .targetCode(code).rewardShoeCoin(reward.coin)
                .rewardItemKey(reward.itemKey).rewardItemCount(reward.count)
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

    private record QuestReward(Integer coin, String itemKey, Integer count) {}

    private QuestReward questReward(QuestRequest r) {
        String key = AdminSupport.text(r.rewardItemKey(), "재료 보상", 50, false);
        if (key != null) requireMaterial(key);
        return new QuestReward(optional(r.rewardShoeCoin(), "신발코인 보상", 0, 100_000), key,
                key == null ? null : AdminSupport.number(r.rewardItemCount(), "재료 보상 개수", 1, 10_000));
    }

    private void requireStageCode(String code) {
        if (em.createQuery("SELECT COUNT(s) FROM Stage s WHERE s.code = :c", Long.class)
                .setParameter("c", code).getSingleResult() == 0) {
            throw new IllegalArgumentException("스테이지 번호를 찾을 수 없어요: " + code);
        }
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
        QuestReward reward = questReward(r);
        var diff = new AdminSupport.Diff()
                .add("제목", q.getTitle(), title).add("설명", q.getDescription(), desc)
                .add("목표", q.getTargetCount(), target).add("골드", q.getRewardGold(), gold)
                .add("경험치", q.getRewardExp(), exp).add("순서", q.getSortOrder(), sort)
                .add("사용", q.getIsActive(), active)
                .add("신발코인", q.getRewardShoeCoin(), reward.coin).add("재료", q.getRewardItemKey(), reward.itemKey)
                .add("재료개수", q.getRewardItemCount(), reward.count);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        q.adminUpdate(title, desc, target, gold, exp, sort, active, reward.coin, reward.itemKey, reward.count);
        adminLogService.record(adminId, "QUEST_UPDATE", "quest#" + id + " " + q.getActionType(), diff.toString(), ip);
        return questDto(q);
    }

    private static QuestDto questDto(Quest q) {
        return new QuestDto(q.getId(), q.getType(), q.getTitle(), q.getDescription(), q.getActionType(),
                q.getTargetCount(), q.getRewardGold(), q.getRewardExp(), q.getSortOrder(), q.getIsActive(),
                q.getRewardShoeCoin(), q.getRewardItemKey(), q.getRewardItemCount(), q.getTargetCode());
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
        StageValues v = stageValues(r, null);
        Stage s = stageRepository.save(Stage.builder()
                .name(v.name).description(v.description).minLevel(v.minLevel).maxLevel(v.maxLevel)
                .shoeCoinCost(v.cost).requiredSteps(v.steps).imageKey(v.imageKey)
                .code(v.code).materialWin(v.materialWin).materialLose(v.materialLose)
                .pieceChance(v.pieceChance).pieceKeys(v.pieceKeys).mapRows(v.rows).mapCols(v.cols).build());
        adminLogService.record(adminId, "STAGE_CREATE", "stage#" + s.getId(), s.getName(), ip);
        return stageDto(s, 0);
    }

    @Transactional
    public StageDto updateStage(Long adminId, Long id, StageRequest r, String ip) {
        Stage s = stageRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("구역을 찾을 수 없어요."));
        StageValues v = stageValues(r, s);
        var diff = new AdminSupport.Diff()
                .add("이름", s.getName(), v.name).add("설명", s.getDescription(), v.description)
                .add("최소레벨", s.getMinLevel(), v.minLevel).add("권장최대레벨", s.getMaxLevel(), v.maxLevel)
                .add("신발코인", s.getShoeCoinCost(), v.cost).add("필요걸음", s.getRequiredSteps(), v.steps)
                .add("그림", s.getImageKey(), v.imageKey).add("번호", s.getCode(), v.code)
                .add("이기면재료", s.getMaterialWin(), v.materialWin).add("지면재료", s.getMaterialLose(), v.materialLose)
                .add("조각확률", s.getPieceChance(), v.pieceChance).add("조각", s.getPieceKeys(), v.pieceKeys)
                .add("맵줄", s.getMapRows(), v.rows).add("맵칸", s.getMapCols(), v.cols);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        s.adminUpdate(v.name, v.description, v.minLevel, v.maxLevel, v.cost, v.steps, v.imageKey,
                v.code, v.materialWin, v.materialLose, v.pieceChance, v.pieceKeys, v.rows, v.cols);
        adminLogService.record(adminId, "STAGE_UPDATE", "stage#" + id + " " + s.getName(), diff.toString(), ip);
        long monsters = em.createQuery("SELECT COUNT(m) FROM Monster m WHERE m.stage.id = :id", Long.class)
                .setParameter("id", id).getSingleResult();
        return stageDto(s, monsters);
    }

    private record StageValues(String name, String description, int minLevel, int maxLevel, int cost,
                               long steps, String imageKey, String code, Integer materialWin,
                               Integer materialLose, Double pieceChance, String pieceKeys,
                               Integer rows, Integer cols) {}

    // 최소 레벨·필요 걸음은 지금 게임에서 안 씀 → 안 보내면 원래 값 그대로
    private StageValues stageValues(StageRequest r, Stage old) {
        int min = r.minLevel() != null ? AdminSupport.number(r.minLevel(), "최소 레벨", 1, 999)
                : old == null ? 1 : old.getMinLevel();
        int max = AdminSupport.number(r.maxLevel(), "권장 레벨", 1, 999);
        long steps = r.requiredSteps() != null ? r.requiredSteps() : old == null ? 0 : old.getRequiredSteps();
        String code = AdminSupport.text(r.code(), "스테이지 번호", 10, false);
        checkStageCode(code, old);
        String pieces = AdminSupport.text(r.pieceKeys(), "조각", 255, false);
        if (pieces != null) {
            for (String key : pieces.split(",")) requireMaterial(key.trim());
        }
        Double pieceChance = r.pieceChance() == null ? null : AdminSupport.chance(r.pieceChance(), "조각 확률");
        if (pieceChance != null && pieceChance > 0 && pieces == null) {
            throw new IllegalArgumentException("조각 확률을 정했으면 나올 조각도 골라 주세요.");
        }
        return new StageValues(
                AdminSupport.text(r.name(), "이름", 100, true),
                AdminSupport.text(r.description(), "설명", 255, false),
                min, max,
                AdminSupport.number(r.shoeCoinCost(), "신발코인 비용", 0, 10_000),
                AdminSupport.bigNumber(steps, "필요 누적 걸음", 0, 100_000_000L),
                AdminSupport.text(r.imageKey(), "그림 키", 100, false), code,
                optional(r.materialWin(), "이기면 재료", 0, 10_000),
                optional(r.materialLose(), "지면 재료", 0, 10_000),
                pieceChance, pieces,
                optional(r.mapRows(), "맵 줄 수", 3, 5), optional(r.mapCols(), "맵 칸 수", 3, 5));
    }

    // 번호(1-1)는 겹치면 안 되고, "1-1 깨기" 퀘스트가 쓰는 번호는 바꾸지 않음
    private void checkStageCode(String code, Stage old) {
        String before = old == null ? null : old.getCode();
        if (Objects.equals(code, before)) return;
        if (code != null && em.createQuery("SELECT COUNT(s) FROM Stage s WHERE s.code = :c", Long.class)
                .setParameter("c", code).getSingleResult() > 0) {
            throw new IllegalArgumentException("이미 있는 스테이지 번호예요: " + code);
        }
        if (before != null && em.createQuery("SELECT COUNT(q) FROM Quest q WHERE q.targetCode = :c", Long.class)
                .setParameter("c", before).getSingleResult() > 0) {
            throw new IllegalArgumentException("퀘스트가 이 번호(" + before + ")를 쓰고 있어서 바꿀 수 없어요.");
        }
    }

    private static StageDto stageDto(Stage s, long monsters) {
        return new StageDto(s.getId(), s.getName(), s.getDescription(), s.getMinLevel(), s.getMaxLevel(),
                s.getShoeCoinCost(), s.getRequiredSteps(), s.getImageKey(), monsters,
                s.getCode(), s.getMaterialWin(), s.getMaterialLose(), s.getPieceChance(), s.getPieceKeys(),
                s.getMapRows(), s.getMapCols());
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
