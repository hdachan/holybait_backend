package com.holyhabit.holyhabit.controller.dto;

import com.holyhabit.holyhabit.battle.BattleState;
import com.holyhabit.holyhabit.entity.Battle;
import com.holyhabit.holyhabit.entity.Monster;
import lombok.Getter;

import java.util.List;

// 배틀 시작 · 카드 고르기 · 이어하기 공통 응답
// 앱은 events 를 순서대로 보여 준 뒤, status 가 PICK 이면 cards 를 고르게 함
// (row·col·체력은 events 를 다 보여 준 뒤의 값 — events 가 비어 있으면 바로 이 상태로 시작)
@Getter
public class BattleResponse {

    private final Long battleId;
    private final String status;              // PICK / WIN / LOSE

    private final String monsterName;
    private final int monsterLevel;
    private final int monsterMaxHp;
    private final int monsterAtk;
    private final int monsterDef;
    private final int monsterSkillDamage;
    private final String monsterImageKey;
    private final String monsterAttackEffect; // 몬스터 공격 이펙트 (null = 앱 기본)
    private final String playerAttackEffect;  // 내 공격 이펙트 = 가방에서 착용한 것 (null = 앱 기본)

    private final int playerMaxHp;
    private final int playerAtk;
    private final int playerDef;

    // 맵 (줄 0 = 앞줄)
    private final int rows;
    private final int cols;

    // 지금 상태
    private final int turn;
    private final int row;
    private final int col;
    private final int playerHp;
    private final int monsterHp;
    private final boolean guard;
    private final String action;              // 예고된 스킬 (PICK 일 때): FLIP / AREA / BUFF / POISON / ZONE
    private final String actionName;          // 스킬 이름
    private final List<int[]> dangerCells;
    private final List<BattleState.Card> cards;
    private final String actionEffect;        // 예고된 스킬의 효과 (POISON / THORNS / ARMOR / POWER, 없으면 null)
    private final int actionPower;
    private final int actionTurns;
    private final List<BattleState.EffectView> effects; // 지금 걸려 있는 효과
    private final List<int[]> zoneCells;      // 지금 남아 있는 독 장판

    private final List<BattleState.Event> events;

    public BattleResponse(Battle battle, BattleState s, List<BattleState.Event> events,
                          String playerAttackEffect) {
        Monster monster = battle.getMonster();
        this.battleId = battle.getId();
        this.status = s.getStatus().name();
        this.monsterName = monster.getName();
        this.monsterLevel = monster.getLevel();
        this.monsterImageKey = monster.getImageKey();
        this.monsterAttackEffect = monster.getAttackEffect();
        this.playerAttackEffect = playerAttackEffect;
        this.monsterMaxHp = s.getMonsterMaxHp();
        this.monsterAtk = s.getMonsterAtk();
        this.monsterDef = s.getMonsterDef();
        this.monsterSkillDamage = s.getSkillDamage();
        this.playerMaxHp = s.getPlayerMaxHp();
        this.playerAtk = s.getPlayerAtk();
        this.playerDef = s.getPlayerDef();
        this.rows = s.getRows();
        this.cols = s.getCols();
        this.turn = s.getTurn();
        this.row = s.getRow();
        this.col = s.getCol();
        this.playerHp = s.getPlayerHp();
        this.monsterHp = s.getMonsterHp();
        this.guard = s.isGuard();
        this.action = s.getAction();
        this.actionName = s.getActionName();
        this.dangerCells = s.getDangerCells();
        this.cards = s.getCards();
        this.actionEffect = s.getActionEffect();
        this.actionPower = s.getActionPower();
        this.actionTurns = s.getActionTurns();
        this.effects = com.holyhabit.holyhabit.battle.BattleEngine.effectViews(s);
        this.zoneCells = com.holyhabit.holyhabit.battle.BattleEngine.zoneNow(s);
        this.events = events;
    }
}
