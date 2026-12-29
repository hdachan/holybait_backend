package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.ErrorLog;
import com.holyhabit.holyhabit.repository.ErrorLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

/**
 * 관리자 '에러' 메뉴 (2026-12-29)
 * - GlobalExceptionHandler 가 500 에러를 넘기면 같은 에러끼리 묶어서 error_logs 에 저장
 * - 저장이 실패해도 원래 응답에는 영향 없음 (부르는 쪽에서 감쌈), 원래 작업과 따로 저장(REQUIRES_NEW)
 * - 서버 1대 전제라 synchronized 로 같은 에러 동시 INSERT 를 막음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ErrorLogService {

    public static final int KEEP_DAYS = 90;
    private static final String APP_PACKAGE = "com.holyhabit";

    private final ErrorLogRepository errorLogRepository;
    private final AdminLogService adminLogService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public synchronized void record(Throwable ex, String method, String rawPath, Long userId) {
        Throwable root = ex;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();

        String type = cut(root.getClass().getName(), 200);
        String location = cut(appFrame(ex), 300);
        String path = cut(rawPath == null ? null : rawPath.replaceAll("/\\d+", "/{id}"), 200);
        String m = cut(method, 10);
        String message = cut(root.getMessage(), 500);
        String stack = cut(shortStack(ex), 4000);
        String fp = hash(type + "|" + location + "|" + m + " " + path);
        LocalDateTime now = LocalDateTime.now();

        errorLogRepository.findByFingerprint(fp).ifPresentOrElse(
                e -> e.hit(message, stack, userId, now),
                () -> errorLogRepository.save(new ErrorLog(fp, type, message, location, m, path, stack, userId, now)));
    }

    public record Row(Long id, String errorType, String message, String location, String method, String path,
                      String stack, Long lastUserId, int count, LocalDateTime firstAt, LocalDateTime lastAt,
                      LocalDateTime checkedAt, boolean isNew) {}

    public record View(List<Row> rows, long newCount, long today, long week, int keepDays) {}

    @Transactional(readOnly = true)
    public View view() {
        List<ErrorLog> list = errorLogRepository.findTop200ByOrderByLastAtDesc();
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime week = today.minusDays(6);
        return new View(
                list.stream().map(e -> new Row(e.getId(), e.getErrorType(), e.getMessage(), e.getLocation(),
                        e.getMethod(), e.getPath(), e.getStack(), e.getLastUserId(), e.getCount(),
                        e.getFirstAt(), e.getLastAt(), e.getCheckedAt(), e.isNew())).toList(),
                errorLogRepository.countNew(),
                list.stream().filter(e -> !e.getLastAt().isBefore(today)).count(),
                list.stream().filter(e -> !e.getLastAt().isBefore(week)).count(),
                KEEP_DAYS);
    }

    // id 가 null 이면 새 에러 전부
    @Transactional
    public View check(Long adminUserId, Long id, String ip) {
        LocalDateTime now = LocalDateTime.now();
        List<ErrorLog> targets = id == null
                ? errorLogRepository.findAllNew()
                : List.of(errorLogRepository.findById(id)
                        .orElseThrow(() -> new IllegalArgumentException("에러 기록을 찾을 수 없어요.")));
        targets.forEach(e -> e.check(now));
        adminLogService.record(adminUserId, "ERROR_CHECK", id == null ? "all" : "error:" + id,
                "확인함 " + targets.size() + "개", ip);
        return view();
    }

    // 매일 04:00, 마지막으로 난 지 90일 지난 줄 삭제
    @Scheduled(cron = "0 0 4 * * *")
    @Transactional
    public void cleanup() {
        int deleted = errorLogRepository.deleteOlderThan(LocalDateTime.now().minusDays(KEEP_DAYS));
        log.info("[스케줄러] 에러 기록 정리 — error_logs: {}건 삭제", deleted);
    }

    // 우리 코드(com.holyhabit)에서 처음 만나는 줄. 바깥 예외부터 찾음 (바깥 쪽 줄이 알아보기 쉬움)
    static String appFrame(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
            for (StackTraceElement f : t.getStackTrace()) {
                if (f.getClassName().startsWith(APP_PACKAGE) && !f.getClassName().contains("$$")) {
                    String cls = f.getClassName().substring(f.getClassName().lastIndexOf('.') + 1);
                    return cls + "." + f.getMethodName() + ":" + f.getLineNumber();
                }
            }
        }
        return "(우리 코드 밖)";
    }

    // 예외 이름·메시지 + 우리 코드 줄만 (프레임워크 줄은 뺌)
    static String shortStack(Throwable ex) {
        StringBuilder sb = new StringBuilder();
        int depth = 0;
        for (Throwable t = ex; t != null && depth < 5; t = t.getCause() == t ? null : t.getCause(), depth++) {
            if (depth > 0) sb.append("원인: ");
            sb.append(t.getClass().getName()).append(": ").append(t.getMessage()).append('\n');
            int lines = 0;
            for (StackTraceElement f : t.getStackTrace()) {
                if (f.getClassName().startsWith(APP_PACKAGE) && !f.getClassName().contains("$$") && lines < 8) {
                    sb.append("    at ").append(f).append('\n');
                    lines++;
                }
            }
        }
        return sb.toString();
    }

    private static String cut(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }
}
