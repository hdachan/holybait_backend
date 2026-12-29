package com.holyhabit.holyhabit.service;

import com.holyhabit.holyhabit.controller.dto.HollyReply;
import com.holyhabit.holyhabit.controller.dto.UserSettingResponse;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// 홀리가 정해 둔 단어로 말을 알아듣는지 (스프링·DB 없이)
class HollyChatTest {

    private static final UserSettingResponse NEW = new UserSettingResponse(false, null, null, null, false);
    private static final UserSettingResponse HIDDEN = new UserSettingResponse(true, "PLATE", 172.0, 68.5, true);

    private void changes(Map<String, Object> expected, String text, UserSettingResponse now) {
        HollyReply r = HollyChatService.answer(text, now);
        assertNotNull(r.card(), text + " → " + r.reply());
        assertEquals(expected, r.card().changes(), text);
    }

    private HollyReply noCard(String text, UserSettingResponse now) {
        HollyReply r = HollyChatService.answer(text, now);
        assertNull(r.card(), text);
        return r;
    }

    @Test
    void 드롭세트_숨기기() {
        for (String s : new String[]{"드랍세트 숨겨줘", "드롭세트 꺼줘", "드롭 세트 좀 치워줄래?", "드랍세트 안 보이게 해줘",
                "드랍세트 다시 숨겨줘", "드롭세트 안 쓰니까 빼줘", "드랍세트 끄기", "드롭세트 안 나오게 해줘"}) {
            changes(Map.of("dropsetHidden", true), s, NEW);
        }
    }

    @Test
    void 드롭세트_보이기() {
        for (String s : new String[]{"드랍세트 다시 보여줘", "드롭세트 켜줘", "숨긴 드랍세트 다시 보여줘", "드랍세트 꺼내줘",
                "꺼진 드롭세트 켜줘", "드롭세트 나오게 해줘"}) {
            changes(Map.of("dropsetHidden", false), s, HIDDEN);
        }
    }

    @Test
    void 드롭세트_애매하면_되묻기() {
        for (String s : new String[]{"드랍세트", "드랍세트 숨기지 마", "드롭세트가 뭐야?"}) {
            assertEquals(1, noCard(s, NEW).choices().size(), s);
        }
        noCard("드랍세트 숨겨줘", HIDDEN); // 이미 숨김
        noCard("드랍세트 보여줘", NEW);    // 이미 보임
    }

    @Test
    void 키와_몸무게() {
        changes(Map.of("heightCm", 172.0, "weightKg", 68.5), "내 키 172 몸무게는 68.5kg이야", NEW);
        changes(Map.of("heightCm", 172.0, "weightKg", 68.0), "몸무게 68키로 키 172", NEW);
        changes(Map.of("heightCm", 165.0), "나 165cm야", NEW);
        changes(Map.of("weightKg", 70.0), "체중 70으로 바꿔줘", HIDDEN);
        noCard("키 1720", NEW);
        noCard("몸무게 5", NEW);
        assertTrue(noCard("내 키 몸무게", HIDDEN).reply().contains("172cm"));
        noCard("벤치 60키로 10개 했어", NEW);
    }

    @Test
    void 무게_기준() {
        changes(Map.of("weightBasis", "PLATE"), "무게는 한쪽 원판 기준이야", NEW);
        changes(Map.of("weightBasis", "TOTAL"), "바벨 포함으로 적어", HIDDEN);
        assertEquals(2, noCard("무게 기준 바꿔줘", NEW).choices().size());
        noCard("한쪽 원판 기준", HIDDEN); // 이미 그 기준
    }

    @Test
    void 모르는_말은_할_수_있는_일_안내() {
        for (String s : new String[]{"안녕", "스쿼트 어떻게 해?", "쿠키 먹고 싶다", "닉네임 바꿀래"}) {
            assertEquals(4, noCard(s, NEW).choices().size(), s);
        }
        for (HollyReply.Choice c : noCard("안녕", NEW).choices()) {
            assertNotEquals(4, HollyChatService.answer(c.message(), NEW).choices().size(), c.message());
        }
    }

    @Test
    void 한_화면_기록_켜기_끄기() {
        UserSettingResponse on = new UserSettingResponse(false, null, null, null, false, true);
        for (String x : new String[]{"한번에 기록 켜줘", "루틴 전체 한 화면에서 할래", "운동 한꺼번에 기록하고 싶어"}) {
            changes(Map.of("allInOne", true), x, NEW);
        }
        for (String x : new String[]{"한번에 기록 꺼줘", "한꺼번에 말고 하나씩 할래"}) {
            changes(Map.of("allInOne", false), x, on);
        }
        noCard("한번에 기록 켜줘", on);
        assertEquals(1, noCard("한번에 기록", NEW).choices().size());
    }
}
