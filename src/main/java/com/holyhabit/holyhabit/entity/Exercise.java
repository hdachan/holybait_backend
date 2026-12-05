package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "exercises")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class Exercise {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String target; // 하체 / 가슴 / 등 / 어깨 / 팔

    @Column(nullable = false)
    private boolean isCustom; // false = 앱 제공 / true = 유저 커스텀

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user; // isCustom=true일 때만 값 있음, false면 null

    // 커스텀 운동 "삭제" = 숨기기. 목록에서만 빠지고 예전 기록·루틴에는 그대로 남음 (NULL = 안 숨김)
    @Column(name = "is_hidden")
    private Boolean hidden;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 커스텀 운동 이름·부위 수정
    public void update(String name, String target) {
        this.name = name;
        this.target = target;
    }

    // 관리자 사이트: 기본 운동 이름·부위·숨기기 (2026-12-05)
    public void adminUpdate(String name, String target, boolean hidden) {
        this.name = name;
        this.target = target;
        this.hidden = hidden;
    }

    public void hide() {
        this.hidden = true;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
