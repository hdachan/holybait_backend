package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.RefreshToken;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.repository.RefreshTokenRepository;
import com.holyhabit.holyhabit.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    // 게스트는 다시 로그인할 방법이 없어서 자동 로그인 기간을 길게 (사용자 결정 2026-12-28)
    // 앱을 켤 때마다 새로 바뀌므로 "이 기간 동안 한 번도 안 켜면" 끊김
    public static final long GUEST_REFRESH_DAYS = 90;

    public long refreshMillis(User user) {
        return user.isGuest() ? GUEST_REFRESH_DAYS * 24 * 60 * 60 * 1000L
                : jwtProvider.getRefreshTokenExpiration();
    }

    public String newRefreshToken(User user) {
        return jwtProvider.generateRefreshToken(user.getId(), refreshMillis(user));
    }

    // Refresh Token 저장 (SHA-256 해시)
    @Transactional
    public void saveRefreshToken(User user, String rawToken, String deviceInfo) {
        saveRefreshToken(user, rawToken, deviceInfo, null);
    }

    @Transactional
    public void saveRefreshToken(User user, String rawToken, String deviceInfo, Integer sessionNo) {
        RefreshToken refreshToken = RefreshToken.builder()
                .sessionNo(sessionNo)
                .user(user)
                .tokenHash(hash(rawToken))
                .deviceInfo(deviceInfo)
                .expiresAt(LocalDateTime.now().plusSeconds(refreshMillis(user) / 1000))
                .build();
        refreshTokenRepository.save(refreshToken);
    }

    // Access Token 재발급 + Rotation
    // 재사용 감지 시 전체 세션 폐기가 예외와 함께 롤백되지 않도록 noRollbackFor 지정
    @Transactional(noRollbackFor = TokenReuseException.class)
    public TokenPair refresh(String rawRefreshToken, String deviceInfo) {
        String tokenHash = hash(rawRefreshToken);
        RefreshToken stored = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new RuntimeException("401_003"));

        // 한 계정 한 기기: 이 토큰을 받은 뒤 다른 기기에서 로그인했으면 이 기기만 끝냄
        // (재사용 검사보다 먼저 — 아니면 새 기기 토큰까지 폐기됨)
        if (isOtherLogin(stored)) {
            throw new RuntimeException("401_005");
        }

        // Reuse Detection — 이미 폐기된 토큰이 들어오면 전체 세션 폐기
        if (stored.isRevoked()) {
            refreshTokenRepository.revokeAllByUserId(stored.getUser().getId());
            log.warn("Reuse detected. All tokens revoked. userId={}", stored.getUser().getId());
            throw new TokenReuseException("401_004");
        }

        // 만료 확인
        if (stored.isExpired()) {
            throw new RuntimeException("401_003");
        }

        // 기존 토큰 폐기 (Rotation)
        stored.revoke();

        User user = stored.getUser();
        String newAccessToken = jwtProvider.generateAccessToken(user.getId(), "USER", stored.getSessionNo());
        String newRefreshToken = newRefreshToken(user);

        saveRefreshToken(user, newRefreshToken, deviceInfo, stored.getSessionNo());

        return new TokenPair(newAccessToken, newRefreshToken);
    }

    /** 토큰의 로그인 번호가 계정의 지금 번호와 다름 = 다른 기기에서 새로 로그인함 */
    public static boolean isOtherLogin(Integer tokenSession, Integer userSession) {
        if (userSession == null) return false; // 이 기능 전부터 로그인한 채 (아직 검사 안 함)
        if (tokenSession != null && tokenSession == 0) return false; // 관리자 사이트
        return !userSession.equals(tokenSession);
    }

    private boolean isOtherLogin(RefreshToken stored) {
        return isOtherLogin(stored.getSessionNo(), stored.getUser().getSessionNo());
    }

    // 단일 기기 로그아웃
    @Transactional
    public void revokeToken(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHash(hash(rawRefreshToken))
                .ifPresent(RefreshToken::revoke);
    }

    // 전체 기기 로그아웃
    @Transactional
    public void revokeAllTokens(Long userId) {
        refreshTokenRepository.revokeAllByUserId(userId);
    }

    // 만료 토큰 정리 (매일 새벽 3시)
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanExpiredTokens() {
        refreshTokenRepository.deleteExpiredTokens();
        log.info("Expired refresh tokens cleaned");
    }

    private String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            throw new RuntimeException("Hash failed", e);
        }
    }

    public record TokenPair(String accessToken, String refreshToken) {}
}
