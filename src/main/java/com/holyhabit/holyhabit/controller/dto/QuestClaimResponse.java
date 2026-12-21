package com.holyhabit.holyhabit.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class QuestClaimResponse {
    private int rewardGold;
    private int remainingGold;
    private int rewardShoeCoin;
    private String rewardItemName;  // null = 아이템 보상 없음
    private int rewardItemCount;
}