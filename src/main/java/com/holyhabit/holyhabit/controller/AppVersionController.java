package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.AppVersionResponse;
import com.holyhabit.holyhabit.service.AppSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/app")
@RequiredArgsConstructor
public class AppVersionController {

    private final AppSettingService appSettingService;

    // ⚠️ 배포 체크리스트
    // 1. pubspec.yaml version 올리기 (매번 필수)
    // 2. 스토어 심사 통과 + 스토어에서 새 버전이 보이는지 확인
    // 3. (강제 업데이트가 필요할 때만) 관리자 사이트에서 최신·최소 버전 바꾸기
    //    → 2026-12-04부터 값은 app_settings 표 (서버 재배포 불필요). 규칙은 AppSettingService 주석
    // 앱 버전 정보 + 점검 모드 + 공지 (2026-12-05)
    // GET /app/version
    @GetMapping("/version")
    public ResponseEntity<AppVersionResponse> getVersion() {
        return ResponseEntity.ok(appSettingService.getAppStatus());
    }
}
