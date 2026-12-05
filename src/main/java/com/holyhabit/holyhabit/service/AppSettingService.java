package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AppVersionResponse;
import com.holyhabit.holyhabit.entity.AppSetting;
import com.holyhabit.holyhabit.repository.AppSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * 앱 설정 (2026-12-04, 관리자 사이트 2단계)
 *
 * 앱의 업데이트 규칙 (splash_screen.dart)
 * - latestVersion의 앞자리·가운데 자리가 앱보다 높으면 강제 업데이트 (1.0.x → 1.1.0)
 * - 마지막 자리만 높으면 팝업 없음 (1.0.0 → 1.0.3)
 * - minVersion 미만이면 강제 (마지막 자리 업데이트를 꼭 강제해야 할 때)
 * - forceUpdate 값은 앱에서 쓰지 않음 (예전 앱 호환용으로 true 유지)
 * ⚠️ 스토어에 새 버전이 보이기 전에 올리면, 사용자가 업데이트할 수 없는데 앱이 막힘
 */
@Service
@RequiredArgsConstructor
public class AppSettingService {

    public static final String MIN_VERSION = "min_version";
    public static final String LATEST_VERSION = "latest_version";

    // 표에 값이 없을 때 (예전에 코드에 고정돼 있던 값)
    private static final String DEFAULT_VERSION = "1.0.0";

    private static final Pattern VERSION = Pattern.compile("^\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}$");

    private final AppSettingRepository appSettingRepository;
    private final AdminLogService adminLogService;

    @Transactional(readOnly = true)
    public AppVersionResponse getVersion() {
        return new AppVersionResponse(
                get(MIN_VERSION, DEFAULT_VERSION),
                get(LATEST_VERSION, DEFAULT_VERSION),
                true
        );
    }

    /** 앱이 켤 때·돌아올 때 부르는 /app/version: 버전 + 점검 모드 + 공지 */
    @Transactional(readOnly = true)
    public AppVersionResponse getAppStatus() {
        Maintenance m = getMaintenance();
        NoticeSetting n = getNotice();
        return new AppVersionResponse(
                get(MIN_VERSION, DEFAULT_VERSION),
                get(LATEST_VERSION, DEFAULT_VERSION),
                true,
                m.on(),
                m.on() ? m.message() : null,
                n.on() ? new AppVersionResponse.Notice(n.id(), n.title(), n.message()) : null
        );
    }

    // ══════════ 점검 모드 (2026-12-05) ══════════
    // 켜면: 앱은 "점검 중" 화면만 보임, 서버는 일반 유저 요청을 503 (503_001) 으로 거절 (MaintenanceFilter)
    // 관리자 계정·/admin·/app·로그인 요청은 통과 → 관리자는 점검 중에도 앱·사이트로 확인 가능

    public static final String MAINTENANCE_ON = "maintenance_on";
    public static final String MAINTENANCE_MESSAGE = "maintenance_message";
    private static final String DEFAULT_MAINTENANCE_MESSAGE = "더 좋은 서비스를 위해 점검 중이에요. 잠시 후 다시 접속해 주세요.";

    public record Maintenance(boolean on, String message) {}

    // 요청마다 DB를 읽지 않도록 5초 동안 기억 (바꾸면 바로 갱신)
    private volatile Maintenance cachedMaintenance;
    private volatile long cachedAt;

    public Maintenance cachedMaintenance() {
        Maintenance m = cachedMaintenance;
        if (m == null || System.currentTimeMillis() - cachedAt > 5_000) {
            m = getMaintenance();
            cachedMaintenance = m;
            cachedAt = System.currentTimeMillis();
        }
        return m;
    }

    @Transactional(readOnly = true)
    public Maintenance getMaintenance() {
        return new Maintenance(
                "true".equals(get(MAINTENANCE_ON, "false")),
                get(MAINTENANCE_MESSAGE, DEFAULT_MAINTENANCE_MESSAGE));
    }

    @Transactional
    public Maintenance updateMaintenance(Long adminUserId, Boolean on, String message, String ipAddress) {
        boolean newOn = Boolean.TRUE.equals(on);
        String msg = AdminSupport.text(message, "점검 안내 문구", 250, false);
        if (msg == null) msg = DEFAULT_MAINTENANCE_MESSAGE;
        Maintenance before = getMaintenance();
        AdminSupport.Diff diff = new AdminSupport.Diff()
                .add("점검", before.on() ? "켜짐" : "꺼짐", newOn ? "켜짐" : "꺼짐")
                .add("문구", before.message(), msg);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        set(MAINTENANCE_ON, String.valueOf(newOn), adminUserId);
        set(MAINTENANCE_MESSAGE, msg, adminUserId);
        adminLogService.record(adminUserId, newOn == before.on() ? "MAINTENANCE_UPDATE"
                        : (newOn ? "MAINTENANCE_ON" : "MAINTENANCE_OFF"),
                "app_settings", diff.toString(), ipAddress);
        Maintenance after = new Maintenance(newOn, msg);
        cachedMaintenance = after;
        cachedAt = System.currentTimeMillis();
        return after;
    }

