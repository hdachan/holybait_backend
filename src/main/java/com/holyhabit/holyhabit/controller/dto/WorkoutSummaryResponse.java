package com.holyhabit.holyhabit.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class WorkoutSummaryResponse {
    private final int thisWeekCount;      // 이번 주 운동 횟수
    private final int streakDays;         // 지금 연속 운동 (운동한 날만 셈, 이틀 연속 쉬면 끊김)
    private final int totalExercises;     // 총 운동 종목 수
    private final int bestStreakDays;     // 최고 연속 기록
    private final String lastWorkoutDate; // 마지막 운동 날짜 "yyyy-MM-dd" (없으면 null)
}
