package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.service.QuestService.WorkoutRow;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 운동 퀘스트 세는 규칙 (2026-12-24)
class WorkoutQuestTest {

    private static final LocalDate MON = LocalDate.of(2026, 12, 21);

    private static WorkoutRow row(int day, long exercise, String part) {
        return new WorkoutRow(MON.plusDays(day), exercise, part);
    }

    @Test
    void 하루에_부위_3곳을_몰아서_하면_1() {
        List<WorkoutRow> rows = List.of(row(0, 1, "가슴"), row(0, 2, "등"), row(0, 3, "하체"));
        assertEquals(1, QuestService.workoutValue(QuestService.ACTION_WORKOUT_PARTS_DAYS, rows, MON));
        assertEquals(3, QuestService.workoutValue(QuestService.ACTION_WORKOUT_PARTS, rows, MON));
        assertEquals(3, QuestService.workoutValue(QuestService.ACTION_WORKOUT_EXERCISES, rows, MON));
        assertEquals(1, QuestService.workoutValue(QuestService.ACTION_WORKOUT_DAYS, rows, MON));
    }

    @Test
    void 사흘에_나눠_부위_3곳이면_3() {
        List<WorkoutRow> rows = List.of(row(0, 1, "가슴"), row(0, 2, "등"), row(1, 1, "가슴"), row(2, 3, "하체"));
        assertEquals(3, QuestService.workoutValue(QuestService.ACTION_WORKOUT_PARTS_DAYS, rows, MON.plusDays(2)));
    }

    @Test
    void 연속_운동은_하루_쉬어도_이어짐() {
        // 월·수·목 운동 → 3 (화요일 하루 쉼은 괜찮음), 그 뒤 이틀 쉬고 일요일 → 끊김
        List<WorkoutRow> rows = List.of(row(0, 1, "가슴"), row(2, 1, "가슴"), row(3, 1, "가슴"), row(6, 1, "가슴"));
        assertEquals(3, QuestService.workoutValue(QuestService.ACTION_WORKOUT_STREAK, rows, MON.plusDays(6)));
    }
}
