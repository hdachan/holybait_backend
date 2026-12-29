package com.holyhabit.holyhabit.controller.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 관리자 사이트 요청·응답 형식 (2026-12-05)
 * 엔티티를 그대로 내보내지 않고 필요한 칸만 담음 (지연 로딩·개인정보 노출 방지)
 */
public final class AdminDtos {

    private AdminDtos() {}

    // ── 유저 ──

    // kind: REAL(실제 유저 = 정상·정지) / PENDING(탈퇴 신청 30일 대기) / DONE(탈퇴 끝, 데이터 삭제됨)
    // deleteDueAt: 30일 대기면 데이터가 지워지는 날 (그 외 null)
    public record UserRow(Long id, String nickname, String email, String status,
                          LocalDateTime createdAt, LocalDateTime lastLoginAt, Long totalSteps,
                          String kind, LocalDateTime deletedAt, LocalDateTime deleteDueAt,
                          // 게스트 칸만: GUEST(게스트) / LEFT(기존 계정으로 감) / UNLINKED(구글 떨어짐), 짝 계정, 마지막 사용, 삭제 대상(90일 안 씀)
                          String guestType, Long pairUserId, LocalDateTime lastUsedAt, boolean deleteCandidate) {}

    // total = 지금 고른 구분(kind)의 검색 결과 수, 아래 셋은 검색어만 적용한 구분별 수
    public record UserPage(List<UserRow> users, long total, int page, int size,
                           long realCount, long pendingCount, long doneCount, long guestCount) {}

    public record CurrencyInfo(int gold, int shoeCoin) {}

    public record CharacterInfo(Long statId, String name, String imageKey, int level, int exp,
                                int atk, int def, int maxHp, boolean active) {}

    public record ItemOwnership(Long itemId, String type, String itemKey, String name,
                                boolean isDefault, boolean owned, boolean equipped,
                                String source, LocalDateTime acquiredAt, int quantity) {}

    public record BattleInfo(Long id, String monsterName, String result, boolean rewardsClaimed,
                             LocalDateTime createdAt) {}

    public record WorkoutInfo(Long id, String exerciseName, LocalDateTime loggedAt) {}

    public record StepInfo(LocalDate date, int steps) {}

    public record LoginInfo(LocalDateTime createdAt, String status, String ipAddress, String deviceInfo) {}

    public record UserDetail(UserRow user, String uuid, int slotCount, boolean consentCompleted,
                             boolean marketingAgreed, LocalDateTime deletedAt,
                             CurrencyInfo currency, List<CharacterInfo> characters,
                             List<ItemOwnership> items, long workoutCount,
                             List<WorkoutInfo> recentWorkouts, List<BattleInfo> recentBattles,
                             List<StepInfo> recentSteps, List<LoginInfo> recentLogins) {}

    public record StatusRequest(String status, String reason) {}

    /** 더하기(+) / 빼기(-) 양. 0이면 그 재화는 그대로 */
    public record CurrencyRequest(Integer gold, Integer shoeCoin, String reason) {}

    public record ItemGrantRequest(Long itemId, String reason, Integer count) {}

    // ── 게임 데이터 ──

    public record ItemDto(Long id, String type, String itemKey, String name, String description,
                          Integer priceKrw, String productId, Boolean isDefault, Integer sortOrder,
                          Boolean isActive, long ownerCount) {}

    public record ItemRequest(String type, String itemKey, String name, String description,
                              Integer priceKrw, String productId, Integer sortOrder, Boolean isActive) {}

    public record MonsterDto(Long id, Long stageId, String stageName, String name, int level, int hp,
                             int atk, int def, int expReward, int goldReward,
                             double doubleAttackChance, String imageKey, String attackEffect,
                             Long dropCharacterId, String dropCharacterName, double dropChance,
                             Integer skillDamage, Double skillChance, String skills, int realSkillDamage,
                             List<SkillDto> ownSkills, int mapSize) {} // ownSkills = 이 몬스터 전용 스킬 (비어 있으면 기본 스킬)

    public record MonsterRequest(Long stageId, String name, Integer level, Integer hp, Integer atk,
                                 Integer def, Integer expReward, Integer goldReward,
                                 Double doubleAttackChance, String imageKey, String attackEffect,
                                 Long dropCharacterId, Double dropChance,
                                 Integer skillDamage, Double skillChance, String skills) {}

    public record QuestDto(Long id, String type, String title, String description, String actionType,
                           Integer targetCount, Integer rewardGold, Integer rewardExp,
                           Integer sortOrder, Boolean isActive, Integer rewardShoeCoin,
                           String rewardItemKey, Integer rewardItemCount, String targetCode) {}

    public record QuestRequest(String type, String actionType, String title, String description,
                               Integer targetCount, Integer rewardGold, Integer rewardExp,
                               Integer sortOrder, Boolean isActive, Integer rewardShoeCoin,
                               String rewardItemKey, Integer rewardItemCount, String targetCode) {}

    public record StageDto(Long id, String name, String description, int minLevel, int maxLevel,
                           int shoeCoinCost, long requiredSteps, String imageKey, long monsterCount,
                           String code, Integer materialWin, Integer materialLose, Double pieceChance,
                           String pieceKeys, Integer mapRows, Integer mapCols) {}

    public record StageRequest(String name, String description, Integer minLevel, Integer maxLevel,
                               Integer shoeCoinCost, Long requiredSteps, String imageKey,
                               String code, Integer materialWin, Integer materialLose, Double pieceChance,
                               String pieceKeys, Integer mapRows, Integer mapCols) {}

    public record PlanetStageDto(Long linkId, Long stageId, String stageName, int sortOrder) {}

    public record PlanetDto(Long id, String name, String description, String imageKey, String theme,
                            boolean isActive, List<PlanetStageDto> stages) {}