    // ══════════ 앱 안 공지 (2026-12-05) ══════════
    // 켜져 있으면 앱이 홈에 들어갈 때(또는 돌아올 때) 팝업 1번. 기기마다 본 id 를 기억
    // 제목·내용을 바꾸거나 다시 켜면 id 가 올라가서 다시 보임

    public static final String NOTICE_ON = "notice_on";
    public static final String NOTICE_ID = "notice_id";
    public static final String NOTICE_TITLE = "notice_title";
    public static final String NOTICE_MESSAGE = "notice_message";

    public record NoticeSetting(boolean on, long id, String title, String message) {}

    @Transactional(readOnly = true)
    public NoticeSetting getNotice() {
        long id;
        try {
            id = Long.parseLong(get(NOTICE_ID, "0"));
        } catch (NumberFormatException e) {
            id = 0;
        }
        return new NoticeSetting("true".equals(get(NOTICE_ON, "false")), id,
                get(NOTICE_TITLE, ""), get(NOTICE_MESSAGE, ""));
    }

    @Transactional
    public NoticeSetting updateNotice(Long adminUserId, Boolean on, String title, String message, String ipAddress) {
        boolean newOn = Boolean.TRUE.equals(on);
        String t = AdminSupport.text(title, "공지 제목", 50, newOn);
        String m = AdminSupport.text(message, "공지 내용", 250, newOn);
        if (t == null) t = "";
        if (m == null) m = "";
        NoticeSetting before = getNotice();
        AdminSupport.Diff diff = new AdminSupport.Diff()
                .add("공지", before.on() ? "켜짐" : "꺼짐", newOn ? "켜짐" : "꺼짐")
                .add("제목", before.title(), t)
                .add("내용", before.message(), m);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        // 켜져서 보이게 되는 내용이 바뀌면 새 공지 (모두에게 다시 보임)
        boolean contentChanged = !t.equals(before.title()) || !m.equals(before.message());
        long id = before.id();
        if (newOn && (!before.on() || contentChanged)) id = before.id() + 1;
        set(NOTICE_ON, String.valueOf(newOn), adminUserId);
        set(NOTICE_ID, String.valueOf(id), adminUserId);
        set(NOTICE_TITLE, t, adminUserId);
        set(NOTICE_MESSAGE, m, adminUserId);
        adminLogService.record(adminUserId, newOn ? "NOTICE_UPDATE" : "NOTICE_OFF", "app_settings",
                diff + (id != before.id() ? " (공지 번호 " + id + ")" : ""), ipAddress);
        return new NoticeSetting(newOn, id, t, m);
    }

    @Transactional
    public AppVersionResponse updateVersion(Long adminUserId, String minVersion, String latestVersion,
                                            String ipAddress) {
        String min = minVersion == null ? "" : minVersion.trim();
        String latest = latestVersion == null ? "" : latestVersion.trim();
        if (!VERSION.matcher(min).matches() || !VERSION.matcher(latest).matches()) {
            throw new IllegalArgumentException("버전은 1.2.3 형식으로 적어 주세요.");
        }
        if (compare(min, latest) > 0) {
            throw new IllegalArgumentException("최소 버전이 최신 버전보다 높을 수 없습니다.");
        }

        AppVersionResponse before = getVersion();
        set(MIN_VERSION, min, adminUserId);
        set(LATEST_VERSION, latest, adminUserId);

        adminLogService.record(adminUserId, "APP_VERSION_UPDATE", "app_settings",
                "min " + before.getMinVersion() + " → " + min
                        + ", latest " + before.getLatestVersion() + " → " + latest,
                ipAddress);
        return new AppVersionResponse(min, latest, true);
    }

    private String get(String key, String defaultValue) {
        return appSettingRepository.findById(key).map(AppSetting::getValue).orElse(defaultValue);
    }

    private void set(String key, String value, Long adminUserId) {
        appSettingRepository.findById(key).ifPresentOrElse(
                s -> s.change(value, adminUserId),
                () -> appSettingRepository.save(AppSetting.builder()
                        .key(key).value(value).updatedBy(adminUserId).build())
        );
    }

    /** "1.2.3" 비교: 앞이 크면 양수 */
    static int compare(String a, String b) {
        String[] x = a.split("\\.");
        String[] y = b.split("\\.");
        for (int i = 0; i < 3; i++) {
            int d = Integer.parseInt(x[i]) - Integer.parseInt(y[i]);
            if (d != 0) return d;
        }
        return 0;
    }
}
