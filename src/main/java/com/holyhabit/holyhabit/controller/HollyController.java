package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.HollyReply;
import com.holyhabit.holyhabit.controller.dto.UserSettingResponse;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.HollyChatService;
import com.holyhabit.holyhabit.service.UserSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

// 홀리 (대화 + 기억 탭)
@RestController
@RequestMapping("/holly")
@RequiredArgsConstructor
public class HollyController {

    private final HollyChatService hollyChatService;
    private final UserSettingService userSettingService;

    // 대화 — POST /holly/chat {message} → 답 + (있으면) 확인 카드·선택 버튼
    @PostMapping("/chat")
    public ResponseEntity<HollyReply> chat(
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(hollyChatService.chat(userDetails.getUserId(), body.get("message")));
    }

    // 기억 탭 설정 — GET /holly/settings
    @GetMapping("/settings")
    public ResponseEntity<UserSettingResponse> settings(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ResponseEntity.ok(userSettingService.get(userDetails.getUserId()));
    }

    // 보낸 칸만 바꿈 — PATCH /holly/settings {dropsetHidden?, allInOne?, weightBasis?, heightCm?, weightKg?, bodyConsent?}
    @PatchMapping("/settings")
    public ResponseEntity<UserSettingResponse> update(
            @RequestBody Map<String, Object> changes,
            @AuthenticationPrincipal CustomUserDetails userDetails
    ) {
        return ResponseEntity.ok(userSettingService.update(userDetails.getUserId(), changes));
    }
}
