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

    // 신발코인 보상 (하루 20개 한도와 상관없이 줌). null = 없음
    @Column(name = "reward_shoe_coin")
    private Integer rewardShoeCoin;

    // 아이템 보상 (items.item_key, 개수). null = 없음
    @Column(name = "reward_item_key", length = 50)
    private String rewardItemKey;

    @Column(name = "reward_item_count")
    private Integer rewardItemCount;

    // action_type 이 stage_clear 일 때: 이겨야 하는 스테이지 번호 (예: 1-1)
    @Column(name = "target_code", length = 10)
    private String targetCode;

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
                            Integer rewardGold, Integer rewardExp, Integer sortOrder, Boolean isActive,
                            Integer rewardShoeCoin, String rewardItemKey, Integer rewardItemCount) {
        this.title = title;
        this.description = description;
        this.targetCount = targetCount;
        this.rewardGold = rewardGold;
        this.rewardExp = rewardExp;
        this.sortOrder = sortOrder;
        this.isActive = isActive;
        this.rewardShoeCoin = rewardShoeCoin;
        this.rewardItemKey = rewardItemKey;
        this.rewardItemCount = rewardItemCount;
    }
}