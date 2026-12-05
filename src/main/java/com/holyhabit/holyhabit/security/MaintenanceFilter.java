package com.holyhabit.holyhabit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.service.AppSettingService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 점검 모드 (2026-12-05, 관리자 사이트)
 * - 점검이 켜져 있으면 일반 유저 요청을 503 {code:"503_001", message} 로 거절 → 앱이 "점검 중" 화면을 띄움
 * - 통과: 관리자 계정(JwtFilter 가 넣은 ROLE_ADMIN), /admin·/app(버전 확인)·로그인·재발급·로그아웃, CORS 사전 요청
 * - JwtFilter 다음에 실행 (SecurityConfig)
 */
@RequiredArgsConstructor
public class MaintenanceFilter extends OncePerRequestFilter {

    private static final List<String> OPEN_PATHS = List.of(
            "/admin", "/app/", "/auth/login", "/auth/refresh", "/auth/logout", "/error");

    private final AppSettingService appSettingService;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        String path = request.getRequestURI();
        return OPEN_PATHS.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        AppSettingService.Maintenance m = appSettingService.cachedMaintenance();
        if (!m.on() || isAdmin()) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(503);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(
                Map.of("code", "503_001", "message", m.message())));
    }

    private boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CustomUserDetails d && d.isAdmin();
    }
}
