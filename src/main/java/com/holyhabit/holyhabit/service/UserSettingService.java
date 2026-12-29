package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.UserSettingResponse;
import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserSetting;
import com.holyhabit.holyhabit.repository.UserRepository;
import com.holyhabit.holyhabit.repository.UserSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

// 홀리 기억 탭 설정 (드롭세트 숨김, 무게 기준, 키·몸무게)
@Service
@RequiredArgsConstructor
public class UserSettingService {

    static final double MIN_HEIGHT = 100, MAX_HEIGHT = 250;
    static final double MIN_WEIGHT = 20, MAX_WEIGHT = 300;

    private final UserSettingRepository userSettingRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public UserSettingResponse get(Long userId) {
        return UserSettingResponse.from(setting(userId), user(userId));
    }

    // 보낸 칸만 바꿈. 값이 null이면 지움 (키·몸무게·무게 기준)
    // 키·몸무게는 선택 동의(bodyConsent: true)를 받은 적이 있어야 저장. 둘 다 비면 동의도 취소
    @Transactional
    public UserSettingResponse update(Long userId, Map<String, Object> changes) {
        User user = user(userId); // 같은 트랜잭션이라 동의 기록도 함께 저장됨
        UserSetting s = setting(userId);
        apply(user, s, changes);
        return UserSettingResponse.from(userSettingRepository.save(s), user);
    }

    private User user(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new RuntimeException("유저 없음"));
    }

    private UserSetting setting(Long userId) {
        return userSettingRepository.findById(userId).orElseGet(() -> new UserSetting(userId));
    }

    static void apply(User user, UserSetting s, Map<String, Object> changes) {
        if (changes.containsKey("bodyConsent")) {
            if (!Boolean.TRUE.equals(changes.get("bodyConsent"))) throw bad();
            user.agreeBody();
        }
        if (user.getBodyConsentAt() == null
                && (changes.get("heightCm") != null || changes.get("weightKg") != null)) {
            throw new IllegalArgumentException("키·몸무게를 저장하려면 먼저 동의가 필요해요.");
        }
        changes.forEach((key, value) -> {
            switch (key) {
                case "bodyConsent" -> { } // 위에서 처리
                case "dropsetHidden" -> {
                    if (!(value instanceof Boolean hidden)) throw bad();
                    s.changeDropsetHidden(hidden);
                }
                case "allInOne" -> {
                    if (!(value instanceof Boolean on)) throw bad();
                    s.changeAllInOne(on);
                }
                case "weightBasis" -> {
                    if (value != null && !UserSetting.BASIS_PLATE.equals(value)
                            && !UserSetting.BASIS_TOTAL.equals(value)) throw bad();
                    s.changeWeightBasis((String) value);
                }
                case "heightCm" -> s.changeHeightCm(
                        number(value, MIN_HEIGHT, MAX_HEIGHT, "키는 100~250cm 사이로 적어주세요."));
                case "weightKg" -> s.changeWeightKg(
                        number(value, MIN_WEIGHT, MAX_WEIGHT, "몸무게는 20~300kg 사이로 적어주세요."));
                default -> throw bad();
            }
        });
        if (s.getHeightCm() == null && s.getWeightKg() == null) user.withdrawBodyConsent();
    }

    // 소수 첫째 자리까지
    private static Double number(Object value, double min, double max, String message) {
        if (value == null) return null;
        if (!(value instanceof Number n)) throw bad();
        double d = Math.round(n.doubleValue() * 10) / 10.0;
        if (d < min || d > max) throw new IllegalArgumentException(message);
        return d;
    }

    private static IllegalArgumentException bad() {
        return new IllegalArgumentException("바꿀 수 없는 값이에요.");
    }
}
