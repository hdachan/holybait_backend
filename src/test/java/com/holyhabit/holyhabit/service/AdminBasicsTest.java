package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.security.AdminChecker;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// 관리자 판단·버전 비교 (2026-12-04, 스프링 없이 실행)
class AdminBasicsTest {

    private User user(String email) {
        return User.builder().email(email).build();
    }

    @Test
    void 설정에_적힌_이메일만_관리자() {
        AdminChecker checker = new AdminChecker(" Admin@Example.com , second@example.com ");
        assertTrue(checker.isAdmin(user("admin@example.com")));   // 대소문자 무시
        assertTrue(checker.isAdmin(user("second@example.com")));
        assertFalse(checker.isAdmin(user("other@example.com")));
        assertFalse(checker.isAdmin(user("deleted-3")));
        assertFalse(checker.isAdmin(null));
    }

    @Test
    void 설정이_비면_아무도_관리자가_아님() {
        AdminChecker checker = new AdminChecker("");
        assertFalse(checker.isAdmin(user("admin@example.com")));
        assertFalse(checker.isAdmin(user("")));
    }

    @Test
    void 버전_비교는_숫자로() {
        assertTrue(AppSettingService.compare("1.0.10", "1.0.9") > 0);
        assertTrue(AppSettingService.compare("1.0.0", "1.1.0") < 0);
        assertEquals(0, AppSettingService.compare("2.3.4", "2.3.4"));
    }
}
