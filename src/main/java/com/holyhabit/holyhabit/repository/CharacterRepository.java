package com.holyhabit.holyhabit.repository;

import com.holyhabit.holyhabit.entity.GameCharacter;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CharacterRepository extends JpaRepository<GameCharacter, Long> {
    // 기본 캐릭터만 (뽑기·배틀 드롭·시작 캐릭터)
    List<GameCharacter> findAllByBaseCharacterIdIsNullOrderByIdAsc();

    // 이 캐릭터가 전직할 수 있는 모습들
    List<GameCharacter> findAllByBaseCharacterIdOrderByIdAsc(Long baseCharacterId);
}
