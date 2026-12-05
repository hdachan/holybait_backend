package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.AdminExerciseService;
import com.holyhabit.holyhabit.service.AdminInsightService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 관리자 사이트: 통계 + 기본 운동 종목 (2026-12-05)
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminInsightController {

    private final AdminInsightService insight;
    private final AdminExerciseService exercises;

    // GET /admin/insights/balance?days=30
    @GetMapping("/insights/balance")
    public ResponseEntity<Balance> balance(@RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(insight.balance(days));
    }

    // GET /admin/insights/economy
    @GetMapping("/insights/economy")
    public ResponseEntity<Economy> economy() {
        return ResponseEntity.ok(insight.economy());
    }

    // GET /admin/insights/steps?days=30&min=50000
    @GetMapping("/insights/steps")
    public ResponseEntity<StepSuspects> steps(@RequestParam(defaultValue = "30") int days,
                                              @RequestParam(defaultValue = "50000") int min) {
        return ResponseEntity.ok(insight.stepSuspects(days, min));
    }

    // GET /admin/insights/quests
    @GetMapping("/insights/quests")
    public ResponseEntity<List<QuestRate>> quests() {
        return ResponseEntity.ok(insight.questRates());
    }

    // ── 기본 운동 종목 ──
    @GetMapping("/exercises")
    public ResponseEntity<ExerciseOverview> exercises() {
        return ResponseEntity.ok(exercises.overview());
    }

    @PostMapping("/exercises")
    public ResponseEntity<ExerciseOverview> createExercise(@AuthenticationPrincipal CustomUserDetails a,
                                                           @RequestBody ExerciseRequest body, HttpServletRequest req) {
        return ResponseEntity.ok(exercises.create(a.getUserId(), body, req.getRemoteAddr()));
    }

    @PutMapping("/exercises/{id}")
    public ResponseEntity<ExerciseOverview> updateExercise(@AuthenticationPrincipal CustomUserDetails a,
                                                           @PathVariable Long id, @RequestBody ExerciseRequest body,
                                                           HttpServletRequest req) {
        return ResponseEntity.ok(exercises.update(a.getUserId(), id, body, req.getRemoteAddr()));
    }
}
