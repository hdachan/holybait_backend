package com.holyhabit.holyhabit.controller.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;

public class WorkoutRequest {

    private Long routineExerciseId;
    private List<SetRequest> sets;
    // 앱 따라하기(튜토리얼)에서 저장 → 기록·코인 없이 튜토리얼 퀘스트만 완료. 예전 앱은 안 보냄 = false
    private boolean tutorial;

    public Long getRoutineExerciseId() { return routineExerciseId; }
    public List<SetRequest> getSets() { return sets; }
    public boolean isTutorial() { return tutorial; }

    public static class SetRequest {
        private BigDecimal weightKg;
        private Integer reps;

        @JsonProperty("isDropset")
        private boolean isDropset;

        public BigDecimal getWeightKg() { return weightKg; }
        public Integer getReps() { return reps; }
        public boolean isDropset() { return isDropset; }
    }
}
