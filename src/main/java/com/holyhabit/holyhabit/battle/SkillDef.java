package com.holyhabit.holyhabit.battle;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

// 몬스터 스킬 하나 (관리자 "몬스터 스킬" 화면에서 만든 것, battle_skills 표)
//   kind  AREA = 칸에 불 / FLIP = 판 뒤집기(뒷줄로 보냄)
//   anchor MAP = 맵 가운데 기준 / PLAYER = 내 자리 기준
//   cells  기준 칸에서 {줄 차이, 칸 차이} (-2 ~ 2, 위가 -). 맵 밖 칸은 무시
//   weight 스킬끼리의 비율 (스킬이 터지는 턴에 이 비율로 하나를 고름)
@Data
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SkillDef {

    public static final String AREA = "AREA";
    public static final String FLIP = "FLIP";
    public static final String BUFF = "BUFF";     // 몬스터가 자기에게 버프 (effect = THORNS / ARMOR / POWER)
    public static final String POISON = "POISON"; // 독 던지기: 피할 수 없이 바로 독
    public static final String ZONE = "ZONE";     // 독 장판: 칸에 zoneTurns 턴 동안 남고, 그 칸에 서 있으면 독
    // 효과 (effect)
    public static final String THORNS = "THORNS"; // 가시갑옷: 홀리가 때리면 데미지의 effectPower % 를 돌려받음
    public static final String ARMOR = "ARMOR";   // 단단해지기: 홀리 공격 데미지 -effectPower
    public static final String POWER = "POWER";   // 공격력 강화: 몬스터 기본 공격·스킬 데미지 +effectPower
    public static final String MAP = "MAP";
    public static final String PLAYER = "PLAYER";
    public static final int REACH = 2; // 모양을 그리는 칸: 기준 칸에서 위아래·양옆 2칸 (5×5)

    private Long id;
    private String code;     // 처음부터 있던 4개만 (CROSS_PLAYER 등)
    private String name;
    private String kind;
    private String anchor;
    private List<int[]> cells = new ArrayList<>();
    private double weight = 1;
    // 그린 판 크기 (3 = 3×3, 5 = 5×5). 0 = 예전 방식(cells 가 기준 칸에서의 차이)
    // size > 0 이면 cells 는 그 판의 칸 번호 {줄, 칸} (0 부터, 0 = 앞줄). 맵 크기가 다르면 가운데에 맞춰 놓음
    private int size;
    // 줄마다 비율 (0 = 앞줄). NULL = 모든 줄이 weight
    private List<Double> rowWeights;
    // 새 스킬 효과 (2026-12-24). AREA 에 effect POISON = 맞으면 독
    private String effect;
    private int effectTurns;  // 효과가 가는 턴 수 (1~5)
    private int effectPower;  // 독 = 매 턴 데미지, 가시 = 돌려받는 %, 단단해지기·공격력 강화 = 더하는 양
    private int zoneTurns;    // 장판이 남는 턴 수

    public SkillDef(Long id, String code, String name, String kind, String anchor, List<int[]> cells, double weight,
                    int size, List<Double> rowWeights) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.kind = kind;
        this.anchor = anchor;
        this.cells = cells;
        this.weight = weight;
        this.size = size;
        this.rowWeights = rowWeights;
    }

    // 칸을 그리는 종류 (칸 공격·독 장판)
    public static boolean hasCells(String kind) {
        return AREA.equals(kind) || ZONE.equals(kind);
    }

    public SkillDef(Long id, String code, String name, String kind, String anchor, List<int[]> cells, double weight) {
        this(id, code, name, kind, anchor, cells, weight, 0, null);
    }

    public SkillDef(Long id, String code, String name, String kind, String anchor, List<int[]> cells, double weight, int size) {
        this(id, code, name, kind, anchor, cells, weight, size, null);
    }

    // 내가 서 있는 줄(row, 맵 줄 수 rows)에서의 비율. 판 크기가 맵과 다르면 가운데에 맞춘 줄로
    public double weightAt(int row, int rows) {
        if (rowWeights == null || rowWeights.isEmpty()) return weight;
        int i = row;
        if (size > 0 && rowWeights.size() == size && rows != size) i = row - Math.floorDiv(rows - size, 2);
        i = Math.max(0, Math.min(rowWeights.size() - 1, i));
        Double w = rowWeights.get(i);
        return w == null ? weight : w;
    }

    public static List<Double> parseRowWeights(String text) {
        if (text == null || text.isBlank()) return null;
        List<Double> out = new ArrayList<>();
        for (String p : text.split(",")) {
            try { out.add(Double.parseDouble(p.trim())); } catch (NumberFormatException e) { return null; }
        }
        return out;
    }

    @JsonIgnore
    public boolean isFlipSkill() {
        return FLIP.equals(kind);
    }

    // 지금 맵·내 자리에서 실제로 불이 떨어지는 칸
    public List<int[]> hitCells(int rows, int cols, int row, int col) {
        List<int[]> out = new ArrayList<>();
        if (!hasCells(kind) || cells == null) return out;
        if (size > 0) {
            int offR = Math.floorDiv(rows - size, 2), offC = Math.floorDiv(cols - size, 2);
            for (int[] d : cells) {
                int r = d[0] + offR, c = d[1] + offC;
                if (r < 0 || r >= rows || c < 0 || c >= cols) continue;
                if (out.stream().noneMatch(x -> x[0] == r && x[1] == c)) out.add(new int[]{r, c});
            }
            return out;
        }
        int baseR = PLAYER.equals(anchor) ? row : rows / 2;
        int baseC = PLAYER.equals(anchor) ? col : cols / 2;
        for (int[] d : cells) {
            int r = baseR + d[0], c = baseC + d[1];
            if (r < 0 || r >= rows || c < 0 || c >= cols) continue;
            if (out.stream().noneMatch(x -> x[0] == r && x[1] == c)) out.add(new int[]{r, c});
        }
        return out;
    }

    // "0,1;-1,0" ↔ 칸 목록
    public static List<int[]> parseCells(String text) {
        List<int[]> list = new ArrayList<>();
        if (text == null || text.isBlank()) return list;
        for (String part : text.split(";")) {
            String[] p = part.trim().split(",");
            if (p.length != 2) continue;
            try {
                list.add(new int[]{Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim())});
            } catch (NumberFormatException ignored) {
            }
        }
        return list;
    }

    public static String formatCells(List<int[]> cells) {
        StringBuilder sb = new StringBuilder();
        for (int[] c : cells) {
            if (!sb.isEmpty()) sb.append(';');
            sb.append(c[0]).append(',').append(c[1]);
        }
        return sb.toString();
    }

    // 새 DB 의 기본 스킬 4개: 모두 정해진 칸(맵 가운데 기준). 내 자리 십자 → 뒷줄 가운데에서 본 십자로 고정
    public static List<SkillDef> defaults() {
        List<SkillDef> list = new ArrayList<>();
        for (MonsterSkill k : MonsterSkill.values()) list.add(toGrid3(fromLegacy(k)));
        return list;
    }

    // 4×4·5×5 기본 칸 공격 3개 (3×3 기본과 같은 생김새: 세로 가운데+뒷줄 / 가운데 십자 / 모서리)
    // 짝수 크기는 가운데가 2줄
    public static List<SkillDef> areaDefaults(int n) {
        List<Integer> mid = n % 2 == 1 ? List.of(n / 2) : List.of(n / 2 - 1, n / 2);
        List<int[]> back = new ArrayList<>(), cross = new ArrayList<>(), corners = new ArrayList<>();
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                if (mid.contains(c) || r == n - 1) back.add(new int[]{r, c});
                if (mid.contains(r) || mid.contains(c)) cross.add(new int[]{r, c});
                if ((r == 0 || r == n - 1) && (c == 0 || c == n - 1)) corners.add(new int[]{r, c});
            }
        }
        return List.of(
                new SkillDef(null, null, "세로 가운데 + 뒷줄", AREA, MAP, back, 1, n),
                new SkillDef(null, null, "가운데 십자", AREA, MAP, cross, 1, n),
                new SkillDef(null, null, "모서리", AREA, MAP, corners, 1, n));
    }

    // 전용 스킬이 없는 몬스터가 쓰는 기본 4개 (칸 공격 3개 + 판 뒤집기, 모두 같은 비율)
    public static List<SkillDef> fallback(int n) {
        List<SkillDef> list = new ArrayList<>(areaDefaults(n));
        list.add(new SkillDef(null, "FLIP", "판 뒤집기", FLIP, null, new ArrayList<>(), 1, n));
        return list;
    }

    // 스킬 모음에 미리 넣어 둘 모양들 (n×n 판, 0 = 앞줄). 이름 → 칸
    public static java.util.LinkedHashMap<String, List<int[]>> patterns(int n) {
        List<Integer> mid = n % 2 == 1 ? List.of(n / 2) : List.of(n / 2 - 1, n / 2);
        java.util.LinkedHashMap<String, java.util.function.BiPredicate<Integer, Integer>> rules = new java.util.LinkedHashMap<>();
        rules.put("앞줄", (r, c) -> r == 0);
        rules.put("가운데 줄", (r, c) -> mid.contains(r));
        rules.put("뒷줄", (r, c) -> r == n - 1);
        rules.put("앞 두 줄", (r, c) -> r <= 1);
        rules.put("뒤 두 줄", (r, c) -> r >= n - 2);
        rules.put("왼쪽 줄", (r, c) -> c == 0);
        rules.put("오른쪽 줄", (r, c) -> c == n - 1);
        rules.put("세로 가운데", (r, c) -> mid.contains(c));
        rules.put("양쪽 끝 줄", (r, c) -> c == 0 || c == n - 1);
        rules.put("세로 가운데 + 뒷줄", (r, c) -> mid.contains(c) || r == n - 1);
        rules.put("가운데 십자", (r, c) -> mid.contains(r) || mid.contains(c));
        rules.put("모서리", (r, c) -> (r == 0 || r == n - 1) && (c == 0 || c == n - 1));
        rules.put("X자", (r, c) -> r.equals(c) || r + c == n - 1);
        rules.put("테두리", (r, c) -> r == 0 || c == 0 || r == n - 1 || c == n - 1);
        rules.put("한가운데", (r, c) -> mid.contains(r) && mid.contains(c));
        rules.put("체크무늬", (r, c) -> (r + c) % 2 == 0);
        // 더 많은 모양 (2026-12-24)
        double cc = (n - 1) / 2.0;
        int half = (n + 1) / 2;
        rules.put("반대 체크무늬", (r, c) -> (r + c) % 2 == 1);
        rules.put("앞줄 + 뒷줄", (r, c) -> r == 0 || r == n - 1);
        rules.put("왼쪽 반", (r, c) -> c < half);
        rules.put("오른쪽 반", (r, c) -> c >= n - half);
        rules.put("대각선 ↘", (r, c) -> r.equals(c));
        rules.put("대각선 ↙", (r, c) -> r + c == n - 1);
        rules.put("왼쪽 위 네모", (r, c) -> r <= 1 && c <= 1);
        rules.put("오른쪽 위 네모", (r, c) -> r <= 1 && c >= n - 2);
        rules.put("왼쪽 아래 네모", (r, c) -> r >= n - 2 && c <= 1);
        rules.put("오른쪽 아래 네모", (r, c) -> r >= n - 2 && c >= n - 2);
        rules.put("T자 (앞줄 + 세로 가운데)", (r, c) -> r == 0 || mid.contains(c));
        rules.put("ㄱ자 (앞줄 + 오른쪽 줄)", (r, c) -> r == 0 || c == n - 1);
        rules.put("ㄴ자 (왼쪽 줄 + 뒷줄)", (r, c) -> c == 0 || r == n - 1);
        rules.put("앞줄 양쪽 끝", (r, c) -> r == 0 && (c == 0 || c == n - 1));
        rules.put("뒷줄 양쪽 끝", (r, c) -> r == n - 1 && (c == 0 || c == n - 1));
        rules.put("마름모", (r, c) -> Math.abs(r - cc) + Math.abs(c - cc) <= n / 2.0);
        rules.put("한가운데 빼고 전부", (r, c) -> !(mid.contains(r) && mid.contains(c)));
        rules.put("지그재그", (r, c) -> r % 2 == 0 ? c == 0 || c == n - 1 : mid.contains(c));
        java.util.LinkedHashMap<String, List<int[]>> out = new java.util.LinkedHashMap<>();
        rules.forEach((name, rule) -> {
            List<int[]> cells = new ArrayList<>();
            for (int r = 0; r < n; r++) for (int c = 0; c < n; c++) if (rule.test(r, c)) cells.add(new int[]{r, c});
            out.put(name, cells);
        });
        return out;
    }

    // 칸 모양 비교용 (순서 상관없이)
    public static String shapeKey(List<int[]> cells) {
        return cells.stream().map(c -> c[0] + "," + c[1]).sorted().collect(java.util.stream.Collectors.joining(";"));
    }

    // 예전 방식(기준 칸에서의 차이) → 3×3 판의 칸 번호. 내 자리 기준이면 뒷줄 가운데에 서 있을 때 칸
    public static SkillDef toGrid3(SkillDef d) {
        if (d.getSize() > 0) return d;
        List<int[]> cells = d.isFlipSkill() ? new ArrayList<>() : d.hitCells(3, 3, 2, 1);
        return new SkillDef(d.getId(), d.getCode(), d.getName(), d.getKind(), d.isFlipSkill() ? null : MAP, cells,
                d.getWeight(), 3);
    }

    // ── 처음부터 있던 4개 (예전 규칙과 같은 모양, 진행 중이던 예전 배틀용) ──
    public static List<SkillDef> builtins() {
        List<SkillDef> list = new ArrayList<>();
        for (MonsterSkill k : MonsterSkill.values()) list.add(fromLegacy(k));
        return list;
    }

    public static SkillDef fromLegacy(MonsterSkill k) {
        List<int[]> cross = new ArrayList<>();
        List<int[]> corners = new ArrayList<>();
        for (int dr = -REACH; dr <= REACH; dr++) {
            for (int dc = -REACH; dc <= REACH; dc++) {
                if (dr == 0 || dc == 0) cross.add(new int[]{dr, dc});
                else corners.add(new int[]{dr, dc});
            }
        }
        return switch (k) {
            case CROSS_PLAYER -> new SkillDef(null, k.name(), "내 자리 십자", AREA, PLAYER, cross, 1);
            case CROSS_CENTER -> new SkillDef(null, k.name(), "가운데 십자", AREA, MAP, cross, 1);
            case CORNERS -> new SkillDef(null, k.name(), "모서리", AREA, MAP, corners, 1);
            case FLIP -> new SkillDef(null, k.name(), "판 뒤집기", FLIP, null, new ArrayList<>(), 1);
        };
    }
}
