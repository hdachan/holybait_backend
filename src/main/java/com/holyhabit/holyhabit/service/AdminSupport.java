package com.holyhabit.holyhabit.service;

import java.util.Objects;

/**
 * 관리자 사이트 공통 도구 (2026-12-05)
 * - 입력 검사: 잘못되면 IllegalArgumentException → GlobalExceptionHandler가 400 + 메시지로 보냄
 * - Diff: 작업 기록(admin_logs)에 "바뀐 칸만" 남기기
 */
final class AdminSupport {

    private AdminSupport() {}

    /** 글자 칸. required=false면 빈칸은 null로 저장 */
    static String text(String value, String label, int maxLength, boolean required) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) {
            if (required) throw new IllegalArgumentException(label + "을(를) 입력해 주세요.");
            return null;
        }
        if (v.length() > maxLength) {
            throw new IllegalArgumentException(label + "은(는) " + maxLength + "자까지 입력할 수 있어요.");
        }
        return v;
    }

    static int number(Integer value, String label, int min, int max) {
        if (value == null) throw new IllegalArgumentException(label + "을(를) 입력해 주세요.");
        if (value < min || value > max) {
            throw new IllegalArgumentException(label + "은(는) " + min + " ~ " + max + " 사이로 입력해 주세요.");
        }
        return value;
    }

    static long bigNumber(Long value, String label, long min, long max) {
        if (value == null) throw new IllegalArgumentException(label + "을(를) 입력해 주세요.");
        if (value < min || value > max) {
            throw new IllegalArgumentException(label + "은(는) " + min + " ~ " + max + " 사이로 입력해 주세요.");
        }
        return value;
    }

    /** 확률 0.0 ~ 1.0 */
    static double chance(Double value, String label) {
        if (value == null) throw new IllegalArgumentException(label + "을(를) 입력해 주세요.");
        if (value.isNaN() || value < 0 || value > 1) {
            throw new IllegalArgumentException(label + "은(는) 0 ~ 1 사이로 입력해 주세요. (예: 0.15 = 15%)");
        }
        return value;
    }

    static boolean flag(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    /** 작업 기록용: 바뀐 칸만 "이름: 전 → 후" */
    static final class Diff {
        private final StringBuilder sb = new StringBuilder();

        Diff add(String field, Object before, Object after) {
            if (Objects.equals(before, after)) return this;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(field).append(": ").append(show(before)).append(" → ").append(show(after));
            return this;
        }

        boolean isEmpty() {
            return sb.isEmpty();
        }

        @Override
        public String toString() {
            return sb.isEmpty() ? "변경 없음" : sb.toString();
        }

        private static String show(Object v) {
            if (v == null) return "(없음)";
            String s = String.valueOf(v);
            return s.length() > 60 ? s.substring(0, 60) + "…" : s;
        }
    }
}
