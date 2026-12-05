package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * 관리자 작업 기록 (2026-12-04): 누가, 언제, 무엇을 바꿨는지
 * - 관리자 사이트에서 값을 바꾸는 API는 모두 여기에 한 줄씩 남김
 * - 유저와 FK로 묶지 않음 (기록은 지워지지 않게)
 */
@Entity
@Table(name = "admin_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class AdminLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 작업한 관리자 users.id
    @Column(name = "admin_user_id", nullable = false)
    private Long adminUserId;

    // 무엇을 했는지 (예: APP_VERSION_UPDATE)
    @Column(nullable = false, length = 50)
    private String action;

    // 대상 (예: app_version, items:7)
    @Column(length = 100)
    private String target;

    // 바뀐 내용 (예: 바꾸기 전·후 값)
    @Column(columnDefinition = "TEXT")
    private String detail;

    @Column(name = "ip_address", length = 64)
    private String ipAddress;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
