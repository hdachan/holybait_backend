package com.holyhabit.holyhabit.controller.dto;

import lombok.Getter;

@Getter
public class LoginRequest {
    private String provider;    // GOOGLE
    private String idToken;
    private String deviceInfo;
    private Boolean restore;    // true = 탈퇴 신청 30일 안인 계정을 복구하고 로그인
}
