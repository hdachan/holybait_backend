package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.*;
import com.holyhabit.holyhabit.entity.Exercise;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 관리자 사이트: 기본 운동 종목 (2026-12-05)
 * - 기본 운동(is_custom = false)만 추가·수정·숨기기. 유저가 직접 만든 운동은 보기만
 * - 숨기면 운동 목록·검색에서만 빠지고, 예전 기록·루틴에는 그대로 남음 (ExerciseRepository 조건)
 * - 이름을 바꾸면 그 운동의 예전 기록도 새 이름으로 보임 (기록이 exercise_id 에 붙어 있음)
 */
@Service
@RequiredArgsConstructor
public class AdminExerciseService {

    private final EntityManager em;
    private final AdminLogService adminLogService;

    @Transactional(readOnly = true)
    public ExerciseOverview overview() {
        Map<Long, long[]> logs = new HashMap<>();
        em.createQuery("SELECT w.exercise.id, COUNT(w), COUNT(DISTINCT w.user.id) FROM WorkoutLog w " +
                        "WHERE w.exercise IS NOT NULL GROUP BY w.exercise.id", Object[].class)
                .getResultList().forEach(r -> logs.put((Long) r[0],
                        new long[]{((Number) r[1]).longValue(), ((Number) r[2]).longValue()}));
        Map<Long, Long> routines = new HashMap<>();
        em.createQuery("SELECT re.exercise.id, COUNT(re) FROM RoutineExercise re GROUP BY re.exercise.id", Object[].class)
                .getResultList().forEach(r -> routines.put((Long) r[0], ((Number) r[1]).longValue()));

        List<Exercise> officials = em.createQuery(
                "SELECT e FROM Exercise e WHERE e.isCustom = false ORDER BY e.target, e.id", Exercise.class).getResultList();
        List<ExerciseDto> officialDtos = officials.stream().map(e -> {
            long[] l = logs.getOrDefault(e.getId(), new long[2]);
            return new ExerciseDto(e.getId(), e.getName(), e.getTarget(), Boolean.TRUE.equals(e.getHidden()),
                    l[0], l[1], routines.getOrDefault(e.getId(), 0L));
        }).toList();

        Map<String, Long> officialByKey = new HashMap<>();
        officials.forEach(e -> officialByKey.putIfAbsent(normalize(e.getName()), e.getId()));

        // 유저 커스텀 운동: 이름을 띄어쓰기·대소문자 무시하고 묶어서 "몇 명이 만들었나"
        Map<String, List<Object[]>> groups = new HashMap<>();
        em.createQuery("SELECT e.name, e.target, e.user.id FROM Exercise e WHERE e.isCustom = true " +
                        "AND (e.hidden IS NULL OR e.hidden = false)", Object[].class)
                .getResultList().forEach(r -> groups.computeIfAbsent(normalize((String) r[0]), k -> new ArrayList<>()).add(r));
        List<CustomExerciseRank> ranking = groups.entrySet().stream().map(g -> {
                    List<Object[]> rows = g.getValue();
                    long users = rows.stream().map(r -> r[2]).distinct().count();
                    String name = mostCommon(rows.stream().map(r -> (String) r[0]).toList());
                    String target = mostCommon(rows.stream().map(r -> (String) r[1]).toList());
                    List<String> spellings = rows.stream().map(r -> ((String) r[0]).trim()).distinct().sorted().toList();
                    return new CustomExerciseRank(name.trim(), target, users, spellings, officialByKey.get(g.getKey()));
                })
                .sorted(Comparator.comparingLong(CustomExerciseRank::userCount).reversed()
                        .thenComparing(CustomExerciseRank::name))
                .limit(100)
                .toList();

        return new ExerciseOverview(ExerciseService.TARGETS, officialDtos, ranking);
    }

    @Transactional
    public ExerciseOverview create(Long adminId, ExerciseRequest r, String ip) {
        String name = AdminSupport.text(r.name(), "이름", 50, true);
        String target = target(r.target());
        Long dup = findOfficial(name, null);
        if (dup != null) throw new IllegalArgumentException("같은 이름의 기본 운동이 이미 있어요 (#" + dup + ").");
        Exercise e = Exercise.builder().name(name).target(target).isCustom(false).build();
        em.persist(e);
        em.flush();
        adminLogService.record(adminId, "EXERCISE_CREATE", "exercises#" + e.getId(),
                name + " (" + target + ")", ip);
        return overview();
    }

    @Transactional
    public ExerciseOverview update(Long adminId, Long id, ExerciseRequest r, String ip) {
        Exercise e = em.find(Exercise.class, id);
        if (e == null) throw new IllegalArgumentException("운동을 찾을 수 없어요.");
        if (e.isCustom()) throw new IllegalArgumentException("유저가 만든 운동은 바꿀 수 없어요.");
        String name = AdminSupport.text(r.name(), "이름", 50, true);
        String target = target(r.target());
        boolean hidden = AdminSupport.flag(r.isHidden());
        Long dup = findOfficial(name, id);
        if (dup != null) throw new IllegalArgumentException("같은 이름의 기본 운동이 이미 있어요 (#" + dup + ").");
        AdminSupport.Diff diff = new AdminSupport.Diff()
                .add("이름", e.getName(), name)
                .add("부위", e.getTarget(), target)
                .add("숨김", Boolean.TRUE.equals(e.getHidden()), hidden);
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        e.adminUpdate(name, target, hidden);
        em.flush();
        adminLogService.record(adminId, "EXERCISE_UPDATE", "exercises#" + id, diff.toString(), ip);
        return overview();
    }

    private String target(String t) {
        String v = t == null ? "" : t.trim();
        if (!ExerciseService.TARGETS.contains(v)) {
            throw new IllegalArgumentException("부위는 " + String.join(", ", ExerciseService.TARGETS) + " 중 하나예요.");
        }
        return v;
    }

    // 같은 이름(띄어쓰기·대소문자 무시)의 기본 운동 id, 없으면 null
    private Long findOfficial(String name, Long exceptId) {
        String key = normalize(name);
        return em.createQuery("SELECT e FROM Exercise e WHERE e.isCustom = false", Exercise.class)
                .getResultList().stream()
                .filter(e -> !e.getId().equals(exceptId) && normalize(e.getName()).equals(key))
                .map(Exercise::getId).findFirst().orElse(null);
    }

    private static String normalize(String s) {
        return s == null ? "" : s.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static String mostCommon(List<String> values) {
        return values.stream().collect(Collectors.groupingBy(v -> v, Collectors.counting()))
                .entrySet().stream().max(Map.Entry.<String, Long>comparingByValue()
                        .thenComparing(Map.Entry.comparingByKey(Comparator.reverseOrder())))
                .map(Map.Entry::getKey).orElse("");
    }
}
