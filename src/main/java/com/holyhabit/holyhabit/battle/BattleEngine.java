package com.holyhabit.holyhabit.battle;

import com.holyhabit.holyhabit.battle.BattleState.Card;
import com.holyhabit.holyhabit.battle.BattleState.CardType;
import com.holyhabit.holyhabit.battle.BattleState.Event;
import com.holyhabit.holyhabit.battle.BattleState.EventType;
import com.holyhabit.holyhabit.battle.BattleState.Status;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

// 배틀 규칙 (DB·스프링과 상관없는 순수 계산)
//
// 1턴은 무조건 서로 공격 → 그 뒤로는 skillChance 확률로 몬스터 스킬, 늦어도 5턴 안에 한 번은 스킬
// 스킬이 예고되면 룰렛: 카드 3장 중 1장을 고를 때까지 멈춤 (Status.PICK)
//   이동 1칸 / 공격 / 더블어택(2번) / 방패(다음에 맞는 공격 한 번만 방어력만큼) / 회복
//   공격 카드(더블어택 포함)가 3장이면 고르지 않고 바로 내 스킬
// 내 공격은 멀수록 약함: 앞줄은 공격력 그대로, 뒷줄은 몬스터 방어력만큼 깎임
public class BattleEngine {

    public static final int MAX_TURNS = 50;      // 넘기면 패배
    public static final int HEAL = 30;
    public static final int PLAYER_SKILL_DAMAGE = 45; // 기본 캐릭터 (전직 캐릭터는 characters.skill_damage)
    private static final int MAX_CALM = 4;       // 스킬 없이 4턴이 지나면 다음 턴은 꼭 스킬

    // 카드 비율 (회복은 다쳤을 때만)
    private static final double W_MOVE = 50, W_ATTACK = 22, W_SHIELD = 14, W_HEAL = 14;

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
                int healed = Math.min(HEAL, s.getPlayerMaxHp() - s.getPlayerHp());
                s.setPlayerHp(s.getPlayerHp() + healed);
                events.add(event(s, EventType.HEAL, healed));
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
            if (s.getTurn() >= MAX_TURNS) {
                s.setStatus(Status.LOSE);
                return;
            }
            s.setTurn(s.getTurn() + 1);

            boolean skillTurn = s.getTurn() > 1
                    && (s.getCalm() >= MAX_CALM || random.nextDouble() < s.getSkillChance());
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
            roulette.setDangerCells(s.getDangerCells());
            roulette.setCards(s.getCards());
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
            monsterSkill(s, events);
            if (finished(s)) return;
            clearRoulette(s);
        }
    }

    private void prepareSkill(BattleState s) {
        List<MonsterSkill> usable = new ArrayList<>(s.getSkills());
        // 이미 뒷줄이면 판 뒤집기는 의미가 없어 뺌 (판 뒤집기만 있는 몬스터는 그대로)
        if (s.getRow() == s.getRows() - 1 && usable.size() > 1) usable.remove(MonsterSkill.FLIP);
        MonsterSkill skill = usable.get(random.nextInt(usable.size()));
        s.setAction(skill);
        List<int[]> cells = new ArrayList<>();
        for (int r = 0; r < s.getRows(); r++) {
            for (int c = 0; c < s.getCols(); c++) {
                if (skill.hits(s, s.getRow(), s.getCol(), r, c)) cells.add(new int[]{r, c});
            }
        }
        s.setDangerCells(cells);
    }

    // 똑같은 카드가 겹쳐 나올 수 있음
    private List<Card> deal(BattleState s) {
        double[] weights = {W_MOVE, W_ATTACK, W_SHIELD, s.getPlayerHp() < s.getPlayerMaxHp() ? W_HEAL : 0};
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
        return Math.max(1, s.getPlayerAtk() - (int) Math.round(s.getMonsterDef() * far));
    }

    private void playerAttack(BattleState s, List<Event> events) {
        int damage = attackDamage(s);
        damageMonster(s, damage);
        events.add(event(s, EventType.PLAYER_HIT, damage));
    }

    // 몬스터 기본 공격은 어느 자리든 맞음
    private void monsterAttack(BattleState s, List<Event> events) {
        hitPlayer(s, events, EventType.MONSTER_HIT, s.getMonsterAtk());
    }

    private void monsterSkill(BattleState s, List<Event> events) {
        if (s.getAction() == MonsterSkill.FLIP) {
            s.setRow(s.getRows() - 1);
            events.add(event(s, EventType.FLIP, 0));
            return;
        }
        boolean hit = s.getDangerCells().stream()
                .anyMatch(c -> c[0] == s.getRow() && c[1] == s.getCol());
        if (hit) {
            hitPlayer(s, events, EventType.SKILL, s.getSkillDamage());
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

    private void damageMonster(BattleState s, int damage) {
        s.setMonsterHp(Math.max(0, s.getMonsterHp() - damage));
        if (s.getMonsterHp() == 0) s.setStatus(Status.WIN);
    }

    private static boolean finished(BattleState s) {
        return s.getStatus() == Status.WIN || s.getStatus() == Status.LOSE;
    }

    private static void clearRoulette(BattleState s) {
        s.setAction(null);
        s.setDangerCells(new ArrayList<>());
        s.setCards(new ArrayList<>());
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
        return e;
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
