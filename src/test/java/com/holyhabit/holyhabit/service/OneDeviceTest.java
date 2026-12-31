package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.User;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** 한 계정 = 한 기기 (2026-12-30): 로그인 번호 비교 */
class OneDeviceTest {

    @Test
    void 새로_로그인하면_예전_기기만_끝남() {
        User u = User.builder().id(1L).build();
        int phoneA = u.newSession();          // 폰 A 로그인 → 1
        assertFalse(TokenService.isOtherLogin(phoneA, u.getSessionNo()));
        int phoneB = u.newSession();          // 폰 B 로그인 → 2
        assertTrue(TokenService.isOtherLogin(phoneA, u.getSessionNo()));  // A는 끝남
        assertFalse(TokenService.isOtherLogin(phoneB, u.getSessionNo())); // B는 그대로
    }

    @Test
    void 예전_토큰과_관리자_사이트() {
        User u = User.builder().id(1L).build();
        // 이 기능 전부터 로그인한 채면 검사 안 함
        assertFalse(TokenService.isOtherLogin(null, u.getSessionNo()));
        u.newSession();
        // 새로 로그인한 뒤에는 번호 없는 예전 토큰도 끝남
        assertTrue(TokenService.isOtherLogin(null, u.getSessionNo()));
        // 관리자 사이트(0)는 폰 로그인과 상관없음
        assertFalse(TokenService.isOtherLogin(0, u.getSessionNo()));
    }
}
