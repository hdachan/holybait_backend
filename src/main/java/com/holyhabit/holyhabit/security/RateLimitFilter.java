package com.holyhabit.holyhabit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.service.RateLimitService;
import com.holyhabit.holyhabit.service.RateLimitService.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Map;

/**
 * 요청 횟수 제한 (2026-12-24 보안 점검). 세는 방법·기록은 RateLimitService
 * - 로그인·토큰 재발급: IP마다 / 홀리 채팅: 계정마다 / 나머지: 계정마다(로그인 전이면 IP마다)
 * - 기준 숫자는 관리자 사이트 '접속 제한'에서 바꿈 (기본 20 / 30 / 300, 1분에)
 * - /admin 과 OPTIONS 는 제외
 * - 넘으면 429 {code:"429_001"}
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final ObjectMapper objectMapper;

    public RateLimitFilter(RateLimitService rateLimitService, ObjectMapper objectMapper) {
        this.rateLimitService = rateLimitService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || path.startsWith("/admin")) {
            chain.doFilter(request, response);
            return;
        }
        Bucket bucket;
        Long userId = null;
        if (path.startsWith("/auth/login") || path.startsWith("/auth/refresh") || path.startsWith("/auth/guest")) {
            bucket = Bucket.LOGIN;
        } else {
            userId = currentUserId();
            bucket = path.startsWith("/holly/chat") ? Bucket.HOLLY : Bucket.ALL;
        }
        if (!rateLimitService.hit(bucket, userId, request.getRemoteAddr(), path, System.currentTimeMillis())) {
            response.setStatus(429);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getWriter(), Map.of(
                    "code", "429_001",
                    "message", "요청이 너무 많아요. 잠시 후 다시 해 주세요."));
            return;
        }
        chain.doFilter(request, response);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails u) {
            return u.getUserId();
        }
        return null;
    }
}
