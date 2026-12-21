package com.holyhabit.holyhabit.controller.dto;

import com.holyhabit.holyhabit.entity.Planet;
import com.holyhabit.holyhabit.entity.Monster;
import com.holyhabit.holyhabit.entity.Stage;
import lombok.Getter;

import java.util.List;

@Getter
public class PlanetResponse {
    private final Long id;
    private final String name;
    private final String description;
    private final String imageKey;
    private final String theme;
    private final List<StageInfo> stages;

    public PlanetResponse(Planet planet, List<StageInfo> stages) {
        this.id = planet.getId();
        this.name = planet.getName();
        this.description = planet.getDescription();
        this.imageKey = planet.getImageKey();
        this.theme = planet.getTheme();
        this.stages = stages;
    }

    @Getter
    public static class StageInfo {
        private final Long id;
        private final String name;
        private final String description;
        private final int minLevel;
        private final int maxLevel;
        private final int shoeCoinCost;
        private final long requiredSteps;
        private final String imageKey;
        private final int sortOrder;
        private final String code;        // 1-1 (예전 구역이면 null)
        private final boolean unlocked;   // 앞 스테이지를 이겨서 들어갈 수 있음
        private final boolean cleared;    // 한 번이라도 이김
        private final String monsterName; // 몬스터가 없으면 null
        // 이기면 받는 것
        private final int expReward;
        private final int goldReward;
        private final int materialReward;

        public StageInfo(Stage stage, int sortOrder, Monster monster, boolean unlocked, boolean cleared) {
            this.id = stage.getId();
            this.name = stage.getName();
            this.description = stage.getDescription();
            this.minLevel = stage.getMinLevel();
            this.maxLevel = stage.getMaxLevel();
            this.shoeCoinCost = stage.getShoeCoinCost();
            this.requiredSteps = stage.getRequiredSteps();
            this.imageKey = stage.getImageKey();
            this.sortOrder = sortOrder;
            this.code = stage.getCode();
            this.unlocked = unlocked;
            this.cleared = cleared;
            this.monsterName = monster == null ? null : monster.getName();
            this.expReward = monster == null ? 0 : monster.getExpReward();
            this.goldReward = monster == null ? 0 : monster.getGoldReward();
            this.materialReward = stage.getMaterialWin() == null ? 0 : stage.getMaterialWin();
        }
    }
}