package com.holyhabit.holyhabit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.holyhabit.holyhabit.entity.Provider;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

// 게스트는 운동 기록만 (2026-12-28)
class GuestFilterTest {

    private final GuestFilter filter = new GuestFilter(new ObjectMapper());

    @AfterEach void clear() { SecurityContextHolder.clearContext(); }

    private void loginAs(Provider provider) {
        User u = User.builder().uuid("u").email("e").nickname("게스트").provider(provider)
                .providerId("p").status(UserStatus.ACTIVE).build();
        CustomUserDetails d = new CustomUserDetails(u);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(d, null, d.getAuthorities()));
    }

    private int call(String method, String path) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, path);
        req.setRequestURI(path);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test void 게스트는_모험_상점_퀘스트보상을_못함() throws Exception {
        loginAs(Provider.GUEST);
        assertThat(call("POST", "/adventures/start")).isEqualTo(403);
        assertThat(call("POST", "/shop/gacha")).isEqualTo(403);
        assertThat(call("POST", "/quests/3/claim")).isEqualTo(403);
        assertThat(call("POST", "/items/1/equip")).isEqualTo(403);
    }

    @Test void 게스트도_보기와_운동기록은_됨() throws Exception {
        loginAs(Provider.GUEST);
        assertThat(call("GET", "/adventures/stages")).isEqualTo(200);
        assertThat(call("GET", "/quests")).isEqualTo(200);
        assertThat(call("POST", "/workouts")).isEqualTo(200);
        assertThat(call("POST", "/holly/chat")).isEqualTo(200);
    }

    @Test void 구글_유저는_그대로() throws Exception {
        loginAs(Provider.GOOGLE);
        assertThat(call("POST", "/adventures/start")).isEqualTo(200);
        assertThat(call("POST", "/shop/gacha")).isEqualTo(200);
    }

    @Test void 구글을_붙이면_일반유저가_되고_닉네임은_구글이름() {
        User u = User.builder().uuid("u").email("guest-1").nickname(User.GUEST_NICKNAME)
                .provider(Provider.GUEST).providerId("guest-1").status(UserStatus.ACTIVE).build();
        u.linkGoogle("a@b.c", "g-123", "홍길동");
        assertThat(u.isGuest()).isFalse();
        assertThat(u.getProvider()).isEqualTo(Provider.GOOGLE);
        assertThat(u.getProviderId()).isEqualTo("g-123");
        assertThat(u.getNickname()).isEqualTo("홍길동");
    }
}
