package com.holyhabit.holyhabit.controller.dto;

import com.holyhabit.holyhabit.entity.User;
import com.holyhabit.holyhabit.entity.UserSetting;

// 홀리 기억 탭 설정. weightBasis = PLATE(원판 한쪽) / TOTAL(바벨 포함) / null
// bodyConsented = 키·몸무게 수집(선택)에 동의했는지
public record UserSettingResponse(boolean dropsetHidden, String weightBasis, Double heightCm, Double weightKg,
                                  boolean bodyConsented, boolean allInOne) {

    public UserSettingResponse(boolean dropsetHidden, String weightBasis, Double heightCm, Double weightKg,
                               boolean bodyConsented) {
        this(dropsetHidden, weightBasis, heightCm, weightKg, bodyConsented, false);
    }

    public static UserSettingResponse from(UserSetting s, User user) {
        return new UserSettingResponse(s.isDropsetHidden(), s.getWeightBasis(), s.getHeightCm(), s.getWeightKg(),
                user.getBodyConsentAt() != null, s.isAllInOneOn());
    }
}
