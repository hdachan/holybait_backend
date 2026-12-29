package com.holyhabit.holyhabit.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.repository.UserRepository;
import com.holyhabit.holyhabit.security.AdminChecker;
import com.holyhabit.holyhabit.security.JwtFilter;
import com.holyhabit.holyhabit.security.MaintenanceFilter;
import com.holyhabit.holyhabit.security.GuestFilter;
import com.holyhabit.holyhabit.security.RateLimitFilter;
import com.holyhabit.holyhabit.service.AppSettingService;
import com.holyhabit.holyhabit.service.RateLimitService;
import com.holyhabit.holyhabit.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtProvider jwtProvider;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final AdminChecker adminChecker;
    private final AppSettingService appSettingService;
    private final RateLimitService rateLimitService;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(cors -> cors.configure(http))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/auth/login",
                                "/auth/guest",    // 로그인 없이 둘러보기 (2026-12-28)
                                "/auth/refresh",
                                "/app/version",   // 로그인 전 스플래시에서 호출
                                "/error"          // 예외 발생 시 실제 에러가 403으로 가려지지 않도록
                        ).permitAll()
                        // 관리자 사이트 API: 설정 admin.emails 의 계정만 (AdminChecker, 2026-12-04)
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(
                        new JwtFilter(jwtProvider, userRepository, objectMapper, adminChecker),
                        UsernamePasswordAuthenticationFilter.class
                )
                // 점검 모드: 토큰 확인(관리자 여부) 다음에 (2026-12-05)
                .addFilterAfter(
                        new MaintenanceFilter(appSettingService, objectMapper),
                        JwtFilter.class
                )
                // 요청 횟수 제한: 누가 보냈는지(토큰) 안 다음에 (2026-12-24)
                .addFilterAfter(
                        new RateLimitFilter(rateLimitService, objectMapper),
                        MaintenanceFilter.class
                )
                // 게스트는 운동 기록만: 모험·상점·아이템·퀘스트 보상 같은 값 바꾸기를 막음 (2026-12-28)
                .addFilterAfter(
                        new GuestFilter(objectMapper),
                        RateLimitFilter.class
                );

        return http.build();
    }
}