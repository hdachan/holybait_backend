package com.holyhabit.holyhabit.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 연속 운동 규칙: 운동한 날만 셈, 하루 쉼은 괜찮고 이틀 연속 쉬면 끊김
class WorkoutStreakTest {

    // 2026-12-07 = 월요일
    private static final LocalDate MON = LocalDate.of(2026, 12, 7);
    private static final LocalDate TUE = MON.plusDays(1);
    private static final LocalDate WED = MON.plusDays(2);
    private static final LocalDate THU = MON.plusDays(3);
    private static final LocalDate FRI = MON.plusDays(4);

    private WorkoutService.Streak calc(LocalDate today, LocalDate... dates) {
        return WorkoutService.calculateStreak(List.of(dates), today);
    }

    @Test
    void 기록_없음() {
        assertEquals(new WorkoutService.Streak(0, 0), calc(MON));
    }

    @Test
    void 월_화쉼_수_목_은_3() {
        assertEquals(3, calc(THU, MON, WED, THU).current());
    }

    @Test
    void 월_화수쉼_목_은_끊겨서_1() {
        WorkoutService.Streak s = calc(THU, MON, THU);
        assertEquals(1, s.current());
        assertEquals(1, s.best());
    }

    @Test
    void 월운동_오늘_수요일_아직안함_이면_유지() {
        assertEquals(1, calc(WED, MON).current());
    }

    @Test
    void 월운동_오늘_목요일_아직안함_이면_끊김() {
        WorkoutService.Streak s = calc(THU, MON);
        assertEquals(0, s.current());
        assertEquals(1, s.best());
    }

    @Test
    void 최고기록은_예전_연속도_기억() {
        // 월 화 수 연속 3 → 목금 쉼… 다음 주 월 1
        LocalDate nextMon = MON.plusDays(7);
        WorkoutService.Streak s = calc(nextMon, MON, TUE, WED, nextMon);
        assertEquals(1, s.current());
        assertEquals(3, s.best());
    }

    @Test
    void 오늘_운동하면_바로_포함() {
        assertEquals(2, calc(FRI, WED, FRI).current());
    }
}
