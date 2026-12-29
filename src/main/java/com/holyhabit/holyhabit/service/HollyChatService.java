package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.HollyReply;
import com.holyhabit.holyhabit.controller.dto.HollyReply.Card;
import com.holyhabit.holyhabit.controller.dto.HollyReply.Choice;
import com.holyhabit.holyhabit.controller.dto.UserSettingResponse;
import com.holyhabit.holyhabit.entity.UserSetting;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 홀리 대화 (2026-12-13). 생성 AI 없이 정해 둔 단어로만 알아들음 (사용자 결정)
 * - 할 수 있는 것: 드롭세트 버튼 숨기기/보이기, 한 화면 기록 켜기/끄기, 무게 기록 기준, 키·몸무게
 * - 바꾸는 일은 항상 확인 카드로만 제안 (실제 변경은 UserSettingService)
 * - 대화 내용은 저장하지 않음
 */
@Service
@RequiredArgsConstructor
public class HollyChatService {

    static final int MAX_LENGTH = 200;

    // 띄어쓰기를 뺀 말에서 찾는 단어들
    private static final List<String> DROPSET = List.of("드롭", "드랍", "dropset");
    private static final List<String> HIDE_STRONG = List.of("안보이", "안보여", "안나오", "안나와", "보이지않", "보기싫");
    private static final List<String> HIDE = List.of("숨", "꺼", "끄", "끌", "없애", "없앨", "치워", "치우", "빼", "지워", "제거", "안써", "안쓰", "필요없");
    private static final List<String> SHOW = List.of("보여", "보이", "켜", "켤", "나오", "나와", "되돌", "복구", "꺼내");
    private static final List<String> WAS_HIDDEN = List.of("숨긴", "숨겨진", "숨겼", "꺼진", "껐", "꺼놓", "꺼둔", "숨겨둔", "없앤", "뺀");
    private static final List<String> NEGATIVE = List.of("지마", "지말", "않았으면");

    // 루틴 운동을 한 화면에서 넘기며 기록 (2026-12-28)
    private static final List<String> ALL_IN_ONE = List.of("한번에", "한꺼번에", "한화면", "모아서", "루틴전체", "전체운동", "넘기면서", "넘겨서");
    private static final List<String> ALL_OFF = List.of("꺼", "끄", "끌", "그만", "원래", "따로", "하나씩", "안써", "안쓰");
    private static final List<String> ALL_ON = List.of("켜", "켤", "써", "쓸", "해줘", "하고싶", "바꿔", "할래", "하자");

    private static final List<String> BASIS_PLATE = List.of("한쪽", "원판");
    private static final List<String> BASIS_TOTAL = List.of("바벨포함", "바벨까지", "바벨무게포함", "봉포함", "봉까지", "총무게", "전체무게");
    private static final List<String> BASIS = List.of("무게기준", "무게기록기준", "기록기준");

    // "키 172", "키는 172.5cm", "172cm" / "몸무게 68", "체중 68.5kg"
    private static final String NUM = "(\\d{1,4}(?:\\.\\d+)?)";
    private static final Pattern HEIGHT = Pattern.compile("키(?!로)[^0-9]{0,6}" + NUM + "|" + NUM + "(?:cm|센치|센티|씨엠)");
    private static final Pattern WEIGHT = Pattern.compile("(?:몸무게|체중)[^0-9]{0,6}" + NUM);
    private static final Pattern HEIGHT_WORD = Pattern.compile("(?:^|내|제|나)키(?!로)");

    private final UserSettingService userSettingService;

