package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.AdminDtos.GameRuleDto;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.GameRules;
import com.holyhabit.holyhabit.controller.dto.AdminDtos.GameRulesRequest;
import com.holyhabit.holyhabit.entity.AppSetting;
import com.holyhabit.holyhabit.entity.CharacterStat;
import com.holyhabit.holyhabit.entity.GameRule;
import com.holyhabit.holyhabit.repository.AppSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

// 게임 공통 숫자(GameRule)와 경험치 표: DB(app_settings) ↔ 서버가 기억하는 값
@Slf4j
@Service
@RequiredArgsConstructor
public class GameRuleService {

    static final String EXP_KEY = "game.required_exp";

    private final AppSettingRepository appSettingRepository;
    private final AdminLogService adminLogService;

    // 서버가 켜질 때, 그리고 관리자가 저장한 뒤
    @EventListener(ApplicationReadyEvent.class)
    public void reload() {
        Map<String, String> saved = appSettingRepository.findAll().stream()
                .collect(Collectors.toMap(AppSetting::getKey, AppSetting::getValue));
        for (GameRule r : GameRule.values()) {
            int v = r.defaultValue;
            String s = saved.get(r.key());
            if (s != null) {
                try {
                    v = check(r, Integer.valueOf(s.trim()));
                } catch (IllegalArgumentException e) { // 숫자가 아니어도 여기로 옴
                    log.warn("게임 규칙 {} 값이 잘못돼 기본값 {} 사용", r.key(), v);
                }
            }
            r.set(v);
        }
        int[] exp = CharacterStat.defaultRequiredExp();
        if (saved.containsKey(EXP_KEY)) {
            try {
                exp = parseExp(saved.get(EXP_KEY));
            } catch (IllegalArgumentException e) {
                log.warn("게임 규칙 {} 값이 잘못돼 기본 경험치 표 사용", EXP_KEY);
            }
        }
        CharacterStat.setRequiredExp(exp);
    }

    public GameRules rules() {
        return new GameRules(
                Arrays.stream(GameRule.values())
                        .map(r -> new GameRuleDto(r.name(), r.group, r.label, r.help, r.get(), r.defaultValue, r.min, r.max))
                        .toList(),
                join(CharacterStat.requiredExpTable()), join(CharacterStat.defaultRequiredExp()));
    }

    // 저장이 끝난 뒤 reload() 를 불러야 반영됨 (컨트롤러)
    @Transactional
    public void update(Long adminId, GameRulesRequest req, String ip) {
        Map<String, Integer> values = req.values() == null ? Map.of() : req.values();
        var diff = new AdminSupport.Diff();
        int cards = 0; // 다치지 않았을 때 나올 수 있는 카드 비율의 합
        for (GameRule r : GameRule.values()) {
            int v = values.containsKey(r.name()) ? check(r, values.get(r.name())) : r.get();
            if (r == GameRule.CARD_MOVE || r == GameRule.CARD_ATTACK || r == GameRule.CARD_SHIELD) cards += v;
            diff.add(r.label, r.get(), v);
            if (v != r.get()) save(r.key(), String.valueOf(v), adminId);
        }
        if (cards == 0) throw new IllegalArgumentException("이동·공격·방패 카드 비율이 모두 0일 수는 없어요.");
        if (req.requiredExp() != null) {
            String before = join(CharacterStat.requiredExpTable()), after = join(parseExp(req.requiredExp()));
            diff.add("경험치 표", before, after);
            if (!before.equals(after)) save(EXP_KEY, after, adminId);
        }
        if (diff.isEmpty()) throw new IllegalArgumentException("바뀐 내용이 없어요.");
        adminLogService.record(adminId, "GAME_RULE_UPDATE", "app_settings", diff.toString(), ip);
    }

    private static int check(GameRule r, Integer v) {
        return AdminSupport.number(v, r.label, r.min, r.max);
    }

    // "22,22,36" → 숫자들. 1→2레벨부터 순서대로, 마지막 칸 뒤의 레벨은 마지막 값을 그대로 씀
    static int[] parseExp(String text) {
        String t = text == null ? "" : text.replace(" ", "");
        if (!t.matches("\\d{1,6}(,\\d{1,6})*") || t.length() > 255) {
            throw new IllegalArgumentException("경험치 표는 숫자를 쉼표로 이어 적어 주세요. (예: 22,22,36 / 255자까지)");
        }
        int[] exp = Arrays.stream(t.split(",")).mapToInt(Integer::parseInt).toArray();
        if (Arrays.stream(exp).anyMatch(e -> e < 1)) {
            throw new IllegalArgumentException("경험치는 1 이상이어야 해요.");
        }
        return exp;
    }

    private static String join(int[] values) {
        return Arrays.stream(values).mapToObj(String::valueOf).collect(Collectors.joining(","));
    }

    private void save(String key, String value, Long adminId) {
        appSettingRepository.findById(key).ifPresentOrElse(
                s -> s.change(value, adminId),
                () -> appSettingRepository.save(AppSetting.builder().key(key).value(value).updatedBy(adminId).build()));
    }
}
