package com.holyhabit.holyhabit.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import com.holyhabit.holyhabit.entity.AdminLog;
import com.holyhabit.holyhabit.repository.AdminLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminLogService {

    private final AdminLogRepository adminLogRepository;
    private final EntityManager em;

    /** 관리자 작업 1건 기록. 바꾸는 작업과 같은 트랜잭션 → 작업이 실패하면 기록도 남지 않음 */
    @Transactional
    public void record(Long adminUserId, String action, String target, String detail, String ipAddress) {
        adminLogRepository.save(AdminLog.builder()
                .adminUserId(adminUserId)
                .action(action)
                .target(target)
                .detail(detail)
                .ipAddress(ipAddress)
                .build());
    }

    /** 작업 기록 검색 (2026-12-05). 빈 값은 조건에서 뺌. 날짜는 포함 범위 (from 0시 ~ to 다음 날 0시) */
    @Transactional(readOnly = true)
    public List<AdminLog> search(String action, String q, LocalDate from, LocalDate to, int limit) {
        int size = Math.max(1, Math.min(limit, 500));
        StringBuilder jpql = new StringBuilder("SELECT l FROM AdminLog l WHERE 1 = 1");
        Map<String, Object> params = new HashMap<>();
        if (action != null && !action.isBlank()) {
            jpql.append(" AND l.action = :action");
            params.put("action", action.trim());
        }
        if (q != null && !q.isBlank()) {
            jpql.append(" AND (l.target LIKE :q OR l.detail LIKE :q)");
            params.put("q", "%" + q.trim() + "%");
        }
        if (from != null) {
            jpql.append(" AND l.createdAt >= :from");
            params.put("from", from.atStartOfDay());
        }
        if (to != null) {
            jpql.append(" AND l.createdAt < :to");
            params.put("to", to.plusDays(1).atStartOfDay());
        }
        jpql.append(" ORDER BY l.id DESC");
        TypedQuery<AdminLog> query = em.createQuery(jpql.toString(), AdminLog.class).setMaxResults(size);
        params.forEach(query::setParameter);
        return query.getResultList();
    }

    /** 지금까지 기록된 작업 종류 (검색 칸 선택지) */
    @Transactional(readOnly = true)
    public List<String> actions() {
        return em.createQuery("SELECT DISTINCT l.action FROM AdminLog l ORDER BY l.action", String.class)
                .getResultList();
    }

    @Transactional(readOnly = true)
    public List<AdminLog> recent(int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        return adminLogRepository.findAllByOrderByIdDesc(PageRequest.of(0, size));
    }
}
