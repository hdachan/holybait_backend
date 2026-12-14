package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserSetting;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// 키·몸무게는 선택 동의를 받아야 저장되는지 (스프링·DB 없이)
class UserSettingConsentTest {

    private final User user = User.builder().build();
    private final UserSetting s = new UserSetting(1L);

    private static Map<String, Object> clear(String... keys) {
        Map<String, Object> m = new HashMap<>();
        for (String k : keys) m.put(k, null);
        return m;
    }

    @Test
    void 동의_없이는_저장_안_됨() {
        assertThrows(IllegalArgumentException.class,
                () -> UserSettingService.apply(user, s, Map.of("heightCm", 172.0)));
        assertThrows(IllegalArgumentException.class,
                () -> UserSettingService.apply(user, s, Map.of("weightKg", 68.0, "bodyConsent", false)));
        assertNull(s.getHeightCm());
        assertNull(s.getWeightKg());
    }

    @Test
    void 동의하면_저장되고_다음부터는_안_물어봄() {
        UserSettingService.apply(user, s, Map.of("heightCm", 172.0, "bodyConsent", true));
        UserSettingService.apply(user, s, Map.of("weightKg", 68));
        assertEquals(172.0, s.getHeightCm());
        assertEquals(68.0, s.getWeightKg());
        assertNotNull(user.getBodyConsentAt());
    }

    @Test
    void 둘_다_지우면_동의도_취소() {
        UserSettingService.apply(user, s, Map.of("heightCm", 172.0, "weightKg", 68, "bodyConsent", true));
        UserSettingService.apply(user, s, clear("heightCm"));
        assertNotNull(user.getBodyConsentAt());
        UserSettingService.apply(user, s, clear("weightKg"));
        assertNull(user.getBodyConsentAt());
    }

    @Test
    void 다른_설정은_동의와_상관없음() {
        UserSettingService.apply(user, s, Map.of("dropsetHidden", true, "weightBasis", "PLATE"));
        assertTrue(s.isDropsetHidden());
        assertNull(user.getBodyConsentAt());
    }

    @Test
    void 필수_동의하면_날짜와_버전이_남음() {
        user.completeConsent(false, AuthService.TERMS_VERSION);
        assertTrue(user.isConsentCompleted());
        assertNotNull(user.getConsentAt());
        assertEquals(AuthService.TERMS_VERSION, user.getConsentVersion());
        assertNull(user.getBodyConsentAt()); // 키·몸무게는 따로
    }
}
