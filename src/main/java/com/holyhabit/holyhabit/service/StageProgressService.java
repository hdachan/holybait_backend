package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.entity.PlanetStage;
import com.holyhabit.holyhabit.entity.Stage;
import com.holyhabit.holyhabit.entity.StageClear;
import com.holyhabit.holyhabit.repository.PlanetStageRepository;
import com.holyhabit.holyhabit.repository.StageClearRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

// 스테이지 열기: 공개 행성의 스테이지를 한 줄로 세우고, 앞 스테이지를 이기면 다음이 열림
// (행성의 마지막 스테이지를 이기면 다음 행성의 첫 스테이지가 열림)
@Service
@RequiredArgsConstructor
public class StageProgressService {

    private final PlanetStageRepository planetStageRepository;
    private final StageClearRepository stageClearRepository;

    public record Progress(List<PlanetStage> route, Set<Long> cleared, Set<Long> open) {}

    @Transactional(readOnly = true)
    public Progress progress(Long userId) {
        List<PlanetStage> route = planetStageRepository.findRoute();
        Set<Long> cleared = stageClearRepository.findStageIdsByUserId(userId);
        return new Progress(route, cleared,
                openStages(route.stream().map(ps -> ps.getStage().getId()).toList(), cleared));
    }

    // 첫 스테이지 + 이긴 스테이지 + 이긴 스테이지의 바로 다음
    static Set<Long> openStages(List<Long> route, Set<Long> cleared) {
        Set<Long> open = new HashSet<>();
        for (int i = 0; i < route.size(); i++) {
            if (i == 0 || cleared.contains(route.get(i)) || cleared.contains(route.get(i - 1))) {
                open.add(route.get(i));
            }
        }
        return open;
    }

    // 이긴 기록. 처음 이긴 것이고 새로 열린 스테이지가 있으면 그 스테이지, 아니면 null
    @Transactional
    public Stage recordWin(Long userId, Long stageId) {
        Progress before = progress(userId);
        if (before.cleared().contains(stageId)) return null;
        stageClearRepository.save(new StageClear(userId, stageId));

        for (int i = 0; i + 1 < before.route().size(); i++) {
            if (before.route().get(i).getStage().getId().equals(stageId)) {
                Stage next = before.route().get(i + 1).getStage();
                return before.open().contains(next.getId()) ? null : next;
            }
        }
        return null;
    }
}
