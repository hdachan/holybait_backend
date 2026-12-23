package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.CharacterStat;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 관리자 캐릭터 화면: 이 캐릭터를 가진 사람과 능력치 (2026-12-22, 보기 전용)
 * 레벨업 기록(growth_log)은 2026-12-21 새 규칙 이후 레벨업만 있고, 다시 돌리기를 하면 바뀐 값으로 남음
 * 데이터가 지워진 탈퇴 유저는 뺌. 레벨 높은 순, 최대 500개
 */
@Service
@RequiredArgsConstructor
public class AdminCharacterOwnerService {

    private final EntityManager em;

    public record Gain(int level, int atk, int def, int hp) {}

    public record Owner(Long statId, Long userId, String nickname, String userStatus, boolean active,
                        int level, int exp, int atk, int def, int maxHp,
                        int baseAtk, int baseDef, int baseHp, List<Gain> gains) {}

    @Transactional(readOnly = true)
    public List<Owner> owners(Long characterId) {
        return em.createQuery("SELECT s FROM CharacterStat s JOIN FETCH s.user u JOIN FETCH s.character c " +
                        "WHERE c.id = :id AND (u.providerId IS NULL OR u.providerId NOT LIKE 'deleted-%') " +
                        "ORDER BY s.level DESC, s.exp DESC, s.id", CharacterStat.class)
                .setParameter("id", characterId).setMaxResults(500).getResultList().stream()
                .map(s -> new Owner(s.getId(), s.getUser().getId(), s.getUser().getNickname(),
                        s.getUser().getStatus().name(), s.isActive(),
                        s.getLevel(), s.getExp(), s.getAtk(), s.getDef(), s.getMaxHp(),
                        s.getCharacter().getBaseAtk(), s.getCharacter().getBaseDef(), s.getCharacter().getBaseHp(),
                        s.getGains().stream().map(g -> new Gain(g[0], g[1], g[2], g[3])).toList()))
                .toList();
    }
}
