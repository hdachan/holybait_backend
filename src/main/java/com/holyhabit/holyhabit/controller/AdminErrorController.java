package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.ErrorLogService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 관리자 '에러' (2026-12-29)
 * GET  /admin/errors            = 같은 에러끼리 묶은 목록 최근 200줄 + 새 에러 수
 * POST /admin/errors/{id}/check = 확인함 (admin_logs ERROR_CHECK)
 * POST /admin/errors/check-all  = 새 에러 모두 확인함
 */
@RestController
@RequestMapping("/admin/errors")
@RequiredArgsConstructor
public class AdminErrorController {

    private final ErrorLogService errorLogService;

    @GetMapping
    public ResponseEntity<ErrorLogService.View> view() {
        return ResponseEntity.ok(errorLogService.view());
    }

    @PostMapping("/{id}/check")
    public ResponseEntity<ErrorLogService.View> check(@AuthenticationPrincipal CustomUserDetails principal,
                                                      @PathVariable Long id, HttpServletRequest request) {
        return ResponseEntity.ok(errorLogService.check(principal.getUserId(), id, request.getRemoteAddr()));
    }

    @PostMapping("/check-all")
    public ResponseEntity<ErrorLogService.View> checkAll(@AuthenticationPrincipal CustomUserDetails principal,
                                                         HttpServletRequest request) {
        return ResponseEntity.ok(errorLogService.check(principal.getUserId(), null, request.getRemoteAddr()));
    }
}
