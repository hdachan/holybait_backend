package com.holyhabit.holyhabit.battle;

import com.holyhabit.holyhabit.battle.BattleState.Card;
import com.holyhabit.holyhabit.battle.BattleState.Effect;
import com.holyhabit.holyhabit.battle.BattleState.EffectView;
import com.holyhabit.holyhabit.battle.BattleState.CardType;
import com.holyhabit.holyhabit.battle.BattleState.Event;
import com.holyhabit.holyhabit.battle.BattleState.EventType;
import com.holyhabit.holyhabit.battle.BattleState.Status;

import com.holyhabit.holyhabit.entity.GameRule;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

// 배틀 규칙 (DB·스프링과 상관없는 순수 계산)
//
// 1턴은 무조건 서로 공격 → 그 뒤로는 skillChance 확률로 몬스터 스킬, 늦어도 5턴 안에 한 번은 스킬
// 스킬이 터지면 그 몬스터의 스킬 목록(SkillDef) 중 비율대로 하나 → 모양대로 불 칸
// 스킬이 예고되면 룰렛: 카드 3장 중 1장을 고를 때까지 멈춤 (Status.PICK)
//   이동 1칸 / 공격 / 더블어택(2번) / 방패(다음에 맞는 공격 한 번만 방어력만큼) / 회복
//   공격 카드(더블어택 포함)가 3장이면 고르지 않고 바로 내 스킬
// 내 공격은 멀수록 약함: 앞줄은 공격력 그대로, 뒷줄은 몬스터 방어력만큼 깎임
// 효과 (2026-12-24): 독(홀리, 턴 시작마다 데미지, 회복 카드로 풀림) / 가시갑옷·단단해지기·공격력 강화(몬스터)
//   같은 효과를 또 받으면 남은 턴만 처음부터 (세기는 새 값, 겹치지 않음). 독 장판은 그 칸에 서 있으면 독
public class BattleEngine {

    // 카드 비율·회복량·최대 턴 같은 숫자는 GameRule (관리자 사이트 "게임 규칙")

