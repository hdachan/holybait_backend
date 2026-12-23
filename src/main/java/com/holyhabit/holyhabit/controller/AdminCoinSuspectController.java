package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.service.AdminCoinSuspectService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// 관리자 경제: 신발코인 의심 유저 (2026-12-22). /admin/** 는 ADMIN 만
@RestController
@RequestMapping("/admin/insights")
@RequiredArgsConstructor
public class AdminCoinSuspectController {

    private final AdminCoinSuspectService service;

    // GET /admin/insights/coin-suspects?days=14
    @GetMapping("/coin-suspects")
    public ResponseEntity<AdminCoinSuspectService.Suspects> suspects(@RequestParam(defaultValue = "14") int days) {
        return ResponseEntity.ok(service.suspects(days));
    }
}
