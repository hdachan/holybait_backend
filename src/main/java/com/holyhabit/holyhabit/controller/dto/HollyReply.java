package com.holyhabit.holyhabit.controller.dto;

import java.util.List;
import java.util.Map;

/**
 * 홀리의 답
 * - card: 확인 카드. 유저가 누르면 앱이 changes를 PATCH /holly/settings 로 보냄 (여기서는 아무것도 안 바꿈)
 * - choices: 누르면 message를 유저가 말한 것처럼 보내는 버튼
 */
public record HollyReply(String reply, Card card, List<Choice> choices) {

    public record Card(String title, List<String> lines, String note, String confirmLabel,
                       String doneMessage, Map<String, Object> changes) {}

    public record Choice(String label, String message) {}

    public static HollyReply say(String reply, Choice... choices) {
        return new HollyReply(reply, null, List.of(choices));
    }

    public static HollyReply ask(String reply, Card card) {
        return new HollyReply(reply, card, List.of());
    }
}
