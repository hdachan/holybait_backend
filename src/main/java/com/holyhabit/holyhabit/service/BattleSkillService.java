package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.battle.SkillDef;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.SkillDto;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.SkillRequest;
import com.holyhabit.holyhabit.entity.BattleSkill;
import com.holyhabit.holyhabit.repository.BattleSkillRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

// 몬스터 스킬 (모양·비율은 관리자에서)
// 1) 몬스터 전용 스킬(battle_skills.monster_id)이 있으면 그것만 씀
// 2) 없으면 기본 스킬(monster_id NULL). monsters.skills = "스킬번호:비율,..." 로 고를 수도 있음 (비우면 숨기지 않은 기본 스킬 전부)
@Slf4j
@Service
@RequiredArgsConstructor
public class BattleSkillService {

    private final BattleSkillRepository repository;
    private final AdminLogService adminLogService;

    // 표가 비어 있으면 예전 4개를 넣음 (새 DB도 이걸로 시작)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void ensureDefaults() {
        // 예전 값(기준 칸에서의 차이, 내 자리 기준)은 3×3 판 칸 번호로 바꿈 (관리자에서 판에 바로 그리도록)
        for (BattleSkill s : repository.findAll()) {
            if (s.getGridSize() != null) continue;
            SkillDef f = SkillDef.toGrid3(s.toDef(s.getWeight()));
            s.adminUpdate(s.getName(), s.getKind(), f.getAnchor(), f.isFlipSkill() ? null : SkillDef.formatCells(f.getCells()),
                    3, s.getWeight(), s.getRowWeights(), s.getSortOrder(), s.getHidden(),
                    s.getEffect(), s.getEffectTurns(), s.getEffectPower(), s.getZoneTurns());
            log.info("스킬 {} 을(를) 3×3 칸 번호로 바꿨어요", s.getId());
        }
        if (repository.countByMonsterIdIsNull() == 0) {
            int order = 1;
            for (SkillDef d : SkillDef.defaults()) {
                repository.save(BattleSkill.builder().code(d.getCode()).name(d.getName()).kind(d.getKind())
                        .anchor(d.getAnchor()).cells(d.isFlipSkill() ? null : SkillDef.formatCells(d.getCells()))
                        .gridSize(3).weight(1.0).sortOrder(order++).build());
            }
            log.info("몬스터 스킬 기본 4개를 넣었어요");
        }
        // 4×4·5×5 칸 공격이 하나도 없으면 기본 3개씩 (판 뒤집기는 크기 상관없어서 하나면 됨)
        List<BattleSkill> library = repository.findAllByMonsterIdIsNull();
        int order = library.stream().mapToInt(BattleSkill::getSortOrder).max().orElse(0) + 1;
        for (int n = 4; n <= 5; n++) {
            final int size = n;
            if (library.stream().anyMatch(x -> SkillDef.AREA.equals(x.getKind()) && size(x) == size)) continue;
            for (SkillDef d : SkillDef.areaDefaults(n)) {
                repository.save(BattleSkill.builder().name(d.getName()).kind(d.getKind()).anchor(d.getAnchor())
                        .cells(SkillDef.formatCells(d.getCells())).gridSize(n).weight(1.0).sortOrder(order++).build());
            }
            log.info("{}×{} 기본 스킬 3개를 넣었어요", n, n);
        }
        // 3×3·4×4·5×5 모양 모음: 같은 크기·같은 모양이 없을 때만 넣음. 비율 0 = 지금 배틀은 그대로 (몬스터로 불러오면 비율 1)
        library = repository.findAllByMonsterIdIsNull();
        int added = 0;
        for (int n = 3; n <= 5; n++) {
            final int size = n;
            java.util.Set<String> have = new java.util.HashSet<>();
            for (BattleSkill x : library) {
                if (SkillDef.AREA.equals(x.getKind()) && size(x) == size) have.add(SkillDef.shapeKey(SkillDef.parseCells(x.getCells())));
            }
            for (Map.Entry<String, List<int[]>> p : SkillDef.patterns(n).entrySet()) {
                if (!have.add(SkillDef.shapeKey(p.getValue()))) continue;
                repository.save(BattleSkill.builder().name(p.getKey()).kind(SkillDef.AREA).anchor(SkillDef.MAP)
                        .cells(SkillDef.formatCells(p.getValue())).gridSize(n).weight((double) java.util.Arrays.stream(rowsByFire(p.getValue(), n).split(",")).mapToInt(Integer::parseInt).max().orElse(0))
                        .rowWeights(rowsByFire(p.getValue(), n)).sortOrder(order++).build());
                added++;
            }
        }
        if (added > 0) log.info("스킬 모음에 모양 {}개를 넣었어요", added);
        // 임시 비율 (2026-12-24 사용자 요청): 비율 0·줄마다 비율 없음인 모음 칸 공격(= 위에서 넣은 모양) → 줄마다 불 칸 수
        //   관리자 창에서 저장한 스킬은 줄마다 비율이 생겨서 다시 안 바뀜
        int temp = 0;
        for (BattleSkill x : repository.findAllByMonsterIdIsNull()) {
            if (!SkillDef.AREA.equals(x.getKind()) || x.getWeight() > 0 || x.getRowWeights() != null) continue;
            int n = size(x);
            String rw = rowsByFire(SkillDef.parseCells(x.getCells()), n);
            double max = java.util.Arrays.stream(rw.split(",")).mapToDouble(Double::parseDouble).max().orElse(0);
            x.adminUpdate(x.getName(), x.getKind(), x.getAnchor(), x.getCells(), x.getGridSize(), max, rw, x.getSortOrder(), x.getHidden(),
                    x.getEffect(), x.getEffectTurns(), x.getEffectPower(), x.getZoneTurns());
            temp++;
        }
        if (temp > 0) log.info("모양 {}개에 임시 비율(줄마다 불 칸 수)을 넣었어요", temp);
        // 새 효과 스킬 예시 (2026-12-24): 모음에 효과 스킬이 하나도 없을 때만. 몬스터 [스킬]에서 불러와 씀
        boolean haveEffect = repository.findAllByMonsterIdIsNull().stream()
                .anyMatch(x -> x.getEffect() != null || !List.of(SkillDef.AREA, SkillDef.FLIP).contains(x.getKind()));
        if (!haveEffect) {
            int eo = 900;
            repository.save(effectSkill("독 던지기", SkillDef.POISON, SkillDef.POISON, 3, 2, null, null, eo++));
            repository.save(effectSkill("가시갑옷", SkillDef.BUFF, SkillDef.THORNS, 30, 2, null, null, eo++));
            repository.save(effectSkill("단단해지기", SkillDef.BUFF, SkillDef.ARMOR, 5, 2, null, null, eo++));
            repository.save(effectSkill("공격력 강화", SkillDef.BUFF, SkillDef.POWER, 5, 2, null, null, eo++));
            repository.save(effectSkill("독 장판 (가운데 십자)", SkillDef.ZONE, SkillDef.POISON, 3, 2, "0,1;1,0;1,1;1,2;2,1", 3, eo++));
            repository.save(effectSkill("독 불 (앞줄, 맞으면 독)", SkillDef.AREA, SkillDef.POISON, 3, 2, "0,0;0,1;0,2", null, eo));
            log.info("스킬 모음에 효과 스킬 예시 6개를 넣었어요");
        }
    }

    private static BattleSkill effectSkill(String name, String kind, String effect, int power, int turns,
                                           String cells, Integer zoneTurns, int order) {
        return BattleSkill.builder().name(name).kind(kind).anchor(cells == null ? null : SkillDef.MAP).cells(cells)
                .gridSize(3).weight(1.0).effect(effect).effectTurns(turns).effectPower(power).zoneTurns(zoneTurns)
                .sortOrder(order).build();
    }

    // 배틀 시작 때: 이 몬스터가 쓸 스킬과 비율
    @Transactional(readOnly = true)
    // mapSize = 스테이지 맵 크기 (3·4·5). 전용 스킬이 없으면 기본 4개 (text = 예전 monsters.skills, 지금은 안 씀)
    public List<SkillDef> forMonster(Long monsterId, String text, int mapSize) {
        if (monsterId != null) {
            List<SkillDef> own = new ArrayList<>();
            for (BattleSkill s : sort(repository.findAllByMonsterId(monsterId))) {
                if (!s.getHidden() && s.getWeight() > 0) own.add(s.toDef(s.getWeight()));
            }
            if (!own.isEmpty()) return own;
        }
        // 전용 스킬이 없으면 기본 4개 (스킬 모음은 모양 창고라 배틀에서 직접 안 씀)
        return SkillDef.fallback(mapSize);
    }

    // 관리자 몬스터 저장 때: 값 검사 후 "번호:비율,..." 로 정리. 비어 있으면 null (= 전부 기본 비율)
    @Transactional(readOnly = true)
    public String normalizeMonsterSkills(String text) {
        if (text == null || text.isBlank()) return null;
        Map<BattleSkill, Double> map = parse(text, sorted(), true);
        if (map.isEmpty()) return null;
        StringJoiner j = new StringJoiner(",");
        map.forEach((s, w) -> j.add(s.getId() + ":" + trim(w)));
        String v = j.toString();
        if (v.length() > 200) throw new IllegalArgumentException("스킬이 너무 많아요.");
        return v;
    }

    // "3:50,FLIP:20,4" → 스킬별 비율 (비율을 안 적으면 그 스킬의 기본 비율). 예전 값 "CROSS_PLAYER,FLIP" 도 읽음
    private Map<BattleSkill, Double> parse(String text, List<BattleSkill> all, boolean strict) {
        Map<BattleSkill, Double> map = new LinkedHashMap<>();
        if (text == null || text.isBlank()) {
            for (BattleSkill s : all) map.put(s, s.getWeight());
            return map;
        }
        for (String part : text.split(",")) {
            String p = part.trim();
            if (p.isEmpty()) continue;
            String key = p, weightText = null;
            int colon = p.indexOf(':');
            if (colon >= 0) {
                key = p.substring(0, colon).trim();
                weightText = p.substring(colon + 1).trim();
            }
            final String k = key;
            BattleSkill skill = all.stream()
                    .filter(s -> String.valueOf(s.getId()).equals(k) || k.equalsIgnoreCase(s.getCode()))
                    .findFirst().orElse(null);
            if (skill == null) {
                if (strict) throw new IllegalArgumentException("모르는 스킬이에요: " + k);
                continue;
            }
            double w = skill.getWeight();
            if (weightText != null && !weightText.isEmpty()) {
                try {
                    w = Double.parseDouble(weightText);
                } catch (NumberFormatException e) {
                    if (strict) throw new IllegalArgumentException("스킬 비율은 숫자로 적어 주세요: " + p);
                }
            }
            if (strict && (w < 0 || w > 1000)) throw new IllegalArgumentException("스킬 비율은 0 ~ 1000 이에요.");
            map.put(skill, w);
        }
        return map;
    }

    // 기본 스킬 (몬스터 전용 제외)
    private List<BattleSkill> sorted() {
        return sort(repository.findAllByMonsterIdIsNull());
    }

    private static List<BattleSkill> sort(List<BattleSkill> list) {
        List<BattleSkill> all = new ArrayList<>(list);
        all.sort(Comparator.comparing(BattleSkill::getSortOrder).thenComparing(BattleSkill::getId));
        return all;
    }

    // 스킬 판 크기 (판 뒤집기는 크기 상관없음)
    public static int size(BattleSkill s) {
        return s.getGridSize() == null ? 3 : s.getGridSize();
    }

    public static int mapSize(com.holyhabit.holyhabit.entity.Stage stage) {
        return stage == null || stage.getMapRows() == null ? 3 : stage.getMapRows();
    }

    private static void checkSize(BattleSkill s, int mapSize) {
        if (SkillDef.hasCells(s.getKind()) && size(s) != mapSize) {
            throw new IllegalArgumentException("맵이 " + mapSize + "×" + mapSize + " 라서 " + size(s) + "×" + size(s) + " 스킬(" + s.getName() + ")은 넣을 수 없어요.");
        }
    }

    // 줄마다 그 줄의 불 칸 수 "3,0,0" (그 줄에 서 있을 때 맞힐 칸이 많을수록 잘 나옴)
    static String rowsByFire(List<int[]> cells, int n) {
        int[] count = new int[n];
        for (int[] c : cells) if (c[0] >= 0 && c[0] < n) count[c[0]]++;
        StringJoiner j = new StringJoiner(",");
        for (int v : count) j.add(String.valueOf(v));
        return j.toString();
    }

    private static String trim(double w) {
        return w == Math.rint(w) ? String.valueOf((long) w) : String.valueOf(w);
    }

    // ══════════ 관리자 ══════════

    @Transactional(readOnly = true)
    public List<SkillDto> list() {
        return sorted().stream().map(BattleSkillService::dto).toList();
    }

    // 몬스터 전용 스킬
    @Transactional(readOnly = true)
    public List<SkillDto> listForMonster(Long monsterId) {
        return sort(repository.findAllByMonsterId(monsterId)).stream().map(BattleSkillService::dto).toList();
    }

    // 몬스터 번호 → 전용 스킬 목록 (관리자 몬스터 표)
    @Transactional(readOnly = true)
    public Map<Long, List<SkillDto>> ownByMonster() {
        Map<Long, List<SkillDto>> map = new HashMap<>();
        for (BattleSkill s : sort(repository.findAllByMonsterIdIsNotNull())) {
            map.computeIfAbsent(s.getMonsterId(), k -> new ArrayList<>()).add(dto(s));
        }
        return map;
    }

    // 지금 쓰는 기본 스킬(이 몬스터의 비율 포함)을 이 몬스터 전용으로 복사 → 그다음부터 몬스터마다 고침
    @Transactional
    public List<SkillDto> copyDefaultsToMonster(Long adminId, Long monsterId, String monsterSkills, int mapSize, String ip) {
        if (!repository.findAllByMonsterId(monsterId).isEmpty()) {
            throw new IllegalArgumentException("이미 이 몬스터 전용 스킬이 있어요.");
        }
        int order = 1;
        for (Map.Entry<BattleSkill, Double> e : parse(monsterSkills, sorted(), false).entrySet()) {
            BattleSkill d = e.getKey();
            if (d.getHidden() || (SkillDef.hasCells(d.getKind()) && size(d) != mapSize)) continue;
            repository.save(BattleSkill.builder().monsterId(monsterId).name(d.getName()).kind(d.getKind())
                    .anchor(d.getAnchor()).cells(d.getCells()).gridSize(d.getGridSize()).weight(e.getValue())
                    .rowWeights(e.getValue().equals(d.getWeight()) ? d.getRowWeights() : null)
                    .effect(d.getEffect()).effectTurns(d.getEffectTurns()).effectPower(d.getEffectPower()).zoneTurns(d.getZoneTurns())
                    .sortOrder(order++).build());
        }
        adminLogService.record(adminId, "SKILL_COPY", "monster#" + monsterId, "기본 스킬을 전용 스킬로 복사", ip);
        return listForMonster(monsterId);
    }

    // 스킬 모음(기본 스킬)에서 골라 이 몬스터 전용으로 복사 (모양·비율 그대로, 이미 있어도 뒤에 추가)
    @Transactional
    public List<SkillDto> importToMonster(Long adminId, Long monsterId, List<Long> skillIds, int mapSize, String ip) {
        if (skillIds == null || skillIds.isEmpty()) throw new IllegalArgumentException("불러올 스킬을 골라 주세요.");
        int order = repository.findAllByMonsterId(monsterId).stream().mapToInt(BattleSkill::getSortOrder).max().orElse(0) + 1;
        List<String> names = new ArrayList<>();
        for (Long id : skillIds) {
            BattleSkill d = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("스킬을 찾을 수 없어요."));
            if (d.getMonsterId() != null) throw new IllegalArgumentException("스킬 모음에 있는 스킬만 불러올 수 있어요.");
            checkSize(d, mapSize);
            repository.save(BattleSkill.builder().monsterId(monsterId).name(d.getName()).kind(d.getKind())
                    .anchor(d.getAnchor()).cells(d.getCells()).gridSize(d.getGridSize()).weight(1.0).rowWeights(null) // 모음은 모양만: 불러오면 줄마다 같은 비율 (몬스터 창에서 % 정함)
                    .effect(d.getEffect()).effectTurns(d.getEffectTurns()).effectPower(d.getEffectPower()).zoneTurns(d.getZoneTurns())
                    .sortOrder(order++).build());
            names.add(d.getName());
        }
        adminLogService.record(adminId, "SKILL_IMPORT", "monster#" + monsterId, "모음에서 불러옴: " + String.join(", ", names), ip);
        return listForMonster(monsterId);
    }

    // 몬스터 전용 스킬 하나 빼기 (스킬 모음에 있는 스킬은 못 지움 = 숨기기만)
    @Transactional
    public void deleteMonsterSkill(Long adminId, Long skillId, String ip) {
        BattleSkill s = repository.findById(skillId).orElseThrow(() -> new IllegalArgumentException("스킬을 찾을 수 없어요."));
        if (s.getMonsterId() == null) throw new IllegalArgumentException("스킬 모음에 있는 스킬은 빼지 않고 숨겨요.");
        repository.delete(s);
        adminLogService.record(adminId, "SKILL_DELETE", "monster#" + s.getMonsterId(), "전용 스킬 뺌: " + s.getName(), ip);
    }

    // 몬스터 전용 스킬을 모두 빼서 스킬 모음을 쓰게 되돌림
    @Transactional
    public void resetMonster(Long adminId, Long monsterId, String ip) {
        List<BattleSkill> own = repository.findAllByMonsterId(monsterId);
        if (own.isEmpty()) return;
        repository.deleteAll(own);
        adminLogService.record(adminId, "SKILL_RESET", "monster#" + monsterId,
                "전용 스킬 " + own.size() + "개를 빼고 스킬 모음으로 되돌림", ip);
    }

    @Transactional
    public SkillDto create(Long adminId, SkillRequest r, String ip) {
        return create(adminId, null, r, ip);
    }

    @Transactional
    public SkillDto create(Long adminId, Long monsterId, SkillRequest r, String ip) {
        return create(adminId, monsterId, r, null, ip);
    }

    // mapSize 가 있으면 (몬스터 전용) 그 크기로만
    @Transactional
    public SkillDto create(Long adminId, Long monsterId, SkillRequest r, Integer mapSize, String ip) {
        Values v = values(r);
        if (mapSize != null && SkillDef.hasCells(v.kind) && !mapSize.equals(v.gridSize)) {
            throw new IllegalArgumentException("이 몬스터 맵은 " + mapSize + "×" + mapSize + " 이에요.");
        }
        BattleSkill s = repository.save(BattleSkill.builder().monsterId(monsterId).name(v.name).kind(v.kind).anchor(v.anchor)
                .cells(v.cells).gridSize(v.gridSize).weight(v.weight).rowWeights(v.rowWeights).sortOrder(v.sortOrder).hidden(v.hidden)
                .effect(v.effect).effectTurns(v.effectTurns).effectPower(v.effectPower).zoneTurns(v.zoneTurns).build());
        adminLogService.record(adminId, "SKILL_CREATE", "skill#" + s.getId() + (monsterId == null ? "" : " monster#" + monsterId),
                s.getName() + " (" + v.kind + ", 비율 " + trim(v.weight) + ")", ip);
        return dto(s);
    }

    @Transactional
    public SkillDto update(Long adminId, Long id, SkillRequest r, String ip) {
        BattleSkill s = repository.findById(id).orElseThrow(() -> new IllegalArgumentException("스킬을 찾을 수 없어요."));
        Values v = values(r);
        var diff = new AdminSupport.Diff()
                .add("이름", s.getName(), v.name).add("종류", s.getKind(), v.kind)
                .add("판 크기", s.getGridSize(), v.gridSize).add("칸", s.getCells(), v.cells)
                .add("비율", s.getWeight(), v.weight).add("줄마다 비율", s.getRowWeights(), v.rowWeights)
                .add("효과", s.getEffect(), v.effect).add("효과 턴", s.getEffectTurns(), v.effectTurns)
                .add("효과 세기", s.getEffectPower(), v.effectPower).add("장판 턴", s.getZoneTurns(), v.zoneTurns)
                .add("순서", s.getSortOrder(), v.sortOrder)
                .add("숨김", s.getHidden(), v.hidden);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        s.adminUpdate(v.name, v.kind, v.anchor, v.cells, v.gridSize, v.weight, v.rowWeights, v.sortOrder, v.hidden,
                v.effect, v.effectTurns, v.effectPower, v.zoneTurns);
        adminLogService.record(adminId, "SKILL_UPDATE", "skill#" + id + " " + s.getName(), diff.toString(), ip);
        return dto(s);
    }

    private record Values(String name, String kind, String anchor, String cells, Integer gridSize, double weight,
                          String rowWeights, int sortOrder, boolean hidden,
                          String effect, Integer effectTurns, Integer effectPower, Integer zoneTurns) {}

    private Values values(SkillRequest r) {
        String name = AdminSupport.text(r.name(), "이름", 50, true);
        String kind = r.kind() == null ? SkillDef.AREA : r.kind().trim().toUpperCase();
        if (!List.of(SkillDef.AREA, SkillDef.FLIP, SkillDef.BUFF, SkillDef.POISON, SkillDef.ZONE).contains(kind)) {
            throw new IllegalArgumentException("종류는 칸 공격·판 뒤집기·버프·독 던지기·독 장판 중 하나예요.");
        }
        String anchor = null;
        String cells = null;
        Integer gridSize = 3;
        if (SkillDef.hasCells(kind)) {
            anchor = SkillDef.MAP;
            gridSize = r.gridSize() == null ? 3 : r.gridSize();
            if (gridSize < 3 || gridSize > 5) throw new IllegalArgumentException("판 크기는 3·4·5 중 하나예요.");
            List<int[]> list = new ArrayList<>();
            if (r.cells() != null) {
                for (List<Integer> c : r.cells()) {
                    if (c == null || c.size() != 2 || c.get(0) == null || c.get(1) == null) continue;
                    int row = c.get(0), col = c.get(1);
                    if (row < 0 || row >= gridSize || col < 0 || col >= gridSize) {
                        throw new IllegalArgumentException("칸이 " + gridSize + "×" + gridSize + " 판 밖이에요.");
                    }
                    if (list.stream().noneMatch(x -> x[0] == row && x[1] == col)) list.add(new int[]{row, col});
                }
            }
            if (list.isEmpty()) throw new IllegalArgumentException("불이 떨어질 칸을 하나 이상 골라 주세요.");
            list.sort(Comparator.<int[]>comparingInt(x -> x[0]).thenComparingInt(x -> x[1]));
            cells = SkillDef.formatCells(list);
        }
        double weight = r.weight() == null ? 1 : r.weight();
        if (weight < 0 || weight > 1000) throw new IllegalArgumentException("비율은 0 ~ 1000 이에요.");
        // 줄마다 비율 (3~5줄). 있으면 weight = 그중 가장 큰 값
        String rowWeights = null;
        if (r.rowWeights() != null && !r.rowWeights().isEmpty()) {
            List<Double> rw = r.rowWeights();
            if (rw.size() < 3 || rw.size() > 5) throw new IllegalArgumentException("줄마다 비율은 3~5줄이에요.");
            if (SkillDef.hasCells(kind) && rw.size() != gridSize) {
                throw new IllegalArgumentException("줄마다 비율은 " + gridSize + "줄이어야 해요.");
            }
            StringJoiner j = new StringJoiner(",");
            double max = 0;
            for (Double w : rw) {
                if (w == null || w < 0 || w > 1000) throw new IllegalArgumentException("줄마다 비율은 0 ~ 1000 이에요.");
                j.add(trim(w));
                max = Math.max(max, w);
            }
            rowWeights = j.toString();
            weight = max;
        }
        int sortOrder = r.sortOrder() == null ? 0 : AdminSupport.number(r.sortOrder(), "순서", 0, 9999);
        // 효과 (독·버프). 턴 1~5
        String effect = r.effect() == null || r.effect().isBlank() ? null : r.effect().trim().toUpperCase();
        Integer effectTurns = null, effectPower = null, zoneTurns = null;
        switch (kind) {
            case SkillDef.AREA -> {
                if (effect != null && !effect.equals(SkillDef.POISON)) throw new IllegalArgumentException("칸 공격의 효과는 '맞으면 독'만 돼요.");
            }
            case SkillDef.BUFF -> {
                if (!List.of(SkillDef.THORNS, SkillDef.ARMOR, SkillDef.POWER).contains(effect)) {
                    throw new IllegalArgumentException("버프는 가시갑옷·단단해지기·공격력 강화 중 하나를 골라 주세요.");
                }
            }
            case SkillDef.POISON, SkillDef.ZONE -> effect = SkillDef.POISON;
            default -> effect = null;
        }
        if (effect != null) {
            effectTurns = AdminSupport.number(r.effectTurns(), "효과 턴", 1, 5);
            effectPower = effect.equals(SkillDef.THORNS)
                    ? AdminSupport.number(r.effectPower(), "돌려받는 %", 1, 100)
                    : AdminSupport.number(r.effectPower(), effect.equals(SkillDef.POISON) ? "독 데미지" : "더하는 양", 1, 999);
        }
        if (kind.equals(SkillDef.ZONE)) zoneTurns = AdminSupport.number(r.zoneTurns(), "장판 턴", 1, 5);
        return new Values(name, kind, anchor, cells, gridSize, weight, rowWeights, sortOrder, AdminSupport.flag(r.hidden()),
                effect, effectTurns, effectPower, zoneTurns);
    }

    private static SkillDto dto(BattleSkill s) {
        return new SkillDto(s.getId(), s.getMonsterId(), s.getCode(), s.getName(), s.getKind(), s.getAnchor(),
                SkillDef.parseCells(s.getCells()), s.getGridSize(), s.getWeight(), s.getSortOrder(), s.getHidden(),
                SkillDef.parseRowWeights(s.getRowWeights()),
                s.getEffect(), s.getEffectTurns(), s.getEffectPower(), s.getZoneTurns());
    }
}
