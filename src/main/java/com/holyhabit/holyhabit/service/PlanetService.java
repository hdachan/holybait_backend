package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.PlanetResponse;
import com.holyhabit.holyhabit.entity.Monster;
import com.holyhabit.holyhabit.repository.MonsterRepository;
import com.holyhabit.holyhabit.repository.PlanetRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlanetService {

    private final PlanetRepository planetRepository;
    private final MonsterRepository monsterRepository;
    private final StageProgressService stageProgressService;

    @Transactional(readOnly = true)
    public List<PlanetResponse> getPlanets(Long userId) {
        var progress = stageProgressService.progress(userId);
        List<Long> stageIds = progress.route().stream().map(ps -> ps.getStage().getId()).toList();
        // 스테이지에 몬스터가 여럿이면 첫 번째를 대표로 표시
        Map<Long, Monster> monsters = monsterRepository.findAllByStageIdInOrderByIdAsc(stageIds).stream()
                .collect(Collectors.toMap(m -> m.getStage().getId(), m -> m, (a, b) -> a));

        return planetRepository.findAllByIsActiveTrueOrderByIdAsc().stream()
                .map(p -> new PlanetResponse(p, progress.route().stream()
                        .filter(ps -> ps.getPlanet().getId().equals(p.getId()))
                        .map(ps -> new PlanetResponse.StageInfo(ps.getStage(), ps.getSortOrder(),
                                monsters.get(ps.getStage().getId()),
                                progress.open().contains(ps.getStage().getId()),
                                progress.cleared().contains(ps.getStage().getId())))
                        .toList()))
                .toList();
    }
}
