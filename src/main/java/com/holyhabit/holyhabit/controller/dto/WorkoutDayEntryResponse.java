package com.holyhabit.holyhabit.controller.dto;

// 운동 결과(통계·리포트) 화면용: 운동 기록 1개 = 1줄. 앱이 날짜·부위·요일·시간대로 묶어서 보여줌
public record WorkoutDayEntryResponse(
        String date,        // "yyyy-MM-dd" (자정 기준)
        String time,        // "HH:mm" 처음 저장한 시각 (시간대 통계용)
        Long exerciseId,
        String exerciseName,
        String target,      // 하체 / 가슴 / 등 / 어깨 / 팔
        String routineName  // 저장할 때 쓴 루틴. 루틴을 고치거나 지워서 연결이 끊겼으면 null
) {}
