package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.RateLimitService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 관리자 '접속 제한' (2026-12-26)
 * GET /admin/rate-limit = 기준 3개 + 막힌 기록 최근 200줄
 * PUT /admin/rate-limit {login, holly, all, reason} = 기준 바꾸기 (바로 적용, admin_logs RATE_LIMIT_UPDATE)
 */
@RestController
@RequestMapping("/admin/rate-limit")
@RequiredArgsConstructor
public class AdminRateLimitController {

    private final RateLimitService rateLimitService;

    @GetMapping
    public ResponseEntity<RateLimitService.View> view() {
        return ResponseEntity.ok(rateLimitService.view());
    }

    @PutMapping
    public ResponseEntity<RateLimitService.View> update(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestBody RateLimitService.Update body, HttpServletRequest request) {
        return ResponseEntity.ok(rateLimitService.update(principal.getUserId(), body, request.getRemoteAddr()));
    }
}
