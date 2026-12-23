package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.service.AdminFunnelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// 관리자 현황: 단계별 남은 사람 (2026-12-22). /admin/** 는 SecurityConfig 에서 ADMIN 만
@RestController
@RequestMapping("/admin/stats")
@RequiredArgsConstructor
public class AdminFunnelController {

    private final AdminFunnelService adminFunnelService;

    // GET /admin/stats/funnel?days=30 (0 = 전체 기간)
    @GetMapping("/funnel")
    public ResponseEntity<AdminFunnelService.Funnel> funnel(@RequestParam(defaultValue = "30") int days) {
        return ResponseEntity.ok(adminFunnelService.funnel(Math.max(0, Math.min(days, 3650))));
    }
}
