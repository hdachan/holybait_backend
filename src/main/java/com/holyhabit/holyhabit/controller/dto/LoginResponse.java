package com.holyhabit.holyhabit.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LoginResponse {
    private final String accessToken;
    private final String refreshToken;
    private final boolean needsConsent; // true면 동의 화면 표시
    // 게스트 → 구글 연결 때만: true = 이미 가입한 구글 계정으로 들어감(게스트 계정은 따로 남음), false = 게스트 계정에 구글을 붙임
    private final Boolean switchedAccount;
    // 게스트 연결에서 그 구글이 이미 가입돼 있을 때만: 두 계정의 숫자 (토큰은 비어 있음, 앱이 고르게 한 뒤 choice 로 다시 보냄)
    private final LinkConflict conflict;

    public LoginResponse(String accessToken, String refreshToken, boolean needsConsent) {
        this(accessToken, refreshToken, needsConsent, null, null);
    }

    public LoginResponse(String accessToken, String refreshToken, boolean needsConsent, Boolean switchedAccount) {
        this(accessToken, refreshToken, needsConsent, switchedAccount, null);
    }

    public record AccountSummary(int workoutDays, int shoeCoin, int gold, int characterCount, int topLevel) {}

    public record LinkConflict(AccountSummary guest, AccountSummary existing) {}
}