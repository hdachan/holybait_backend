package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.RecentSetsResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutHistoryDetailResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutHistoryResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutSummaryResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutDayEntryResponse;
import com.holyhabit.holyhabit.controller.dto.WorkoutRequest;
import com.holyhabit.holyhabit.controller.dto.WorkoutResponse;
import com.holyhabit.holyhabit.entity.WorkoutLog;
import com.holyhabit.holyhabit.entity.WorkoutSet;
import com.holyhabit.holyhabit.repository.WorkoutSetRepository;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.WorkoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/workouts")
@RequiredArgsConstructor
public class WorkoutController {

    private final WorkoutService workoutService;
    private final WorkoutSetRepository workoutSetRepository;

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd");

    // 운동 기록 저장
    @PostMapping
    public ResponseEntity<?> saveWorkout(
            @RequestBody WorkoutRequest request,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        // 앱 따라하기(튜토리얼) 저장: 운동 기록은 안 건드림(연습 숫자가 남거나 오늘 진짜 기록을 덮어쓰지 않게),
        // 코인 없음, 튜토리얼 퀘스트 '첫 운동 기록하기'만 완료
        if (request.isTutorial()) {
            workoutService.saveTutorial(userDetails.getUserId(), request.getRoutineExerciseId());
            return ResponseEntity.ok(java.util.Map.of("grantedShoeCoin", 0, "tutorial", true));
        }

        List<WorkoutService.SetRequest> sets = request.getSets().stream()
                .map(s -> new WorkoutService.SetRequest(
                        s.getWeightKg(), s.getReps(), s.isDropset()))
                .toList();

        WorkoutService.SaveResult result = workoutService.saveWorkoutLog(
                userDetails.getUserId(),
                request.getRoutineExerciseId(),
                sets,
                true
        );

        List<WorkoutSet> savedSets = workoutSetRepository
                .findAllByWorkoutLogIdOrderBySetNumber(result.log().getId());

        return ResponseEntity.ok(
                new WorkoutResponse(result.log(), savedSets, result.grantedShoeCoin()));
    }

    // 최근 운동 기록 조회 — 운동 기준 (어느 루틴에서 했든 마지막 기록)
    @GetMapping("/recent/{routineExerciseId}")
    public ResponseEntity<RecentSetsResponse> getRecentSets(
            @PathVariable Long routineExerciseId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        WorkoutService.RecentLogs recent =
                workoutService.getRecentLogs(userDetails.getUserId(), routineExerciseId);

        if (recent.latest().isEmpty()) return ResponseEntity.ok(null);

        WorkoutLog log = recent.latest().get();
        List<WorkoutSet> sets = workoutSetRepository
                .findAllByWorkoutLogIdOrderBySetNumber(log.getId());

        WorkoutLog previous = recent.previous().orElse(null);
        List<WorkoutSet> previousSets = previous != null
                ? workoutSetRepository.findAllByWorkoutLogIdOrderBySetNumber(previous.getId())
                : List.of();

        return ResponseEntity.ok(new RecentSetsResponse(log, sets, previous, previousSets));
    }

    // 운동 통계
    // GET /workouts/summary
    @GetMapping("/summary")
    public ResponseEntity<WorkoutSummaryResponse> getSummary(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(
                workoutService.getSummary(userDetails.getUserId()));
    }

    // 운동 결과(통계·리포트) 화면: 기간 안의 운동 기록
    // GET /workouts/days?from=2026-11-01&to=2026-12-31 (둘 다 포함, 최대 100일)
    @GetMapping("/days")
    public ResponseEntity<List<WorkoutDayEntryResponse>> getDayEntries(
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate from,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate to,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(
                workoutService.getDayEntries(userDetails.getUserId(), from, to));
    }

    // 내가 운동한 종목 목록 (전체 기록용)
    // GET /workouts/exercises
    @GetMapping("/exercises")
    public ResponseEntity<List<WorkoutHistoryResponse>> getExerciseHistory(
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        List<WorkoutHistoryResponse> result =
                workoutService.getExerciseHistory(userDetails.getUserId());
        return ResponseEntity.ok(result);
    }

    // 특정 종목 날짜별 기록
    // GET /workouts/exercises/{exerciseId}/history
    @GetMapping("/exercises/{exerciseId}/history")
    public ResponseEntity<List<WorkoutHistoryDetailResponse>> getExerciseDetail(
            @PathVariable Long exerciseId,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        List<WorkoutHistoryDetailResponse> result =
                workoutService.getExerciseDetail(
                        userDetails.getUserId(), exerciseId);
        return ResponseEntity.ok(result);
    }
}