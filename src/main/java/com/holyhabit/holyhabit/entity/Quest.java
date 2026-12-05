package com.holyhabit.holyhabit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "quests")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Quest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String type; // tutorial / daily / weekly / achievement

    @Column(nullable = false, length = 100)
    private String title;

    @Column(length = 255)
    private String description;

    @Column(name = "action_type", nullable = false, length = 50)
    private String actionType; // create_routine / log_workout / battle_win / check_character / level_up

    @Column(name = "target_count", nullable = false)
    @Builder.Default
    private Integer targetCount = 1;

    @Column(name = "reward_gold", nullable = false)
    @Builder.Default
    private Integer rewardGold = 0;

    @Column(name = "reward_exp", nullable = false)
    @Builder.Default
    private Integer rewardExp = 0;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // 관리자 사이트에서 수정 (type·action_type은 유저 진행 기록과 묶여 있어 바꾸지 않음)
    public void adminUpdate(String title, String description, Integer targetCount,
                            Integer rewardGold, Integer rewardExp, Integer sortOrder, Boolean isActive) {
        this.title = title;
        this.description = description;
        this.targetCount = targetCount;
        this.rewardGold = rewardGold;
        this.rewardExp = rewardExp;
        this.sortOrder = sortOrder;
        this.isActive = isActive;
    }
}