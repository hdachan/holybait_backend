package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.LoginResponse;
import com.holyhabit.holyhabit.entity.*;
import com.holyhabit.holyhabit.repository.*;
import com.holyhabit.holyhabit.security.JwtProvider;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 게스트 → 구글 연결 (새 구글 / 기존 계정 고르기 / 게스트 고르기) + 관리자 구글 옮기기 (DB 없이 가짜 저장소로)
class GuestLinkTest {

    private final UserRepository users = mock(UserRepository.class);
    private final OAuthService oauth = mock(OAuthService.class);
    private final TokenService tokens = mock(TokenService.class);
    private final RefreshTokenRepository refresh = mock(RefreshTokenRepository.class);
    private final JwtProvider jwt = mock(JwtProvider.class);
    private final WorkoutLogRepository workouts = mock(WorkoutLogRepository.class);
    private final UserCurrencyRepository currencies = mock(UserCurrencyRepository.class);
    private final CharacterStatRepository stats = mock(CharacterStatRepository.class);
    private final AuthService auth = new AuthService(users, mock(LoginHistoryRepository.class), oauth, tokens,
            refresh, jwt, workouts, currencies, stats, new com.holyhabit.holyhabit.security.AdminChecker(""));

    private User guest;
    private User old;

    @BeforeEach
    void setUp() {
        guest = User.builder().id(10L).provider(Provider.GUEST).providerId("guest-abc").email("guest-abc")
                .nickname(User.GUEST_NICKNAME).status(UserStatus.ACTIVE).consentCompleted(true).build();
        old = User.builder().id(3L).provider(Provider.GOOGLE).providerId("g-123").email("a@b.c")
                .nickname("기존").status(UserStatus.ACTIVE).consentCompleted(true).build();
        when(users.findByIdForUpdate(10L)).thenReturn(Optional.of(guest));
        when(users.findByIdForUpdate(3L)).thenReturn(Optional.of(old));
        when(users.findById(10L)).thenReturn(Optional.of(guest));
        when(users.findById(3L)).thenReturn(Optional.of(old));
        when(oauth.verifyGoogleToken(any())).thenReturn(new OAuthService.GoogleUserInfo("g-123", "a@b.c", "구글이름"));
        when(jwt.generateAccessToken(anyLong(), any(), any())).thenReturn("access");
        when(tokens.newRefreshToken(any())).thenReturn("refresh");
        when(currencies.findByUserId(anyLong())).thenReturn(Optional.empty());
    }

    @Test
    void 새_구글이면_게스트_계정에_그대로_붙음() {
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.empty());
        LoginResponse r = auth.linkGoogle(10L, "t", "d", "ip", false, null);
        assertEquals("access", r.getAccessToken());
        assertFalse(r.getSwitchedAccount());
        assertEquals(Provider.GOOGLE, guest.getProvider());
        assertEquals("g-123", guest.getProviderId());
        assertEquals("구글이름", guest.getNickname());
    }

    @Test
    void 기존_구글이면_먼저_두_계정_숫자만_주고_아무것도_안_바꿈() {
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.of(old));
        LoginResponse r = auth.linkGoogle(10L, "t", "d", "ip", false, null);
        assertNotNull(r.getConflict());
        assertNull(r.getAccessToken());
        assertTrue(guest.isGuest());
        assertEquals("g-123", old.getProviderId());
        verify(refresh, never()).revokeAllByUserId(anyLong());
    }

    @Test
    void 기존_계정으로_들어가기_게스트는_짝_기록이_남음() {
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.of(old));
        LoginResponse r = auth.linkGoogle(10L, "t", "d", "ip", false, "EXISTING");
        assertTrue(r.getSwitchedAccount());
        assertTrue(guest.isGuest());
        assertTrue(guest.isLeftGuest());
        assertEquals(3L, guest.pairUserId());
        verify(refresh).revokeAllByUserId(10L);
    }

    @Test
    void 게스트_기록으로_계속_기존_계정은_구글_떨어짐() {
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.of(old));
        LoginResponse r = auth.linkGoogle(10L, "t", "d", "ip", false, "GUEST");
        assertFalse(r.getSwitchedAccount());
        assertEquals("g-123", guest.getProviderId());
        assertEquals("a@b.c", guest.getEmail());
        assertTrue(old.isUnlinked());
        assertEquals(10L, old.pairUserId());
        assertEquals("unlinked-3", old.getEmail());
        verify(refresh).revokeAllByUserId(3L);
    }

    @Test
    void 기존_계정이_정지면_게스트_고르기_거절() {
        old.changeStatusByAdmin(UserStatus.BANNED);
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.of(old));
        assertThrows(RuntimeException.class, () -> auth.linkGoogle(10L, "t", "d", "ip", false, "GUEST"));
        assertTrue(guest.isGuest());
    }

    @Test
    void 관리자_구글_옮기기로_되돌림() {
        // 잘못 고름: 게스트 기록으로 계속 → old 가 구글 떨어짐
        when(users.findByProviderAndProviderId(Provider.GOOGLE, "g-123")).thenReturn(Optional.of(old));
        auth.linkGoogle(10L, "t", "d", "ip", false, "GUEST");

        AdminUserService admin = spy(new AdminUserService(mock(EntityManager.class), users, currencies, stats,
                mock(ItemRepository.class), mock(UserItemRepository.class), refresh,
                mock(AdminLogService.class), mock(ItemService.class), mock(UserDeletionService.class)));
        doReturn(null).when(admin).detail(anyLong());

        admin.moveGoogle(99L, 3L, "잘못 고름", "ip");
        assertEquals("g-123", old.getProviderId());
        assertEquals("a@b.c", old.getEmail());
        assertTrue(guest.isUnlinked());
        assertEquals(3L, guest.pairUserId());

        // 한 번 더 옮기면 다시 원래대로
        admin.moveGoogle(99L, 10L, "다시", "ip");
        assertEquals("g-123", guest.getProviderId());
        assertTrue(old.isUnlinked());
    }

    @Test
    void 짝_기록_없는_게스트는_옮기기_거절() {
        AdminUserService admin = new AdminUserService(mock(EntityManager.class), users, currencies, stats,
                mock(ItemRepository.class), mock(UserItemRepository.class), refresh,
                mock(AdminLogService.class), mock(ItemService.class), mock(UserDeletionService.class));
        assertThrows(IllegalArgumentException.class, () -> admin.moveGoogle(99L, 10L, "사유", "ip"));
    }
}
