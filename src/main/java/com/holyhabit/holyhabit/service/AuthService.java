package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.LoginResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.LoginHistoryRepository;
import com.holyhabit.holyhabit.repository.RefreshTokenRepository;
import com.holyhabit.holyhabit.repository.UserRepository;
import com.holyhabit.holyhabit.repository.WorkoutLogRepository;
import com.holyhabit.holyhabit.repository.UserCurrencyRepository;
import com.holyhabit.holyhabit.repository.CharacterStatRepository;
import com.holyhabit.holyhabit.security.AdminChecker;
import com.holyhabit.holyhabit.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final LoginHistoryRepository loginHistoryRepository;
    private final OAuthService oAuthService;
    private final TokenService tokenService;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;
    private final WorkoutLogRepository workoutLogRepository;
    private final UserCurrencyRepository userCurrencyRepository;
    private final CharacterStatRepository characterStatRepository;
    private final AdminChecker adminChecker;

    @Transactional
    public LoginResponse loginWithGoogle(String idToken, String deviceInfo, String ipAddress, boolean restore) {

        OAuthService.GoogleUserInfo googleUser = oAuthService.verifyGoogleToken(idToken);

        User user = userRepository
                .findByProviderAndProviderId(Provider.GOOGLE, googleUser.providerId())
                .orElseGet(() -> registerUser(googleUser));
        return issueLogin(user, deviceInfo, ipAddress, restore);
    }

    // 로그인 없이 둘러보기: 이메일 없는 게스트 계정 + 같은 토큰 (2026-12-28). 동의 화면부터
    @Transactional
    public LoginResponse loginAsGuest(String deviceInfo, String ipAddress) {
        String key = "guest-" + UUID.randomUUID();
        User user = userRepository.save(User.builder()
                .uuid(UUID.randomUUID().toString())
                .email(key)
                .nickname(User.GUEST_NICKNAME)
                .provider(Provider.GUEST)
                .providerId(key)
                .status(UserStatus.ACTIVE)
                .build());
        createWallet(user);
        log.info("[게스트 시작] userId={}", user.getId());
        return issueLogin(user, deviceInfo, ipAddress, false);
    }

    // 게스트 → 구글 연결 (2026-12-28)
    // - 처음 쓰는 구글: 게스트 계정에 구글을 붙임 (기록·코인 그대로)
    // - 이미 가입한 구글: 그 계정으로 로그인, 게스트 계정은 합치지 않고 그대로 남김 (관리자가 검토 후 삭제)
    @Transactional
    public LoginResponse linkGoogle(Long guestUserId, String idToken, String deviceInfo, String ipAddress,
                                    boolean restore, String choice) {
        User guest = userRepository.findByIdForUpdate(guestUserId)
                .orElseThrow(() -> new RuntimeException("유저 없음"));
        if (!guest.isGuest()) throw new IllegalArgumentException("이미 구글 계정이 연결되어 있어요.");

        OAuthService.GoogleUserInfo googleUser = oAuthService.verifyGoogleToken(idToken);
        var existing = userRepository.findByProviderAndProviderId(Provider.GOOGLE, googleUser.providerId());
        if (existing.isPresent()) {
            User old = existing.get();
            // 먼저 앱이 두 계정 숫자를 보여 주고 어느 쪽으로 쓸지 물어봄 (사용자 결정 2026-12-28)
            if (choice == null || choice.isBlank()) {
                return new LoginResponse(null, null, false, null,
                        new LoginResponse.LinkConflict(summary(guest), summary(old)));
            }
            if ("GUEST".equals(choice)) {
                // 게스트 기록으로 계속: 기존 계정은 구글만 떼어 내고 데이터는 남김. 정지·탈퇴 신청 계정은 안 됨 (정지 피하기 막기)
                if (old.getStatus() == UserStatus.BANNED) throw new RuntimeException("403_001");
                if (old.getStatus() != UserStatus.ACTIVE) throw new RuntimeException("403_003");
                old.detachGoogle(guest.getId());
                refreshTokenRepository.revokeAllByUserId(old.getId());
                userRepository.flush();
                guest.linkGoogle(googleUser.email(), googleUser.providerId(), googleUser.name());
                LoginResponse r = issueLogin(guest, deviceInfo, ipAddress, false);
                log.info("[게스트 연결] 게스트 userId={} 에 구글을 붙임, 기존 userId={} 는 구글만 떼어 냄",
                        guest.getId(), old.getId());
                return new LoginResponse(r.getAccessToken(), r.getRefreshToken(), r.isNeedsConsent(), false);
            }
            if (!"EXISTING".equals(choice)) throw new IllegalArgumentException("잘못된 선택이에요.");
            LoginResponse r = issueLogin(existing.get(), deviceInfo, ipAddress, restore);
            refreshTokenRepository.revokeAllByUserId(guest.getId());
            guest.markGuestLeft(existing.get().getId());
            log.info("[게스트 연결] 이미 가입한 구글 → userId={} 로 들어감, 게스트 userId={} 는 남김",
                    existing.get().getId(), guest.getId());
            return new LoginResponse(r.getAccessToken(), r.getRefreshToken(), r.isNeedsConsent(), true);
        }
        guest.linkGoogle(googleUser.email(), googleUser.providerId(), googleUser.name());
        LoginResponse r = issueLogin(guest, deviceInfo, ipAddress, false);
        log.info("[게스트 연결] userId={} 에 구글을 붙임", guest.getId());
        return new LoginResponse(r.getAccessToken(), r.getRefreshToken(), r.isNeedsConsent(), false);
    }

    // 연결 고르기 창에 보여 줄 숫자
    private LoginResponse.AccountSummary summary(User user) {
        int days = (int) workoutLogRepository.findAllByUserIdOrderByLoggedAtDesc(user.getId()).stream()
                .map(w -> w.getLoggedAt().toLocalDate()).distinct().count();
        var cur = userCurrencyRepository.findByUserId(user.getId());
        var stats = characterStatRepository.findAllByUserId(user.getId());
        int top = stats.stream().mapToInt(CharacterStat::getLevel).max().orElse(0);
        return new LoginResponse.AccountSummary(days,
                cur.map(UserCurrency::getShoeCoin).orElse(0), cur.map(UserCurrency::getGold).orElse(0),
                stats.size(), top);
    }

    private static final String ADMIN_WEB = "admin_web";

    private LoginResponse issueLogin(User user, String deviceInfo, String ipAddress, boolean restore) {

        if (user.getStatus() == UserStatus.BANNED)  throw new RuntimeException("403_001");
        if (user.isWithdrawPending()) {
            // 탈퇴 신청 30일 안: 앱이 "복구할까요?"를 물어본 뒤 restore=true 로 다시 보냄
            if (!restore) throw new RuntimeException("403_003");
            user.restoreWithdrawal();
            log.info("[탈퇴 복구] userId={}", user.getId());
        }
        if (user.getStatus() == UserStatus.DELETED) throw new RuntimeException("403_002");

        user.updateLastLogin();

        // 한 계정 한 기기 (2026-12-30): 새로 로그인하면 번호를 올려 다른 기기 로그인을 끝냄
        // 관리자 사이트(admin_web + 관리자 계정)는 0 = 폰 로그인을 끊지도, 끊기지도 않음
        int sessionNo = ADMIN_WEB.equals(deviceInfo) && adminChecker.isAdmin(user) ? 0 : user.newSession();

        String accessToken  = jwtProvider.generateAccessToken(user.getId(), "USER", sessionNo);
        String refreshToken = tokenService.newRefreshToken(user);

        tokenService.saveRefreshToken(user, refreshToken, deviceInfo, sessionNo);
        saveLoginHistory(user, ipAddress, deviceInfo, LoginHistory.LoginStatus.SUCCESS);

        // consentCompleted = false면 동의 화면 표시
        return new LoginResponse(
                accessToken, refreshToken, !user.isConsentCompleted());
    }

    // 지금 노션에 공개한 이용약관·개인정보 처리방침 버전
    // 노션 문서를 새 버전으로 바꾸면 여기도 같이 바꾸고 서버 배포
    static final String TERMS_VERSION = "v1.3";

    // 동의 완료 처리
    @Transactional
    public void completeConsent(Long userId, boolean marketingAgreed) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저 없음"));
        user.completeConsent(marketingAgreed, TERMS_VERSION);
        log.info("userId={} 동의 완료 version={} marketing={}", userId, TERMS_VERSION, marketingAgreed);
    }

    // 마케팅 동의 업데이트
    @Transactional
    public void updateMarketingConsent(Long userId, boolean marketingAgreed) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저 없음"));
        user.updateMarketingAgreed(marketingAgreed);
    }

    // 탈퇴 신청: 바로 지우지 않고 30일 대기 (그 안에 다시 로그인하면 복구)
    // 30일이 지나면 WithdrawalCleanupScheduler 가 데이터를 지우고 개인정보를 지움
    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저 없음"));
        user.softDelete();
        refreshTokenRepository.revokeAllByUserId(userId);
        log.info("[탈퇴 신청] userId={} — {}일 뒤 삭제", userId, User.WITHDRAW_KEEP_DAYS);
    }

    @Transactional
    public User updateNickname(Long userId, String nickname) {
        if (nickname == null || nickname.isBlank()) {
            throw new IllegalArgumentException("닉네임을 입력해주세요.");
        }
        String trimmed = nickname.trim();
        if (trimmed.length() < 2 || trimmed.length() > 12) {
            throw new IllegalArgumentException("닉네임은 2~12자로 입력해주세요.");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("유저 없음"));
        user.updateNickname(trimmed);
        return user;
    }

    private User registerUser(OAuthService.GoogleUserInfo googleUser) {
        User user = userRepository.save(User.builder()
                .uuid(UUID.randomUUID().toString())
                .email(googleUser.email())
                .nickname(googleUser.name() != null ? googleUser.name() : "모험가")
                .provider(Provider.GOOGLE)
                .providerId(googleUser.providerId())
                .status(UserStatus.ACTIVE)
                .build());
        createWallet(user);
        return user;
    }

    // 가입할 때 재화 칸(골드 0·신발코인 0)을 같이 만듦 (2026-12-29)
    // 전에는 첫 코인 조회 때 만들었는데, 앱이 동시에 여러 번 조회하면 서로 부딪혀 오류가 났음
    private void createWallet(User user) {
        userCurrencyRepository.save(UserCurrency.builder().user(user).gold(0).shoeCoin(0).build());
    }

    private void saveLoginHistory(User user, String ip, String deviceInfo,
                                  LoginHistory.LoginStatus status) {
        loginHistoryRepository.save(LoginHistory.builder()
                .user(user).ipAddress(ip).deviceInfo(deviceInfo).status(status)
                .build());
    }
}