    public HollyReply chat(Long userId, String message) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) throw new IllegalArgumentException("할 말을 적어주세요.");
        if (text.length() > MAX_LENGTH) throw new IllegalArgumentException(MAX_LENGTH + "자까지 적을 수 있어요.");
        return answer(text, userSettingService.get(userId));
    }

    static HollyReply answer(String text, UserSettingResponse now) {
        String t = text.replaceAll("\\s+", "").toLowerCase(Locale.ROOT);

        if (has(t, DROPSET)) return dropset(t, now);
        if (has(t, ALL_IN_ONE)) return allInOne(t, now);

        HollyReply body = body(t, now);
        if (body != null) return body;

        HollyReply basis = basis(t, now);
        if (basis != null) return basis;

        return HollyReply.say("아직 그건 잘 몰라요. 지금은 이런 걸 도와줄 수 있어요.", menu());
    }

    // ── 드롭세트 버튼 ──
    private static HollyReply dropset(String t, UserSettingResponse now) {
        boolean strong = has(t, HIDE_STRONG);
        boolean show = !strong && has(t, SHOW);
        boolean hide = strong || has(t, HIDE);
        // "숨긴 거 다시 보여줘", "꺼내줘"처럼 둘 다 걸리면 보이기
        if (show && hide && (has(t, WAS_HIDDEN) || t.contains("꺼내"))) hide = false;

        if (has(t, NEGATIVE) || hide == show) {
            return HollyReply.say(now.dropsetHidden()
                            ? "드롭세트 버튼은 지금 숨겨져 있어요. 어떻게 할까요?"
                            : "드롭세트 버튼은 지금 보여요. 어떻게 할까요?",
                    now.dropsetHidden()
                            ? new Choice("다시 보이기", "드롭세트 다시 보여줘")
                            : new Choice("숨기기", "드롭세트 숨겨줘"));
        }
        if (hide) {
            if (now.dropsetHidden()) {
                return HollyReply.say("드롭세트 버튼은 이미 숨겨져 있어요.",
                        new Choice("다시 보이기", "드롭세트 다시 보여줘"));
            }
            return HollyReply.ask("알겠어요! 드롭세트 버튼을 숨길까요?", new Card(
                    "숨길 기능", List.of("드롭세트 추가 버튼"),
                    "운동 기록 화면에서 안 보여요. 이미 저장한 기록은 그대로예요. 기억 탭에서 언제든 다시 켤 수 있어요.",
                    "숨기기", "드롭세트 버튼을 숨겼어요.", Map.of("dropsetHidden", true)));
        }
        if (!now.dropsetHidden()) {
            return HollyReply.say("드롭세트 버튼은 이미 보이고 있어요.",
                    new Choice("숨기기", "드롭세트 숨겨줘"));
        }
        return HollyReply.ask("드롭세트 버튼을 다시 보이게 할까요?", new Card(
                "다시 보일 기능", List.of("드롭세트 추가 버튼"), "운동 기록 화면에 다시 나와요.",
                "다시 보이기", "드롭세트 버튼이 다시 보여요.", Map.of("dropsetHidden", false)));
    }

    // ── 한 화면 기록 (루틴 전체를 탭으로) ──
    private static HollyReply allInOne(String t, UserSettingResponse now) {
        for (String w : ALL_IN_ONE) t = t.replace(w, " "); // "한꺼번에"의 "꺼"를 끄기로 읽지 않게
        boolean off = has(t, ALL_OFF);
        boolean on = !off && has(t, ALL_ON);
        if (!off && !on) {
            return HollyReply.say(now.allInOne()
                            ? "한 화면 기록이 켜져 있어요. 루틴의 운동을 옆으로 넘기며 기록해요. 어떻게 할까요?"
                            : "한 화면 기록은 꺼져 있어요. 켜면 루틴의 모든 운동을 한 화면에서 옆으로 넘기며 기록해요.",
                    now.allInOne()
                            ? new Choice("끄기", "한번에 기록 꺼줘")
                            : new Choice("켜기", "한번에 기록 켜줘"));
        }
        if (on) {
            if (now.allInOne()) return HollyReply.say("한 화면 기록은 이미 켜져 있어요.", new Choice("끄기", "한번에 기록 꺼줘"));
            return HollyReply.ask("좋아요! 루틴 운동을 한 화면에서 기록하게 할까요?", new Card(
                    "켤 기능", List.of("한 화면 기록"),
                    "루틴에서 운동을 누르면 그 루틴의 모든 운동이 위에 탭으로 나와요. 슈퍼세트는 묶음 그대로예요. 저장 한 번으로 적은 운동만 저장돼요.",
                    "켜기", "한 화면 기록을 켰어요.", Map.of("allInOne", true)));
        }
        if (!now.allInOne()) return HollyReply.say("한 화면 기록은 이미 꺼져 있어요.", new Choice("켜기", "한번에 기록 켜줘"));
        return HollyReply.ask("운동을 하나씩 따로 기록하는 원래 방식으로 돌아갈까요?", new Card(
                "끌 기능", List.of("한 화면 기록"), "운동을 누르면 그 운동(슈퍼세트는 묶음)만 열려요.",
                "끄기", "한 화면 기록을 껐어요.", Map.of("allInOne", false)));
    }

    // ── 키·몸무게 ── (관계없는 말이면 null)
    private static HollyReply body(String t, UserSettingResponse now) {
        Double weight = find(WEIGHT, t);
        Double height = find(HEIGHT, t);
        if (height == null && weight == null) {
            if (t.contains("몸무게") || t.contains("체중") || HEIGHT_WORD.matcher(t).find()) {
                return HollyReply.say("키: " + show(now.heightCm(), "cm") + "\n몸무게: "
                        + show(now.weightKg(), "kg") + "\n\n바꾸려면 \"키 170 몸무게 65\"처럼 말해주세요.");
            }
            return null;
        }
        if (height != null && (height < UserSettingService.MIN_HEIGHT || height > UserSettingService.MAX_HEIGHT)) {
            return HollyReply.say("키는 100~250cm 사이로 말해주세요. 예) 키 170");
        }
        if (weight != null && (weight < UserSettingService.MIN_WEIGHT || weight > UserSettingService.MAX_WEIGHT)) {
            return HollyReply.say("몸무게는 20~300kg 사이로 말해주세요. 예) 몸무게 65");
        }
        List<String> lines = new ArrayList<>();
        Map<String, Object> changes = new LinkedHashMap<>();
        if (height != null) {
            lines.add("키 " + show(height, "cm"));
            changes.put("heightCm", height);
        }
        if (weight != null) {
            lines.add("몸무게 " + show(weight, "kg"));
            changes.put("weightKg", weight);
        }
        return HollyReply.ask("이렇게 기억할까요?", new Card(
                "내 몸", lines, "기억 탭에서 언제든 고치거나 지울 수 있어요.",
                "기억하기", "기억했어요!", changes));
    }

    // ── 무게 기록 기준 ── (관계없는 말이면 null)
    private static HollyReply basis(String t, UserSettingResponse now) {
        boolean plate = has(t, BASIS_PLATE);
        boolean total = has(t, BASIS_TOTAL);
        if (!plate && !total && !has(t, BASIS)) return null;

        if (plate == total || has(t, NEGATIVE)) {
            String current = now.weightBasis() == null ? "아직 안 정했어요."
                    : "지금 '" + basisName(now.weightBasis()) + "'이에요.";
            return HollyReply.say("무게 기록 기준은 " + current + "\n어떤 기준으로 적어요?",
                    new Choice("한쪽 원판", "한쪽 원판 기준"),
                    new Choice("바벨 포함", "바벨 포함 기준"));
        }
        String basis = plate ? UserSetting.BASIS_PLATE : UserSetting.BASIS_TOTAL;
        if (basis.equals(now.weightBasis())) {
            return HollyReply.say("이미 '" + basisName(basis) + "' 기준으로 기억하고 있어요.");
        }
        return HollyReply.ask("무게 기록 기준을 이렇게 기억할까요?", new Card(
                "무게 기록 기준", List.of(basisName(basis)),
                "이미 적은 기록의 숫자는 바뀌지 않아요.",
                "기억하기", "기억했어요!", Map.of("weightBasis", basis)));
    }

    private static String basisName(String basis) {
        return UserSetting.BASIS_PLATE.equals(basis) ? "한쪽 원판" : "바벨 포함";
    }

    private static Choice[] menu() {
        return new Choice[]{
                new Choice("드롭세트 버튼", "드롭세트"),
                new Choice("한 화면 기록", "한번에 기록"),
                new Choice("무게 기준", "무게 기준"),
                new Choice("키·몸무게", "내 키 몸무게"),
        };
    }

    private static boolean has(String t, List<String> words) {
        return words.stream().anyMatch(t::contains);
    }

    private static Double find(Pattern p, String t) {
        Matcher m = p.matcher(t);
        if (!m.find()) return null;
        for (int i = 1; i <= m.groupCount(); i++) {
            if (m.group(i) != null) return Math.round(Double.parseDouble(m.group(i)) * 10) / 10.0;
        }
        return null;
    }

    // 172.0 → "172cm"
    private static String show(Double v, String unit) {
        if (v == null) return "아직 안 적었어요";
        return (v % 1 == 0 ? String.valueOf(v.longValue()) : String.valueOf(v)) + unit;
    }
}
