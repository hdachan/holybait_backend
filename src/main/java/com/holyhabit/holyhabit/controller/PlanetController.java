package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.controller.dto.PlanetResponse;
import com.holyhabit.holyhabit.security.CustomUserDetails;
import com.holyhabit.holyhabit.service.PlanetService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/planets")
@RequiredArgsConstructor
public class PlanetController {

    private final PlanetService planetService;

    // 공개 행성 목록 (스테이지마다 열렸는지·이겼는지 포함)
    // GET /planets
    @GetMapping
    public ResponseEntity<List<PlanetResponse>> getPlanets(@AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(planetService.getPlanets(u.getUserId()));
    }

    // 특정 행성 상세 (탐험 구역 포함)
    // GET /planets/{planetId}
    @GetMapping("/{planetId}")
    public ResponseEntity<PlanetResponse> getPlanet(@PathVariable Long planetId,
                                                    @AuthenticationPrincipal CustomUserDetails u) {
        return ResponseEntity.ok(planetService.getPlanets(u.getUserId()).stream()
                .filter(p -> p.getId().equals(planetId)).findFirst()
                .orElseThrow(() -> new RuntimeException("행성을 찾을 수 없습니다.")));
    }
}