    public record PlanetRequest(String name, String description, String imageKey, String theme,
                                Boolean isActive) {}

    public record PlanetStageRequest(Long stageId, Integer sortOrder) {}

    public record CharacterDto(Long id, String name, String imageKey, Long baseCharacterId) {}

    /** 재료·조각 고르는 목록 */
    public record MaterialDto(String itemKey, String name) {}

    /** 몬스터·퀘스트 칸을 고르는 목록 (드롭 캐릭터, 퀘스트 종류 등) */
    // ── 몬스터 스킬 ──
    public record SkillDto(Long id, Long monsterId, String code, String name, String kind, String anchor,
                           java.util.List<int[]> cells, Integer gridSize, double weight, int sortOrder, boolean hidden,
                           java.util.List<Double> rowWeights,
                           String effect, Integer effectTurns, Integer effectPower, Integer zoneTurns) {}

    public record SkillRequest(String name, String kind, String anchor, java.util.List<java.util.List<Integer>> cells,
                               Integer gridSize, Double weight, Integer sortOrder, Boolean hidden,
                               java.util.List<Double> rowWeights,
                               String effect, Integer effectTurns, Integer effectPower, Integer zoneTurns) {}

    public record SkillImportRequest(java.util.List<Long> skillIds) {}

    public record MapSizeRequest(Integer size) {}

    public record GameOptions(List<CharacterDto> characters, List<String> questTypes,
                              List<String> questActionTypes, List<String> itemTypes,
                              List<MaterialDto> materials, List<SkillDto> monsterSkills) {}

    // ── 현황 ──

    public record DailyCount(LocalDate date, long count) {}

    public record Stats(Map<String, Long> usersByStatus, long signupsToday, long googleLoginsToday,
                        long workoutUsersToday, long workoutLogsToday, long battlesToday,
                        long stepUsersToday, List<DailyCount> signupsLast14Days,
                        LocalDateTime serverTime) {}

    // 캐릭터 정보. growth = 레벨업 1번에 오르는 범위 {atkMin, atkMax, defMin, defMax, hpMin, hpMax}
    public record CharacterInfoDto(Long id, String name, String description, String imageKey,
                                   int baseHp, int baseAtk, int baseDef, double doubleAttackChance,
                                   int[] growth, Boolean isStarter, long ownerCount, long statCount,
                                   List<String> droppedBy, Long baseCharacterId, String baseCharacterName,
                                   String pieceKey, Integer skillDamage, Integer maxLevel,
                                   Integer gachaWeight, boolean isHidden) {}

    public record CharacterRequest(String name, String description, String imageKey, Integer baseHp,
                                   Integer baseAtk, Integer baseDef, Double doubleAttackChance,
                                   Long baseCharacterId, String pieceKey, Integer skillDamage, Integer maxLevel,
                                   Integer gachaWeight, Boolean isHidden) {}

    // ══════════ 게임 규칙 (2026-12-21) ══════════

    public record GameRuleDto(String key, String group, String label, String help,
                              int value, int defaultValue, int min, int max) {}

    /** requiredExp = 레벨마다 필요한 경험치 "22,22,…" (1→2레벨부터) */
    public record GameRules(List<GameRuleDto> rules, String requiredExp, String defaultRequiredExp) {}

    public record GameRulesRequest(Map<String, Integer> values, String requiredExp) {}

    // ══════════ 통계 (2026-12-05) ══════════

    // 몬스터별 배틀 결과 (기간 안에 시작된 배틀. 포기한 배틀은 서버에서 지워져 빠짐, 배틀은 30일 뒤 삭제)
    public record MonsterBalance(Long monsterId, String monsterName, int monsterLevel, int monsterHp,
                                 int monsterAtk, int monsterDef, Long stageId, String stageName,
                                 long battles, long wins, long losses, long unclaimed, long players,
                                 Double avgPlayerHp, Double avgPlayerAtk, Double avgPlayerDef) {}

    public record Balance(int days, List<MonsterBalance> monsters) {}

    public record EconomyDay(LocalDate date, long coinFromWorkout, long coinFromStep, long coinSpent,
                             long goldFromBattle, long goldFromQuest, long goldSpentGacha,
                             long goldSpentOther, long gachaCount) {}

    public record Holder(Long userId, String nickname, long amount) {}

    public record Economy(long totalGold, long totalShoeCoin, long walletCount,
                          long coinUsersToday, long capUsersToday, int dailyCap, int gachaCost,
                          List<EconomyDay> days, List<Holder> topGold, List<Holder> topCoin) {}

    public record StepSuspect(Long userId, String nickname, String status, long daysLogged,
                              long daysOver90k, long daysAtCap, long maxSteps, double avgSteps,
                              Long totalSteps) {}

    public record StepSuspects(int days, int minSteps, int cap, List<StepSuspect> users) {}

    // 퀘스트별 상태 수. 일일·주간은 최근 7일에 생긴 칸만, 초보자·업적은 전체
    public record QuestRate(Long questId, long inProgress, long completed, long claimed) {}

    // ══════════ 운동 종목 (2026-12-05) ══════════

    public record ExerciseDto(Long id, String name, String target, Boolean isHidden,
                              long logCount, long userCount, long routineCount) {}

    public record ExerciseRequest(String name, String target, Boolean isHidden) {}

    // 유저가 직접 추가한 운동 (이름 띄어쓰기·대소문자 무시하고 묶음)
    public record CustomExerciseRank(String name, String target, long userCount, List<String> spellings,
                                     Long officialId) {}

    public record ExerciseOverview(List<String> targets, List<ExerciseDto> officials,
                                   List<CustomExerciseRank> customRanking) {}
}
