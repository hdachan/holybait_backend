package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 관리자 사이트: 유저 관리 (2026-12-05)
 * /admin/** 는 SecurityConfig 에서 ROLE_ADMIN 만 통과. 바꾸는 작업은 서비스에서 admin_logs 기록
 */
@RestController
@RequestMapping("/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;

    // GET /admin/users?q=닉네임·이메일·번호&page=0&size=50
    @GetMapping
    public ResponseEntity<UserPage> search(@RequestParam(defaultValue = "") String q,
                                           @RequestParam(defaultValue = "REAL") String kind,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return ResponseEntity.ok(adminUserService.search(q, kind, page, size));
    }

    // POST /admin/users/{id}/restore  {"reason":"..."}  탈퇴 30일 대기 계정 복구
    @PostMapping("/{id}/restore")
    public ResponseEntity<UserDetail> restore(@AuthenticationPrincipal CustomUserDetails admin,
                                              @PathVariable Long id, @RequestBody StatusRequest body,
                                              HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.restoreWithdrawal(admin.getUserId(), id, body.reason(), request.getRemoteAddr()));
    }

    // POST /admin/users/{id}/move-google {"reason"}  짝 계정이 가진 구글을 이 계정으로 옮김 (잘못 고른 유저 되돌리기)
    @PostMapping("/{id}/move-google")
    public ResponseEntity<UserDetail> moveGoogle(@AuthenticationPrincipal CustomUserDetails admin,
                                                 @PathVariable Long id, @RequestBody StatusRequest body,
                                                 HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.moveGoogle(admin.getUserId(), id, body.reason(), request.getRemoteAddr()));
    }

    // POST /admin/users/{id}/delete-guest {"reason"}  게스트·구글 떨어진 계정 데이터 삭제 (탈퇴 끝과 같음)
    @PostMapping("/{id}/delete-guest")
    public ResponseEntity<UserDetail> deleteGuest(@AuthenticationPrincipal CustomUserDetails admin,
                                                  @PathVariable Long id, @RequestBody StatusRequest body,
                                                  HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.deleteGuest(admin.getUserId(), id, body.reason(), request.getRemoteAddr()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserDetail> detail(@PathVariable Long id) {
        return ResponseEntity.ok(adminUserService.detail(id));
    }

    // PUT /admin/users/{id}/status  {"status":"BANNED","reason":"..."}
    @PutMapping("/{id}/status")
    public ResponseEntity<UserDetail> changeStatus(@AuthenticationPrincipal CustomUserDetails admin,
                                                   @PathVariable Long id, @RequestBody StatusRequest body,
                                                   HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.changeStatus(admin.getUserId(), id, body, request.getRemoteAddr()));
    }

    // POST /admin/users/{id}/currency  {"gold":100,"shoeCoin":-5,"reason":"..."}
    @PostMapping("/{id}/currency")
    public ResponseEntity<UserDetail> adjustCurrency(@AuthenticationPrincipal CustomUserDetails admin,
                                                     @PathVariable Long id, @RequestBody CurrencyRequest body,
                                                     HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.adjustCurrency(admin.getUserId(), id, body, request.getRemoteAddr()));
    }

    // POST /admin/users/{id}/items  {"itemId":3,"reason":"..."}
    @PostMapping("/{id}/items")
    public ResponseEntity<UserDetail> grantItem(@AuthenticationPrincipal CustomUserDetails admin,
                                                @PathVariable Long id, @RequestBody ItemGrantRequest body,
                                                HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.grantItem(admin.getUserId(), id, body, request.getRemoteAddr()));
    }

    // DELETE /admin/users/{id}/items/{itemId}?reason=...
    @DeleteMapping("/{id}/items/{itemId}")
    public ResponseEntity<UserDetail> revokeItem(@AuthenticationPrincipal CustomUserDetails admin,
                                                 @PathVariable Long id, @PathVariable Long itemId,
                                                 @RequestParam(defaultValue = "") String reason,
                                                 HttpServletRequest request) {
        return ResponseEntity.ok(adminUserService.revokeItem(admin.getUserId(), id, itemId, reason, request.getRemoteAddr()));
    }
}
