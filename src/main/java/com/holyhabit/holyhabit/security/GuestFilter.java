package com.holyhabit.holyhabit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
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
 * 게스트(로그인 없이 둘러보기)는 운동 기록만 (2026-12-28)
 * - 모험·상점·아이템·퀘스트에서 값을 바꾸는 요청(GET 말고)을 403 {code:"403_010"} 로 거절
 * - 보기(GET)는 그대로: 앱이 시작할 때 부르는 목록 조회가 오류 나지 않게
 * - 앱도 화면에서 막지만, 앱을 우회한 요청까지 막으려고 서버에서도 확인
 */
@RequiredArgsConstructor
public class GuestFilter extends OncePerRequestFilter {

    public static final String CODE = "403_010";
    private static final List<String> BLOCKED = List.of("/adventures", "/shop", "/items", "/quests");

    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String m = request.getMethod();
        if ("GET".equalsIgnoreCase(m) || "OPTIONS".equalsIgnoreCase(m) || "HEAD".equalsIgnoreCase(m)) return true;
        String path = request.getRequestURI();
        return BLOCKED.stream().noneMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails d && d.getUser().isGuest()) {
            response.setStatus(403);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getWriter(), Map.of(
                    "code", CODE,
                    "message", "구글 계정을 연결하면 할 수 있어요."));
            return;
        }
        chain.doFilter(request, response);
    }
}
