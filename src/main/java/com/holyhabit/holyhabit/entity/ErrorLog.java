package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 서버에서 처리되지 않은 에러(500) 기록 (2026-12-29)
 * - 같은 에러(종류 + 우리 코드 위치 + 주소)는 1줄로 묶고 count·last_at 만 올림
 * - 사람은 마지막으로 겪은 user_id 만 (IP 안 남김), 90일 지나면 자동 삭제 (ErrorLogService.cleanup)
 * - checked_at = 관리자가 '확인함'을 누른 때. 그 뒤에 또 나면 다시 '새 에러'로 보임
 */
@Entity
@Table(name = "error_logs", indexes = @Index(name = "idx_error_logs_last", columnList = "last_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ErrorLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String fingerprint;

    @Column(name = "error_type", nullable = false, length = 200)
    private String errorType;

    @Column(length = 500)
    private String message;

    // 우리 코드에서 처음 만나는 줄 (클래스.메서드:줄)
    @Column(length = 300)
    private String location;

    @Column(length = 10)
    private String method;

    // 숫자는 {id} 로 바꾼 주소
    @Column(length = 200)
    private String path;

    @Column(columnDefinition = "TEXT")
    private String stack;

    @Column(name = "last_user_id")
    private Long lastUserId;

    @Column(nullable = false)
    private Integer count;

    @Column(name = "first_at", nullable = false)
    private LocalDateTime firstAt;

    @Column(name = "last_at", nullable = false)
    private LocalDateTime lastAt;

    @Column(name = "checked_at")
    private LocalDateTime checkedAt;

    public ErrorLog(String fingerprint, String errorType, String message, String location,
                    String method, String path, String stack, Long userId, LocalDateTime now) {
        this.fingerprint = fingerprint;
        this.errorType = errorType;
        this.message = message;
        this.location = location;
        this.method = method;
        this.path = path;
        this.stack = stack;
        this.lastUserId = userId;
        this.count = 1;
        this.firstAt = now;
        this.lastAt = now;
    }

    public void hit(String message, String stack, Long userId, LocalDateTime now) {
        this.count = count + 1;
        this.message = message;
        this.stack = stack;
        this.lastUserId = userId;
        this.lastAt = now;
    }

    public void check(LocalDateTime now) {
        this.checkedAt = now;
    }

    public boolean isNew() {
        return checkedAt == null || lastAt.isAfter(checkedAt);
    }
}
