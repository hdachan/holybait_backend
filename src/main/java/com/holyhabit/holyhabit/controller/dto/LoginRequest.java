package com.holyhabit.holyhabit.controller.dto;

import lombok.Getter;

@Getter
public class LoginRequest {
    private String provider;    // GOOGLE
    private String idToken;
    private String deviceInfo;
    private Boolean restore;
    // 게스트 연결에서 그 구글이 이미 가입돼 있을 때 고른 것: EXISTING = 기존 계정으로 들어가기, GUEST = 게스트 기록으로 계속
    private String choice;    // true = 탈퇴 신청 30일 안인 계정을 복구하고 로그인
}
