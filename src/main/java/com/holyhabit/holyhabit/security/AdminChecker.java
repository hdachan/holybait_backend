package com.holyhabit.holyhabit.security;

import com.holyhabit.holyhabit.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 관리자 판단 (2026-12-04, 사용자 결정 A: 설정 파일에 이메일)
 * - 설정 `admin.emails` (쉼표로 여러 개) 에 적힌 이메일로 로그인한 사람만 관리자
 * - 값이 없으면 아무도 관리자가 아님 (안전한 기본값)
 * - 요청마다 JwtFilter 가 DB에서 읽은 유저로 판단 → 토큰의 role 은 믿지 않음
 *   (설정에서 빼고 서버를 재시작하면 바로 관리자 권한이 사라짐)
 */
@Slf4j
@Component
public class AdminChecker {

    private final Set<String> adminEmails;

    public AdminChecker(@Value("${admin.emails:}") String emails) {
        this.adminEmails = Arrays.stream(emails.split(","))
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        // 이메일은 로그에 남기지 않음 (개수만)
        log.info("관리자 이메일 {}개 설정됨", adminEmails.size());
    }

    public boolean isAdmin(User user) {
        if (user == null || user.getEmail() == null) return false;
        return adminEmails.contains(user.getEmail().trim().toLowerCase(Locale.ROOT));
    }
}
