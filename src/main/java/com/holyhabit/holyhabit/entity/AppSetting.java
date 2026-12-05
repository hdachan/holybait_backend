package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * 앱 설정 (이름-값) (2026-12-04, 관리자 사이트 2단계)
 * - 지금 쓰는 이름: min_version, latest_version (앱 업데이트 팝업)
 * - 값이 없으면 코드의 기본값을 씀 (AppSettingService)
 * - 바꾼 기록은 admin_logs 에 남음
 */
@Entity
@Table(name = "app_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Builder
public class AppSetting {

    @Id
    @Column(name = "setting_key", length = 100)
    private String key;

    @Column(name = "setting_value", nullable = false, length = 255)
    private String value;

    // 마지막으로 바꾼 관리자 users.id
    @Column(name = "updated_by")
    private Long updatedBy;

    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public void change(String value, Long adminUserId) {
        this.value = value;
        this.updatedBy = adminUserId;
    }
}
