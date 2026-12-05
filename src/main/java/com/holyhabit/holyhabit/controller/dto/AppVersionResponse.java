package com.holyhabit.holyhabit.controller.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class AppVersionResponse {
    private String minVersion;
    private String latestVersion;
    private boolean forceUpdate;

    // 2026-12-05 점검 모드·공지 (관리자 사이트에서 바꿈). 예전 앱은 이 값을 무시함
    private boolean maintenance;
    private String maintenanceMessage;
    private Notice notice; // 공지가 꺼져 있으면 null

    public AppVersionResponse(String minVersion, String latestVersion, boolean forceUpdate) {
        this(minVersion, latestVersion, forceUpdate, false, null, null);
    }

    /** 앱 안 공지. id 가 바뀌면 앱이 다시 보여 줌 (같은 id 는 기기마다 1번) */
    public record Notice(long id, String title, String message) {}
}