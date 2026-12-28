package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.QuestResponse;
import com.holyhabit.holyhabit.entity.Item;
import com.holyhabit.holyhabit.entity.Quest;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserQuest;
import com.holyhabit.holyhabit.repository.ItemRepository;
import com.holyhabit.holyhabit.repository.QuestRepository;
import com.holyhabit.holyhabit.repository.StageClearRepository;
import com.holyhabit.holyhabit.repository.UserQuestRepository;
import com.holyhabit.holyhabit.repository.UserRepository;
import com.holyhabit.holyhabit.repository.WorkoutLogRepository;
import com.holyhabit.holyhabit.entity.WorkoutLog;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuestService {

    public static final String ACTION_STAGE_CLEAR = "stage_clear";
    // 운동 기록을 보고 세는 퀘스트 (2026-12-24). 기간 = 일일 오늘 / 주간 이번 주(월~일) / 그 외 전체
    public static final String ACTION_WORKOUT_DAYS = "workout_days";           // 운동한 날 수
    public static final String ACTION_WORKOUT_EXERCISES = "workout_exercises"; // 운동한 종목 수
    public static final String ACTION_WORKOUT_PARTS = "workout_parts";         // 운동한 부위 수
    public static final String ACTION_WORKOUT_PARTS_DAYS = "workout_parts_days"; // 부위 수와 날 수 중 작은 쪽 (하루에 몰아서 못 깸)
    public static final String ACTION_WORKOUT_STREAK = "workout_streak";       // 최고 연속 운동 (하루 쉬는 건 괜찮음)
    public static final List<String> WORKOUT_ACTIONS = List.of(ACTION_WORKOUT_DAYS, ACTION_WORKOUT_EXERCISES,
            ACTION_WORKOUT_PARTS, ACTION_WORKOUT_PARTS_DAYS, ACTION_WORKOUT_STREAK);
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final QuestRepository questRepository;
    private final UserQuestRepository userQuestRepository;
    private final UserRepository userRepository;
    private final CurrencyService currencyService;
    private final PeriodQuestService periodQuestService;
    private final StageClearRepository stageClearRepository;
    private final ItemRepository itemRepository;
    private final ItemService itemService;
    private final WorkoutLogRepository workoutLogRepository;

    // ── 오늘 날짜 기준 periodKey (daily) ──
    // 예: "2026-09-19"
    private String todayPeriodKey() {
        return LocalDate.now(KST).toString();
    }

    // ── 이번 주 기준 periodKey (weekly, 월요일 시작) ──
    // 예: "2026-W38"
    private String thisWeekPeriodKey() {
        LocalDate today = LocalDate.now(KST);
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        int week = monday.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
        int year = monday.get(IsoFields.WEEK_BASED_YEAR);
        return year + "-W" + week;
    }

    // type에 맞는 현재 periodKey 반환 (tutorial은 null)
    private String currentPeriodKeyFor(String type) {
        return switch (type) {
            case "daily" -> todayPeriodKey();
            case "weekly" -> thisWeekPeriodKey();
            default -> null; // tutorial, achievement 등
        };
    }

    // ── 내 퀘스트 목록 조회 (type별) ──
    @Transactional
    public List<QuestResponse> getMyQuests(Long userId, String type) {
        String periodKey = currentPeriodKeyFor(type);
        initUserQuestsIfNeeded(userId, type, periodKey);

        List<UserQuest> userQuests;
        if (periodKey == null) {
            // tutorial, achievement 등 periodKey 없는 타입
            userQuests = userQuestRepository.findByUserIdAndTypeNoPeriod(userId, type);
        } else {
            userQuests = userQuestRepository
                    .findAllByUserIdAndTypeAndPeriodKey(userId, type, periodKey);
        }

        syncStageClears(userId, userQuests);
        syncWorkoutQuests(userId, type, userQuests);

        return userQuests.stream().map(uq -> new QuestResponse(
                uq.getQuest().getId(),
                uq.getQuest().getTitle(),
                uq.getQuest().getDescription(),
                uq.getQuest().getActionType(),
                uq.getProgress(),
                uq.getQuest().getTargetCount(),
                uq.getStatus(),
                uq.getQuest().getRewardGold(),
                uq.getQuest().getRewardExp(),
                orZero(uq.getQuest().getRewardShoeCoin()),
                rewardItem(uq.getQuest()) == null ? null : rewardItem(uq.getQuest()).getName(),
                orZero(uq.getQuest().getRewardItemCount())
        )).toList();
    }

    // "1-1 깨기" 퀘스트: 이긴 기록(stage_clears)을 보고 완료로 바꿈 → 퀘스트가 생기기 전에 깬 스테이지도 인정
    static void applyStageClears(List<UserQuest> userQuests, Set<String> clearedCodes) {
        for (UserQuest uq : userQuests) {
            if (ACTION_STAGE_CLEAR.equals(uq.getQuest().getActionType())
                    && "in_progress".equals(uq.getStatus())
                    && clearedCodes.contains(uq.getQuest().getTargetCode())) {
                uq.setProgressValue(uq.getQuest().getTargetCount());
            }
        }
    }

    private void syncStageClears(Long userId, List<UserQuest> userQuests) {
        if (userQuests.stream().anyMatch(uq -> ACTION_STAGE_CLEAR.equals(uq.getQuest().getActionType())
                && "in_progress".equals(uq.getStatus()))) {
            applyStageClears(userQuests, stageClearRepository.findStageCodesByUserId(userId));
        }
    }

    // 운동 퀘스트: 운동 기록을 직접 세서 진행도로 (숫자는 올라가기만 함)
    private void syncWorkoutQuests(Long userId, String type, List<UserQuest> userQuests) {
        List<UserQuest> targets = userQuests.stream()
                .filter(uq -> WORKOUT_ACTIONS.contains(uq.getQuest().getActionType()) && "in_progress".equals(uq.getStatus()))
                .toList();
        if (targets.isEmpty()) return;
        LocalDate today = LocalDate.now(KST);
        LocalDate from = switch (type) {
            case "daily" -> today;
            case "weekly" -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            default -> LocalDate.of(2000, 1, 1);
        };
        LocalDate to = "daily".equals(type) ? today.plusDays(1) : "weekly".equals(type) ? from.plusDays(7) : today.plusDays(1);
        List<WorkoutRow> rows = workoutLogRepository.findAllInRange(userId, from.atStartOfDay(), to.atStartOfDay()).stream()
                .map(w -> new WorkoutRow(w.getLoggedAt().toLocalDate(), w.getExercise().getId(), w.getExercise().getTarget()))
                .toList();
        for (UserQuest uq : targets) {
            int value = Math.min(workoutValue(uq.getQuest().getActionType(), rows, today), uq.getQuest().getTargetCount());
            if (value > uq.getProgress()) uq.setProgressValue(value);
        }
    }

    record WorkoutRow(LocalDate date, Long exerciseId, String target) {}

    static int workoutValue(String action, List<WorkoutRow> rows, LocalDate today) {
        Set<LocalDate> days = new HashSet<>();
        Set<Long> exercises = new HashSet<>();
        Set<String> parts = new HashSet<>();
        for (WorkoutRow r : rows) {
            days.add(r.date());
            exercises.add(r.exerciseId());
            if (r.target() != null) parts.add(r.target());
        }
        return switch (action) {
            case ACTION_WORKOUT_DAYS -> days.size();
            case ACTION_WORKOUT_EXERCISES -> exercises.size();
            case ACTION_WORKOUT_PARTS -> parts.size();
            case ACTION_WORKOUT_PARTS_DAYS -> Math.min(parts.size(), days.size());
            case ACTION_WORKOUT_STREAK -> WorkoutService.calculateStreak(days.stream().sorted().toList(), today).best();
            default -> 0;
        };
    }

    private Item rewardItem(Quest quest) {
        return quest.getRewardItemKey() == null || orZero(quest.getRewardItemCount()) <= 0 ? null
                : itemRepository.findByItemKey(quest.getRewardItemKey()).orElse(null);
    }

    private static int orZero(Integer v) {
        return v == null ? 0 : v;
    }

    // 유저가 처음 조회할 때 (또는 새 주기 시작 시) UserQuest 자동 생성
    @Transactional
    public void initUserQuestsIfNeeded(Long userId, String type, String periodKey) {
        // 유저 행을 먼저 잠가 같은 유저의 동시 요청을 한 줄로 세움
        // (튜토리얼·업적은 periodKey가 NULL이라 MySQL 유니크 제약이 중복을 막지 못함)
        // ⚠️ 잠금은 이 트랜잭션의 첫 조회여야 함 — MySQL 기본 격리 수준(REPEATABLE READ)은
        //    첫 일반 조회 시점의 데이터를 계속 보여주므로, 잠금 전에 조회하면
        //    다른 요청이 방금 만든 행을 못 보고 또 만들 수 있음
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));

        List<Quest> quests = questRepository.findAllByTypeAndIsActiveTrueOrderBySortOrder(type);

        for (Quest quest : quests) {
            boolean exists = userQuestExists(userId, quest.getId(), periodKey);

            if (!exists) {
                userQuestRepository.save(UserQuest.builder()
                        .user(user)
                        .quest(quest)
                        .periodKey(periodKey)
                        .progress(0)
                        .status("in_progress")
                        .build());
                log.info("userId={} quest={} periodKey={} 퀘스트 초기화",
                        userId, quest.getTitle(), periodKey);
            }
        }
    }

    private boolean userQuestExists(Long userId, Long questId, String periodKey) {
        if (periodKey == null) {
            return userQuestRepository.findByUserIdAndQuestIdNoPeriod(userId, questId).isPresent();
        }
        return userQuestRepository
                .findByUserIdAndQuestIdAndPeriodKey(userId, questId, periodKey).isPresent();
    }

    // ── 특정 행동 발생 시 진행도 갱신 (다른 서비스에서 호출) ──
    @Transactional
    public void progressQuest(Long userId, String actionType) {
        progressQuest(userId, actionType, 1);
    }

    @Transactional
    public void progressQuest(Long userId, String actionType, int amount) {
        // actionType을 가진 퀘스트가 daily/weekly일 수도 있으니
        // 오늘/이번주 periodKey 둘 다 체크해야 함 → null 포함 조회
        // (tutorial은 periodKey null, daily는 오늘, weekly는 이번주)

        // 1) tutorial (periodKey null)
        List<UserQuest> targets = userQuestRepository
                .findInProgressByUserIdAndActionType(userId, actionType, null);
        applyProgress(userId, targets, amount);

        // 2) daily (오늘 periodKey) / 3) weekly (이번주 periodKey)
        // 칸이 없으면 만들고 올림 — 별도 트랜잭션, 실패해도 바깥 작업(운동 저장 등)은 그대로 진행
        progressPeriodQuest(userId, "daily", todayPeriodKey(), actionType, amount);
        progressPeriodQuest(userId, "weekly", thisWeekPeriodKey(), actionType, amount);
    }

    // 기간 없는 퀘스트(튜토리얼 등)만 진행 — 일일·주간은 건드리지 않음 (앱 따라하기 저장용)
    @Transactional
    public void progressTutorialQuest(Long userId, String actionType) {
        List<UserQuest> targets = userQuestRepository
                .findInProgressByUserIdAndActionType(userId, actionType, null);
        applyProgress(userId, targets, 1);
    }

    private void progressPeriodQuest(Long userId, String type, String periodKey,
                                     String actionType, int amount) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                periodQuestService.progress(userId, type, periodKey, actionType, amount);
                return;
            } catch (Exception e) {
                // 동시에 같은 칸을 만들다 유니크 제약에 걸린 경우 등 → 한 번 더 (이제 칸이 있음)
                log.warn("userId={} {} 퀘스트 진행 실패 (시도 {}): {}",
                        userId, type, attempt, e.getMessage());
            }
        }
    }

    // ── 누적값 기준 진행도 "설정" (achievement 등, total_steps 같은 값) ──
    // increaseProgress와 달리 현재 값을 그대로 progress에 반영
    @Transactional
    public void setProgressValue(Long userId, String actionType, long currentValue) {
        // achievement는 periodKey가 null
        List<UserQuest> targets = userQuestRepository
                .findInProgressByUserIdAndActionType(userId, actionType, null);

        for (UserQuest uq : targets) {
            int target = uq.getQuest().getTargetCount();
            int newProgress = (int) Math.min(currentValue, target);
            if (newProgress > uq.getProgress()) {
                uq.setProgressValue(newProgress);
                if (uq.isCompleted()) {
                    log.info("userId={} 업적 달성: {}", userId, uq.getQuest().getTitle());
                }
            }
        }
    }

    private void applyProgress(Long userId, List<UserQuest> targets, int amount) {
        for (UserQuest uq : targets) {
            uq.increaseProgress(amount);
            if (uq.isCompleted()) {
                log.info("userId={} 퀘스트 완료: {}", userId, uq.getQuest().getTitle());
            }
        }
    }

    public record Claimed(int gold, int shoeCoin, String itemName, int itemCount) {}

    // ── 보상 수령 ──
    @Transactional
    public Claimed claimReward(Long userId, Long questId) {
        // 연달아 눌러도 한 번만 받게 유저 단위로 한 줄로 처리
        userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));
        UserQuest uq = userQuestRepository
                .findFirstByUserIdAndQuestIdOrderByIdDesc(userId, questId)
                .orElseThrow(() -> new RuntimeException("퀘스트를 찾을 수 없습니다."));

        if (!uq.isCompleted()) {
            throw new RuntimeException("아직 완료되지 않은 퀘스트입니다.");
        }
        if (uq.isClaimed()) {
            throw new RuntimeException("이미 보상을 받았습니다.");
        }

        int gold = uq.getQuest().getRewardGold();
        if (gold > 0) {
            currencyService.addGold(userId, gold, "QUEST", uq.getQuest().getId());
        }

        int shoeCoin = orZero(uq.getQuest().getRewardShoeCoin());
        if (shoeCoin > 0) currencyService.addQuestShoeCoin(userId, shoeCoin, questId);

        Item item = rewardItem(uq.getQuest());
        int itemCount = item == null ? 0
                : itemService.addMaterial(userId, item.getItemKey(), uq.getQuest().getRewardItemCount(), "QUEST");

        uq.claim();
        return new Claimed(gold, shoeCoin, item == null ? null : item.getName(), itemCount);
    }
}