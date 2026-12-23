package com.holyhabit.holyhabit.controller;

import com.holyhabit.holyhabit.service.AdminCharacterOwnerService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 관리자 캐릭터 화면: 가진 사람 보기 (2026-12-22). /admin/** 는 ADMIN 만
@RestController
@RequestMapping("/admin/game/characters")
@RequiredArgsConstructor
public class AdminCharacterOwnerController {

    private final AdminCharacterOwnerService service;

    // GET /admin/game/characters/{id}/owners
    @GetMapping("/{id}/owners")
    public ResponseEntity<List<AdminCharacterOwnerService.Owner>> owners(@PathVariable Long id) {
        return ResponseEntity.ok(service.owners(id));
    }
}
