package com.holyhabit.holyhabit.controller;

import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

// 관리자 '홀리 AI' 화면: 홀리로 바꾼 설정이 몇 명인지 (2026-12-22, 보기 전용). /admin/** 는 ADMIN 만
// 대화 내용은 저장하지 않으므로 설정(user_settings) 결과만 셈. 데이터가 지워진 탈퇴 유저는 뺌
@RestController
@RequestMapping("/admin/holly")
@RequiredArgsConstructor
public class AdminHollyController {

    private final EntityManager em;

    public record HollyStats(long settingRows, long dropsetHidden, long basisPlate, long basisTotal,
                             long heightSaved, long weightSaved, long bodyConsented) {}

    // GET /admin/holly/stats
    @GetMapping("/stats")
    @Transactional(readOnly = true)
    public ResponseEntity<HollyStats> stats() {
        String alive = " AND s.userId IN (SELECT u.id FROM User u WHERE u.providerId NOT LIKE 'deleted-%')";
        return ResponseEntity.ok(new HollyStats(
                count("SELECT COUNT(s) FROM UserSetting s WHERE 1=1" + alive),
                count("SELECT COUNT(s) FROM UserSetting s WHERE s.dropsetHidden = true" + alive),
                count("SELECT COUNT(s) FROM UserSetting s WHERE s.weightBasis = 'PLATE'" + alive),
                count("SELECT COUNT(s) FROM UserSetting s WHERE s.weightBasis = 'TOTAL'" + alive),
                count("SELECT COUNT(s) FROM UserSetting s WHERE s.heightCm IS NOT NULL" + alive),
                count("SELECT COUNT(s) FROM UserSetting s WHERE s.weightKg IS NOT NULL" + alive),
                count("SELECT COUNT(u) FROM User u WHERE u.bodyConsentAt IS NOT NULL AND u.providerId NOT LIKE 'deleted-%'")));
    }

    private long count(String jpql) {
        return em.createQuery(jpql, Long.class).getSingleResult();
    }
}
