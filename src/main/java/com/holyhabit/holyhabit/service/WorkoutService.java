package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.WorkoutHistoryDetailResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutHistoryResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutSummaryResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutDayEntryResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class WorkoutService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final WorkoutLogRepository workoutLogRepository;
    private final WorkoutSetRepository workoutSetRepository;
    private final RoutineExerciseRepository routineExerciseRepository;
    private final UserRepository userRepository;
    private final CurrencyService currencyService;
    private final QuestService questService;

    @Transactional
    public SaveResult saveWorkoutLog(
            Long userId,
            Long routineExerciseId,
            List<SetRequest> sets,
            boolean grantCoin
    ) {
        // 동시에 여러 번 저장해도 하루 코인 한도를 넘지 않게 유저 행 잠금을 첫 조회로 (2026-12-24)
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new RuntimeException("유저를 찾을 수 없습니다."));

        RoutineExercise routineExercise = getOwnedRoutineExercise(userId, routineExerciseId);
        Exercise exercise = routineExercise.getExercise();

        LocalDate todayKst = LocalDate.now(KST);
        LocalDateTime from = todayKst.atStartOfDay();
        LocalDateTime to = todayKst.plusDays(1).atStartOfDay();

        // 운동 기준 — 같은 날 같은 운동은 어느 루틴에서 저장하든 기록 1개
        WorkoutLog log = workoutLogRepository
                .findTodayLog(userId, exercise.getId(), from, to)
                .orElse(null);

        if (log != null) {
            workoutSetRepository.deleteAllByWorkoutLogId(log.getId());
            log.updateRoutineExercise(routineExercise);
        } else {
            log = WorkoutLog.builder()
                    .user(user)
                    .exercise(exercise)
                    .routineExercise(routineExercise)
                    .loggedAt(LocalDateTime.now())
                    .build();
            workoutLogRepository.save(log);
        }

        for (int i = 0; i < sets.size(); i++) {
            SetRequest set = sets.get(i);
            workoutSetRepository.save(WorkoutSet.builder()
                    .workoutLog(log)
                    .setNumber(i + 1)
                    .weightKg(set.weightKg())
                    .reps(set.reps())
                    .isDropset(set.isDropset())
                    .build());
        }

        int grantedShoeCoin = 0;
        if (grantCoin) {
            int normalSetCount = (int) sets.stream()
                    .filter(s -> !s.isDropset()
                            && s.reps() != null
                            && s.reps() > 0)
                    .count();
            if (normalSetCount > 0) {
                grantedShoeCoin = currencyService.grantShoeCoin(
                        userId, normalSetCount, log.getId(), exercise.getId());
            }
        }

        // 퀘스트 진행도 갱신 (첫 운동 기록하기)
        questService.progressQuest(userId, "log_workout");

        return new SaveResult(log, grantedShoeCoin);
    }

    // 운동 입력 화면용 — 운동 기준 (루틴 A·B 어디서 했든)
    // latest: 가장 최근 기록 (오늘이면 입력칸에 채움) / previous: 오늘 이전의 가장 최근 기록
    @Transactional(readOnly = true)
    public RecentLogs getRecentLogs(Long userId, Long routineExerciseId) {
        Long exerciseId = getOwnedRoutineExercise(userId, routineExerciseId)
                .getExercise().getId();
        LocalDateTime todayStart = LocalDate.now(KST).atStartOfDay();
        return new RecentLogs(
                workoutLogRepository.findTopByUserIdAndExerciseIdOrderByLoggedAtDesc(
                        userId, exerciseId),
                workoutLogRepository.findTopByUserIdAndExerciseIdAndLoggedAtBeforeOrderByLoggedAtDesc(
                        userId, exerciseId, todayStart));
    }

    public record RecentLogs(Optional<WorkoutLog> latest, Optional<WorkoutLog> previous) {}

    // 본인 루틴의 운동인지 확인
    private RoutineExercise getOwnedRoutineExercise(Long userId, Long routineExerciseId) {
        RoutineExercise routineExercise = routineExerciseRepository
                .findById(routineExerciseId)
                .orElseThrow(() -> new RuntimeException("루틴 운동을 찾을 수 없습니다."));
        if (!routineExercise.getRoutine().getUser().getId().equals(userId)) {
            throw new RuntimeException("본인 루틴의 운동이 아닙니다.");
        }
        return routineExercise;
    }

    // 내가 운동한 종목 목록
    @Transactional(readOnly = true)
    public List<WorkoutHistoryResponse> getExerciseHistory(Long userId) {
        List<WorkoutLog> logs = workoutLogRepository
                .findAllByUserIdOrderByLoggedAtDesc(userId);

        // exerciseId 기준으로 그룹핑
        Map<Long, List<WorkoutLog>> grouped = logs.stream()
                .collect(Collectors.groupingBy(
                        log -> log.getExercise().getId()));

        List<WorkoutHistoryResponse> result = new ArrayList<>();
        for (Map.Entry<Long, List<WorkoutLog>> entry : grouped.entrySet()) {
            WorkoutLog latest = entry.getValue().get(0); // 최신 기록
            Exercise exercise = latest.getExercise();

            result.add(new WorkoutHistoryResponse(
                    exercise.getId(),
                    exercise.getName(),
                    exercise.getTarget(),
                    latest.getLoggedAt().toLocalDate().format(DATE_FMT),
                    entry.getValue().size()
            ));
        }

        // 최근 운동일 기준 정렬
        result.sort((a, b) -> b.getLastLoggedDate().compareTo(a.getLastLoggedDate()));
        return result;
    }

    // 특정 종목 날짜별 기록
    @Transactional(readOnly = true)
    public List<WorkoutHistoryDetailResponse> getExerciseDetail(
            Long userId, Long exerciseId) {

        List<WorkoutLog> logs = workoutLogRepository
                .findAllByUserIdAndExerciseIdOrderByLoggedAtDesc(userId, exerciseId);

        List<WorkoutHistoryDetailResponse> result = new ArrayList<>();
        for (WorkoutLog log : logs) {
            List<WorkoutSet> sets = workoutSetRepository
                    .findAllByWorkoutLogIdOrderBySetNumber(log.getId());

            int totalSets = (int) sets.stream()
                    .filter(s -> !s.isDropset()).count();

            List<WorkoutHistoryDetailResponse.SetDetail> setDetails = sets.stream()
                    .map(s -> new WorkoutHistoryDetailResponse.SetDetail(
                            s.getSetNumber(),
                            s.getWeightKg() != null ? s.getWeightKg().doubleValue() : null,
                            s.getReps(),
                            s.isDropset()
                    ))
                    .toList();

            result.add(new WorkoutHistoryDetailResponse(
                    log.getLoggedAt().toLocalDate().format(DATE_FMT),
                    totalSets,
                    setDetails
            ));
        }
        return result;
    }

    // 운동 결과 화면: from ~ to (둘 다 포함) 날짜의 운동 기록
    static final int MAX_RANGE_DAYS = 100;

    @Transactional(readOnly = true)
    public List<WorkoutDayEntryResponse> getDayEntries(Long userId, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) {
            throw new IllegalArgumentException("기간이 올바르지 않습니다.");
        }
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new IllegalArgumentException("한 번에 " + MAX_RANGE_DAYS + "일까지만 볼 수 있습니다.");
        }
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("HH:mm");
        return workoutLogRepository
                .findAllInRange(userId, from.atStartOfDay(), to.plusDays(1).atStartOfDay())
                .stream()
                .map(l -> new WorkoutDayEntryResponse(
                        l.getLoggedAt().toLocalDate().format(DATE_FMT),
                        l.getLoggedAt().format(timeFmt),
                        l.getExercise().getId(),
                        l.getExercise().getName(),
                        l.getExercise().getTarget(),
                        l.getRoutineExercise() != null
                                ? l.getRoutineExercise().getRoutine().getName()
                                : null))
                .toList();
    }

    public record SetRequest(BigDecimal weightKg, Integer reps, boolean isDropset) {}
    // 따라하기(튜토리얼) 저장: 기록·코인 없이 튜토리얼 퀘스트 '첫 운동 기록하기'만 진행
    // 일일·주간 '운동 1회' 퀘스트는 안 올림 (연습으로 보상 받기 방지)
    @Transactional
    public void saveTutorial(Long userId, Long routineExerciseId) {
        getOwnedRoutineExercise(userId, routineExerciseId); // 본인 루틴의 운동인지만 확인
        questService.progressTutorialQuest(userId, "log_workout");
    }

    public record SaveResult(WorkoutLog log, int grantedShoeCoin) {}

    // 운동 통계
    @Transactional(readOnly = true)
    public WorkoutSummaryResponse getSummary(Long userId) {
        List<WorkoutLog> allLogs = workoutLogRepository
                .findAllByUserIdOrderByLoggedAtDesc(userId);

        LocalDate todayKst = LocalDate.now(KST);

        // 이번 주 운동 횟수 (월요일 ~ 오늘)
        LocalDate monday = todayKst.with(DayOfWeek.MONDAY);
        Set<LocalDate> thisWeekDates = allLogs.stream()
                .map(l -> l.getLoggedAt().toLocalDate())
                .filter(d -> !d.isBefore(monday) && !d.isAfter(todayKst))
                .collect(Collectors.toSet());
        int thisWeekCount = thisWeekDates.size();

        // 연속 운동 — 운동한 날만 셈, 하루 쉬는 건 괜찮고 이틀 연속 쉬면 끊김 (날짜는 자정 기준)
        List<LocalDate> workoutDates = allLogs.stream()
                .map(l -> l.getLoggedAt().toLocalDate())
                .filter(d -> !d.isAfter(todayKst))
                .distinct()
                .sorted()
                .toList();
        Streak streak = calculateStreak(workoutDates, todayKst);
        String lastWorkoutDate = workoutDates.isEmpty()
                ? null
                : workoutDates.get(workoutDates.size() - 1).format(DATE_FMT);

        // 총 운동 종목 수 (중복 제거)
        long totalExercises = allLogs.stream()
                .map(l -> l.getExercise().getId())
                .distinct()
                .count();

        return new WorkoutSummaryResponse(
                thisWeekCount, streak.current(), (int) totalExercises,
                streak.best(), lastWorkoutDate);
    }

    // 다음 운동까지 날짜 차이가 이 값 이하면 이어짐 (2 = 사이에 하루 쉼까지 허용)
    static final int MAX_STREAK_GAP_DAYS = 2;

    public record Streak(int current, int best) {}

    // dates: 운동한 날짜 (중복 없음, 오래된 순, 오늘 이후 없음)
    // 오늘 아직 운동 안 했어도 어제·그제 운동했으면 이어지는 중 (오늘이 안 끝났으니까)
    static Streak calculateStreak(List<LocalDate> dates, LocalDate today) {
        if (dates.isEmpty()) return new Streak(0, 0);

        int best = 1;
        int run = 1;
        for (int i = 1; i < dates.size(); i++) {
            long gap = dates.get(i - 1).until(dates.get(i), java.time.temporal.ChronoUnit.DAYS);
            run = gap <= MAX_STREAK_GAP_DAYS ? run + 1 : 1;
            best = Math.max(best, run);
        }

        LocalDate last = dates.get(dates.size() - 1);
        long sinceLast = last.until(today, java.time.temporal.ChronoUnit.DAYS);
        int current = sinceLast <= MAX_STREAK_GAP_DAYS ? run : 0;
        return new Streak(current, best);
    }
}