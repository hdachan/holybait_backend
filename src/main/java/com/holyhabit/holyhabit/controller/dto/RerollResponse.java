package com.holyhabit.holyhabit.controller.dto;

// 다시 돌리기 결과: level 레벨업 때 오른 양이 before → after 로 바뀜
public record RerollResponse(int level, int before, int after, CharacterStatResponse character) {}
