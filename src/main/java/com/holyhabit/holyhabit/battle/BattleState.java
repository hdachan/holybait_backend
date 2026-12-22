package com.holyhabit.holyhabit.battle;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

// 진행 중인 배틀 한 판의 상태 (battles.state_json 에 그대로 저장 → 앱이 꺼져도 이어하기)
// 줄(row)은 0 = 앞줄(몬스터 바로 앞), rows - 1 = 뒷줄
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class BattleState {

    public enum Status { PICK, WIN, LOSE }            // PICK = 카드 고르기를 기다리는 중
    public enum CardType { MOVE, ATTACK, DOUBLE, SHIELD, HEAL }
    public enum EventType {
        PLAYER_HIT,   // 내 공격
        MONSTER_HIT,  // 몬스터 기본 공격
        ROULETTE,     // 몬스터 스킬 예고 + 카드 3장
        HOLY_SKILL,   // 공격 카드 3장 → 내 스킬 (카드는 고르지 않음)
        MOVE, SHIELD, HEAL,
        SKILL,        // 몬스터 스킬 (damage 0 이고 dodged 면 피함)
        FLIP          // 판 뒤집기 → 뒷줄로
    }

    // 맵
    private int rows = 3;
    private int cols = 3;
    private int row;
    private int col;

    // 나
    private int playerHp;
    private int playerMaxHp;
    private int playerAtk;
    private int playerDef;
    private double doubleChance;
    private int playerSkillDamage = com.holyhabit.holyhabit.entity.GameRule.PLAYER_SKILL.get(); // 공격 카드 3장 스킬
    private boolean guard;                            // 방패 드는 중 (다음에 맞는 공격 한 번)

    // 몬스터
    private int monsterHp;
    private int monsterMaxHp;
    private int monsterAtk;
    private int monsterDef;
    private int skillDamage;
    private double skillChance;
    private List<MonsterSkill> skills = new ArrayList<>();

    // 진행
    private int turn;
    private int calm;                                 // 스킬 없이 지나간 턴 수
    private Status status = Status.PICK;
    private MonsterSkill action;                      // 이번 턴에 예고된 스킬 (PICK 일 때)
    private List<int[]> dangerCells = new ArrayList<>();
    private List<Card> cards = new ArrayList<>();

    // 마지막으로 고른 룰렛 턴과 그 결과 — 응답만 유실됐을 때 같은 결과를 다시 주기 위함
    private int lastPickTurn;
    private List<Event> lastEvents = new ArrayList<>();

    @Data
    @NoArgsConstructor
    public static class Card {
        private CardType type;
        private Integer row;                          // MOVE 일 때 도착 칸
        private Integer col;

        public Card(CardType type, Integer row, Integer col) {
            this.type = type;
            this.row = row;
            this.col = col;
        }
    }

    // 앱이 순서대로 보여 주는 장면 하나 (체력·자리는 그 장면이 끝난 뒤 값)
    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Event {
        private EventType type;
        private int turn;
        private int damage;                           // 데미지 또는 회복량
        private int blocked;                          // 방패로 막은 양
        private boolean dodged;                       // 스킬을 피함
        private int playerHp;
        private int monsterHp;
        private int row;
        private int col;
        private boolean guard;
        private MonsterSkill action;                  // ROULETTE
        private List<int[]> dangerCells;              // ROULETTE
        private List<Card> cards;                     // ROULETTE
    }
}
