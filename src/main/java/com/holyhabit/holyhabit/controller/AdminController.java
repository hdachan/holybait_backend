package com.holyhabit.holyhabit.controller;

import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;

import com.holyhabit.holyhabit.controller.dto.AppVersionResponse;
import com.holyhabit.holyhabit.entity.AdminLog;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.controller.dto.AdminDtos;
import com.holyhabit.holyhabit.service.AdminLogService;
import com.holyhabit.holyhabit.service.AdminStatsService;
import com.holyhabit.holyhabit.service.AppSettingService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 관리자 사이트용 API (2026-12-04)
 * - /admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과 (AdminChecker)
 * - 값을 바꾸는 API를 만들면 반드시 AdminLogService.record 로 기록
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminLogService adminLogService;
    private final AppSettingService appSettingService;
    private final AdminStatsService adminStatsService;

    // 관리자 확인용: 관리자 사이트가 로그인 직후 호출 (관리자가 아니면 403)
    // GET /admin/me
    @GetMapping("/me")
    public ResponseEntity<Map<String, Object>> me(@AuthenticationPrincipal CustomUserDetails principal) {
        User user = principal.getUser();
        return ResponseEntity.ok(Map.of(
                "userId", user.getId(),
                "email", user.getEmail(),
                "nickname", user.getNickname()
        ));
    }

    // 현황 숫자 (가입·운동·배틀 등)
    // GET /admin/stats
    @GetMapping("/stats")
    public ResponseEntity<AdminDtos.Stats> stats() {
        return ResponseEntity.ok(adminStatsService.stats());
    }

    // 관리자 작업 기록 (검색 2026-12-05)
    // GET /admin/logs?limit=100&action=USER_BAN&q=몬스터&from=2026-12-01&to=2026-12-05
    @GetMapping("/logs")
    public ResponseEntity<List<AdminLog>> logs(
            @RequestParam(defaultValue = "100") int limit,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(adminLogService.search(action, q, from, to, limit));
    }

    // GET /admin/logs/actions  (작업 종류 목록)
    @GetMapping("/logs/actions")
    public ResponseEntity<List<String>> logActions() {
        return ResponseEntity.ok(adminLogService.actions());
    }

    // 점검 모드 (2026-12-05)
    // GET /admin/maintenance , PUT {"on":true,"message":"..."}
    @GetMapping("/maintenance")
    public ResponseEntity<AppSettingService.Maintenance> getMaintenance() {
        return ResponseEntity.ok(appSettingService.getMaintenance());
    }

    @PutMapping("/maintenance")
    public ResponseEntity<AppSettingService.Maintenance> updateMaintenance(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestBody MaintenanceRequest body, HttpServletRequest request) {
        return ResponseEntity.ok(appSettingService.updateMaintenance(
                principal.getUserId(), body.on(), body.message(), request.getRemoteAddr()));
    }

    // 앱 안 공지 (2026-12-05)
    // GET /admin/notice , PUT {"on":true,"title":"...","message":"..."}
    @GetMapping("/notice")
    public ResponseEntity<AppSettingService.NoticeSetting> getNotice() {
        return ResponseEntity.ok(appSettingService.getNotice());
    }

    @PutMapping("/notice")
    public ResponseEntity<AppSettingService.NoticeSetting> updateNotice(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestBody NoticeRequest body, HttpServletRequest request) {
        return ResponseEntity.ok(appSettingService.updateNotice(
                principal.getUserId(), body.on(), body.title(), body.message(), request.getRemoteAddr()));
    }

    public record MaintenanceRequest(Boolean on, String message) {}

    public record NoticeRequest(Boolean on, String title, String message) {}

    // 앱 버전 (업데이트 팝업 기준)
    // GET /admin/app-version
    @GetMapping("/app-version")
    public ResponseEntity<AppVersionResponse> getAppVersion() {
        return ResponseEntity.ok(appSettingService.getVersion());
    }

    // PUT /admin/app-version  {"minVersion":"1.0.0","latestVersion":"1.1.0"}
    @PutMapping("/app-version")
    public ResponseEntity<AppVersionResponse> updateAppVersion(
            @AuthenticationPrincipal CustomUserDetails principal,
            @RequestBody AppVersionUpdateRequest body,
            HttpServletRequest request) {
        return ResponseEntity.ok(appSettingService.updateVersion(
                principal.getUserId(), body.minVersion(), body.latestVersion(), request.getRemoteAddr()));
    }

    public record AppVersionUpdateRequest(String minVersion, String latestVersion) {}
}
