package com.holyhabit.holyhabit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.service.TokenService;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserStatus;
import com.holyhabit.holyhabit.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Slf4j
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final AdminChecker adminChecker;

    // 토큰 검사를 하지 않는 공개 경로 (SecurityConfig permitAll 과 맞춤)
    private static final List<String> PUBLIC_PATHS = List.of(
            "/auth/login",
            "/auth/refresh",
            "/app/version",
            "/error"
    );

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return PUBLIC_PATHS.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String token = extractToken(request);

        if (token == null) {
            filterChain.doFilter(request, response);
            return;
        }

        JwtProvider.JwtValidationResult result = jwtProvider.validate(token);

        switch (result) {
            case EXPIRED -> {
                writeError(response, 401, "401_001", "Access token has expired");
                return;
            }
            case INVALID -> {
                writeError(response, 401, "401_002", "Access token is invalid");
                return;
            }
            case VALID -> {
                // refresh 토큰은 API 인증에 사용 불가 (로그아웃 후에도 14일간 쓰이는 것 방지)
                if (!jwtProvider.isAccessToken(token)) {
                    writeError(response, 401, "401_002", "Not an access token");
                    return;
                }

                Long userId = jwtProvider.getUserId(token);
                User user = userRepository.findById(userId).orElse(null);

                if (user == null) {
                    writeError(response, 401, "401_002", "User not found");
                    return;
                }

                // BANNED / DELETED 유저는 JWT 유효해도 차단
                if (user.getStatus() == UserStatus.BANNED) {
                    writeError(response, 403, "403_001", "User is banned");
                    return;
                }
                if (user.getStatus() == UserStatus.DELETED) {
                    writeError(response, 403, "403_002", "User is deleted");
                    return;
                }

                // 한 계정 한 기기: 이 토큰 뒤에 다른 기기에서 로그인함
                if (TokenService.isOtherLogin(jwtProvider.getSessionNo(token), user.getSessionNo())) {
                    writeError(response, 401, "401_005", "Logged in on another device");
                    return;
                }

                CustomUserDetails userDetails = new CustomUserDetails(user, adminChecker.isAdmin(user));
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(
                                userDetails, null, userDetails.getAuthorities());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }

        filterChain.doFilter(request, response);
    }

    private String extractToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    private void writeError(HttpServletResponse response, int status,
                            String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(
                objectMapper.writeValueAsString(Map.of("code", code, "message", message))
        );
    }
}