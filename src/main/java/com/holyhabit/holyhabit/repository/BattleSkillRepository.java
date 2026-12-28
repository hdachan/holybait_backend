package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.BattleSkill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BattleSkillRepository extends JpaRepository<BattleSkill, Long> {

    List<BattleSkill> findAllByMonsterIdIsNull();

    List<BattleSkill> findAllByMonsterId(Long monsterId);

    List<BattleSkill> findAllByMonsterIdIsNotNull();

    long countByMonsterIdIsNull();
}