    // {줄 변화, 칸 변화}, 나올 비율 (앞으로 가는 쪽이 잘 나옴)
    private static final int[][] DIRS = {
            {-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
    private static final double[] DIR_WEIGHTS = {3, .5, 1.5, 1.5, 2, 2, 1, 1};

    private final RandomGenerator random;

    public BattleEngine(RandomGenerator random) {
        this.random = random;
    }

    // 배틀 시작 → 첫 룰렛(또는 끝)까지
    public List<Event> start(BattleState s) {
        s.setRow(s.getRows() - 1);
        s.setCol(s.getCols() / 2);
        List<Event> events = new ArrayList<>();
        advance(s, events);
        return events;
    }

    // 카드 고르기 → 다음 룰렛(또는 끝)까지
    public List<Event> pick(BattleState s, int cardIndex) {
        if (s.getStatus() != Status.PICK || cardIndex < 0 || cardIndex >= s.getCards().size()) {
            throw new IllegalArgumentException("고를 수 없는 카드입니다.");
        }
        List<Event> events = new ArrayList<>();
        s.setLastPickTurn(s.getTurn());
        Card card = s.getCards().get(cardIndex);

        int attacks = 0;
        switch (card.getType()) {
            case MOVE -> {
                s.setRow(card.getRow());
                s.setCol(card.getCol());
                events.add(event(s, EventType.MOVE, 0));
            }
            case SHIELD -> {
                s.setGuard(true);
                events.add(event(s, EventType.SHIELD, 0));
            }
            case HEAL -> {
                int healed = Math.min(GameRule.HEAL_AMOUNT.get(), s.getPlayerMaxHp() - s.getPlayerHp());
                s.setPlayerHp(s.getPlayerHp() + healed);
                boolean cured = s.getEffects().removeIf(x -> SkillDef.POISON.equals(x.getType()));
                Event heal = event(s, EventType.HEAL, healed);
                heal.setCured(cured);
                events.add(heal);
            }
            case ATTACK -> attacks = 1;
            case DOUBLE -> attacks = 2;
        }
        for (int i = 0; i < attacks && s.getMonsterHp() > 0; i++) playerAttack(s, events);
        if (!finished(s)) {
            monsterSkill(s, events);
            if (!finished(s)) advance(s, events);
        }
        s.setLastEvents(events);
        return events;
    }

    // 룰렛이 나오거나 누가 쓰러질 때까지 진행
    private void advance(BattleState s, List<Event> events) {
        clearRoulette(s);
        while (true) {
            if (s.getTurn() >= GameRule.MAX_TURNS.get()) {
                s.setStatus(Status.LOSE);
                return;
            }
            s.setTurn(s.getTurn() + 1);
            startOfTurn(s, events);
            if (finished(s)) return;

            boolean skillTurn = s.getTurn() > 1
                    && (s.getCalm() >= GameRule.SKILL_WITHIN.get() - 1 || random.nextDouble() < s.getSkillChance());
            s.setCalm(skillTurn ? 0 : s.getCalm() + 1);

            if (!skillTurn) {
                playerAttack(s, events);
                if (finished(s)) return;
                monsterAttack(s, events);
                if (finished(s)) return;
                continue;
            }

            prepareSkill(s);
            s.setCards(deal(s));
            Event roulette = event(s, EventType.ROULETTE, 0);
            roulette.setAction(s.getAction());
            roulette.setActionName(s.getActionName());
            roulette.setDangerCells(s.getDangerCells());
            roulette.setCards(s.getCards());
            roulette.setEffect(s.getActionEffect());
            events.add(roulette);

            boolean allAttack = s.getCards().stream().allMatch(
                    c -> c.getType() == CardType.ATTACK || c.getType() == CardType.DOUBLE);
            if (!allAttack) {
                s.setStatus(Status.PICK);
                return;
            }
            damageMonster(s, s.getPlayerSkillDamage());
            events.add(event(s, EventType.HOLY_SKILL, s.getPlayerSkillDamage()));
            if (finished(s)) return;
            thorns(s, events, s.getPlayerSkillDamage());
            if (finished(s)) return;
            monsterSkill(s, events);
            if (finished(s)) return;
            clearRoulette(s);
        }
    }

    // 쓸 수 있는 스킬 중 비율(weight)대로 하나
    private void prepareSkill(BattleState s) {
        List<SkillDef> usable = new ArrayList<>(s.getSkillDefs());
        if (usable.isEmpty()) { // 예전 배틀 (스킬 이름 목록만 저장됨)
            for (MonsterSkill k : s.getSkills()) usable.add(SkillDef.fromLegacy(k));
        }
        usable.removeIf(d -> d.getWeight() <= 0 && (d.getRowWeights() == null || d.getRowWeights().stream().allMatch(w -> w == null || w <= 0)));
        if (usable.isEmpty()) usable = SkillDef.builtins();
        // 이미 뒷줄이면 판 뒤집기는 의미가 없어 뺌 (판 뒤집기만 있는 몬스터는 그대로)
        if (s.getRow() == s.getRows() - 1 && usable.stream().anyMatch(d -> !d.isFlipSkill())) {
            usable.removeIf(SkillDef::isFlipSkill);
        }
        // 내가 서 있는 줄의 비율로 고름 (이 줄에서 모두 0이면 전체 비율로)
        double[] weights = usable.stream().mapToDouble(d -> d.weightAt(s.getRow(), s.getRows())).toArray();
        if (java.util.Arrays.stream(weights).sum() <= 0) weights = usable.stream().mapToDouble(d -> Math.max(d.getWeight(), 0)).toArray();
        if (java.util.Arrays.stream(weights).sum() <= 0) java.util.Arrays.fill(weights, 1);
        SkillDef skill = usable.get(weighted(weights));
        s.setAction(skill.getKind() == null ? SkillDef.AREA : skill.getKind());
        s.setActionName(skill.getName());
        s.setActionEffect(skill.getEffect());
        s.setActionTurns(skill.getEffectTurns());
        s.setActionPower(skill.getEffectPower());
        s.setActionZoneTurns(skill.getZoneTurns());
        s.setDangerCells(skill.hitCells(s.getRows(), s.getCols(), s.getRow(), s.getCol()));
    }

    // 똑같은 카드가 겹쳐 나올 수 있음
    private List<Card> deal(BattleState s) {
        double[] weights = {GameRule.CARD_MOVE.get(), GameRule.CARD_ATTACK.get(), GameRule.CARD_SHIELD.get(),
                s.getPlayerHp() < s.getPlayerMaxHp() ? GameRule.CARD_HEAL.get() : 0};
        List<Card> cards = new ArrayList<>();
        while (cards.size() < 3) {
            switch (weighted(weights)) {
                case 0 -> cards.add(moveCard(s));
                case 1 -> cards.add(new Card(random.nextDouble() < s.getDoubleChance()
                        ? CardType.DOUBLE : CardType.ATTACK, null, null));
                case 2 -> cards.add(new Card(CardType.SHIELD, null, null));
                default -> cards.add(new Card(CardType.HEAL, null, null));
            }
        }
        return cards;
    }

    private Card moveCard(BattleState s) {
        double[] weights = new double[DIRS.length];
        for (int i = 0; i < DIRS.length; i++) {
            int r = s.getRow() + DIRS[i][0], c = s.getCol() + DIRS[i][1];
            if (r >= 0 && r < s.getRows() && c >= 0 && c < s.getCols()) weights[i] = DIR_WEIGHTS[i];
        }
        int[] d = DIRS[weighted(weights)];
        return new Card(CardType.MOVE, s.getRow() + d[0], s.getCol() + d[1]);
    }

    // 지금 줄에서 내 공격 한 번의 데미지
    public static int attackDamage(BattleState s) {
        double far = s.getRows() <= 1 ? 0 : (double) s.getRow() / (s.getRows() - 1);
        return Math.max(1, s.getPlayerAtk() - (int) Math.round(s.getMonsterDef() * far) - power(s, SkillDef.ARMOR));
    }

    private void playerAttack(BattleState s, List<Event> events) {
        int damage = attackDamage(s);
        damageMonster(s, damage);
        events.add(event(s, EventType.PLAYER_HIT, damage));
        if (!finished(s)) thorns(s, events, damage);
    }

    // 몬스터 기본 공격은 어느 자리든 맞음
    private void monsterAttack(BattleState s, List<Event> events) {
        hitPlayer(s, events, EventType.MONSTER_HIT, s.getMonsterAtk() + power(s, SkillDef.POWER));
    }

    private void monsterSkill(BattleState s, List<Event> events) {
        String action = s.getAction() == null ? SkillDef.AREA : s.getAction();
        switch (action) {
            case SkillDef.FLIP -> {
                s.setRow(s.getRows() - 1);
                events.add(event(s, EventType.FLIP, 0));
                return;
            }
            case SkillDef.BUFF -> {
                if (s.getActionEffect() != null) addEffect(s, s.getActionEffect(), s.getActionPower(), s.getActionTurns());
                Event e = event(s, EventType.BUFF, s.getActionPower());
                e.setEffect(s.getActionEffect());
                events.add(e);
                return;
            }
            case SkillDef.POISON -> {
                poison(s, events, s.getActionPower(), s.getActionTurns());
                return;
            }
            case SkillDef.ZONE -> {
                s.setZoneCells(new ArrayList<>(s.getDangerCells()));
                s.setZoneUntil(s.getTurn() + Math.max(1, s.getActionZoneTurns()));
                s.setZonePower(s.getActionPower());
                s.setZonePoisonTurns(Math.max(1, s.getActionTurns()));
                events.add(event(s, EventType.ZONE, 0));
                return;
            }
            default -> { }
        }
        boolean hit = s.getDangerCells().stream()
                .anyMatch(c -> c[0] == s.getRow() && c[1] == s.getCol());
        if (hit) {
            hitPlayer(s, events, EventType.SKILL, s.getSkillDamage() + power(s, SkillDef.POWER));
            if (!finished(s) && SkillDef.POISON.equals(s.getActionEffect())) poison(s, events, s.getActionPower(), s.getActionTurns());
        } else {
            Event e = event(s, EventType.SKILL, 0);
            e.setDodged(true);
            events.add(e);
        }
    }

    private void hitPlayer(BattleState s, List<Event> events, EventType type, int power) {
        int damage = Math.max(0, power - (s.isGuard() ? s.getPlayerDef() : 0));
        s.setGuard(false);
        s.setPlayerHp(Math.max(0, s.getPlayerHp() - damage));
        if (s.getPlayerHp() == 0) s.setStatus(Status.LOSE);
        Event e = event(s, type, damage);
        e.setBlocked(power - damage);
        events.add(e);
    }

    // 턴 시작: 끝난 효과 정리 → 독 장판 위면 독 → 독 데미지
    private void startOfTurn(BattleState s, List<Event> events) {
        int t = s.getTurn();
        s.getEffects().removeIf(x -> x.getUntil() < t);
        if (!s.getZoneCells().isEmpty() && s.getZoneUntil() < t) s.setZoneCells(new ArrayList<>());
        if (!s.getZoneCells().isEmpty() && s.getZoneCells().stream().anyMatch(c -> c[0] == s.getRow() && c[1] == s.getCol())) {
            poison(s, events, s.getZonePower(), s.getZonePoisonTurns());
        }
        for (Effect x : s.getEffects()) {
            if (!SkillDef.POISON.equals(x.getType()) || !(x.getStart() < t && t <= x.getUntil())) continue;
            int damage = Math.max(1, x.getPower());
            s.setPlayerHp(Math.max(0, s.getPlayerHp() - damage));
            if (s.getPlayerHp() == 0) s.setStatus(Status.LOSE);
            events.add(event(s, EventType.POISON_TICK, damage));
            return;
        }
    }

    private void poison(BattleState s, List<Event> events, int power, int turns) {
        addEffect(s, SkillDef.POISON, Math.max(1, power), Math.max(1, turns));
        Event e = event(s, EventType.POISONED, Math.max(1, power));
        e.setEffect(SkillDef.POISON);
        events.add(e);
    }

    // 같은 효과가 이미 있으면 남은 턴만 처음부터 (독이 이어지게 시작 턴은 그대로)
    static void addEffect(BattleState s, String type, int power, int turns) {
        int until = s.getTurn() + Math.max(1, turns);
        for (Effect x : s.getEffects()) {
            if (type.equals(x.getType()) && x.getUntil() >= s.getTurn()) {
                x.setUntil(until);
                x.setPower(power);
                return;
            }
        }
        s.getEffects().removeIf(x -> type.equals(x.getType()));
        s.getEffects().add(new Effect(type, power, s.getTurn(), until));
    }

    // 지금 턴에 걸려 있는 효과의 세기 (없으면 0)
    static int power(BattleState s, String type) {
        int t = s.getTurn();
        for (Effect x : s.getEffects()) {
            if (type.equals(x.getType()) && x.getStart() < t && t <= x.getUntil()) return x.getPower();
        }
        return 0;
    }

    // 가시갑옷: 홀리가 준 데미지의 % 를 돌려받음
    private void thorns(BattleState s, List<Event> events, int dealt) {
        int pct = power(s, SkillDef.THORNS);
        if (pct <= 0 || dealt <= 0) return;
        int back = Math.max(1, (int) Math.round(dealt * pct / 100.0));
        s.setPlayerHp(Math.max(0, s.getPlayerHp() - back));
        if (s.getPlayerHp() == 0) s.setStatus(Status.LOSE);
        events.add(event(s, EventType.THORNS, back));
    }

    private void damageMonster(BattleState s, int damage) {
        s.setMonsterHp(Math.max(0, s.getMonsterHp() - damage));
        if (s.getMonsterHp() == 0) s.setStatus(Status.WIN);
    }

    private static boolean finished(BattleState s) {
        return s.getStatus() == Status.WIN || s.getStatus() == Status.LOSE;
    }

    private static void clearRoulette(BattleState s) {
        s.setAction(null);
        s.setActionName(null);
        s.setDangerCells(new ArrayList<>());
        s.setCards(new ArrayList<>());
        s.setActionEffect(null);
        s.setActionTurns(0);
        s.setActionPower(0);
        s.setActionZoneTurns(0);
    }

    private static Event event(BattleState s, EventType type, int damage) {
        Event e = new Event();
        e.setType(type);
        e.setTurn(s.getTurn());
        e.setDamage(damage);
        e.setPlayerHp(s.getPlayerHp());
        e.setMonsterHp(s.getMonsterHp());
        e.setRow(s.getRow());
        e.setCol(s.getCol());
        e.setGuard(s.isGuard());
        e.setEffects(effectViews(s));
        e.setZoneCells(zoneNow(s));
        return e;
    }

    // 화면 표시용: 걸려 있는 효과와 남은 턴 (독 = 앞으로 남은 데미지 횟수, 버프 = 이번 턴 포함 남은 턴)
    public static List<EffectView> effectViews(BattleState s) {
        List<EffectView> views = new ArrayList<>();
        int t = s.getTurn();
        for (Effect x : s.getEffects()) {
            if (x.getUntil() < t) continue;
            int left = SkillDef.POISON.equals(x.getType()) ? x.getUntil() - t : x.getUntil() - t + (t > x.getStart() ? 1 : 0);
            if (left > 0) views.add(new EffectView(x.getType(), x.getPower(), left));
        }
        return views;
    }

    // 남아 있는 독 장판 칸
    public static List<int[]> zoneNow(BattleState s) {
        return s.getZoneUntil() >= s.getTurn() ? new ArrayList<>(s.getZoneCells()) : new ArrayList<>();
    }

    private int weighted(double[] weights) {
        double sum = 0;
        for (double w : weights) sum += w;
        double x = random.nextDouble() * sum;
        int last = 0;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] <= 0) continue;
            last = i;
            x -= weights[i];
            if (x < 0) return i;
        }
        return last;
    }
}
