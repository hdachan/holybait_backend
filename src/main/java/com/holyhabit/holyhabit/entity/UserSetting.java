package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * 홀리 기억 탭 설정 (2026-12-13, 계정별). 행이 없으면 전부 기본값
 * - dropsetHidden: 운동 기록 화면의 '드롭세트 추가' 버튼 숨김
 * - weightBasis: 무게를 적는 기준 (NULL = 안 정함)
 * - heightCm / weightKg: 내 몸 (NULL = 안 적음). 선택 동의(users.body_consent_at)를 받아야 저장
 */
@Entity
@Table(name = "user_settings")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserSetting {

    public static final String BASIS_PLATE = "PLATE";  // 원판 한쪽
    public static final String BASIS_TOTAL = "TOTAL";  // 바벨 포함 전체

    // users.id
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "dropset_hidden", nullable = false)
    private boolean dropsetHidden;

    // 루틴 운동을 한 화면에서 옆으로 넘기며 기록 (2026-12-28, NULL = 꺼짐)
    @Column(name = "all_in_one")
    private Boolean allInOne;

    @Column(name = "weight_basis", length = 20)
    private String weightBasis;

    @Column(name = "height_cm")
    private Double heightCm;

    @Column(name = "weight_kg")
    private Double weightKg;

    private LocalDateTime updatedAt;

    public UserSetting(Long userId) {
        this.userId = userId;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    public void changeDropsetHidden(boolean hidden) { this.dropsetHidden = hidden; }
    public void changeWeightBasis(String basis) { this.weightBasis = basis; }
    public void changeAllInOne(boolean on) { this.allInOne = on; }
    public boolean isAllInOneOn() { return Boolean.TRUE.equals(allInOne); }
    public void changeHeightCm(Double heightCm) { this.heightCm = heightCm; }
    public void changeWeightKg(Double weightKg) { this.weightKg = weightKg; }
}
