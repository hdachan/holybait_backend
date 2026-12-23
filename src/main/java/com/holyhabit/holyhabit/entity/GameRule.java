package com.holyhabit.holyhabit.entity;

/**
 * 게임 공통 숫자 (관리자 사이트 "게임 규칙"에서 바꿈)
 * - DB app_settings 에 "game.이름" 으로 저장. 행이 없으면 아래 기본값
 * - 서버가 켜질 때와 저장할 때 읽어서 기억해 둠 (GameRuleService). DB를 직접 고치면 서버를 다시 켜야 반영
 */
public enum GameRule {
    // 배틀
    CARD_MOVE("배틀", "이동 카드 비율", 50, 0, 1000, "네 카드 비율을 더한 값 중 이만큼 나와요. 합이 100이면 그대로 %"),
    CARD_ATTACK("배틀", "공격 카드 비율", 22, 0, 1000, "이 안에서 더블어택은 캐릭터의 더블어택 확률만큼"),
    CARD_SHIELD("배틀", "방패 카드 비율", 14, 0, 1000, ""),
    CARD_HEAL("배틀", "회복 카드 비율", 14, 0, 1000, "체력이 줄었을 때만 나와요"),
    HEAL_AMOUNT("배틀", "회복 카드가 채우는 체력", 30, 1, 100_000, ""),
    PLAYER_SKILL("배틀", "기본 스킬 데미지 (공격 카드 3장)", 45, 0, 100_000, "캐릭터에 따로 정한 값이 있으면 그 값을 써요"),
    SKILL_WITHIN("배틀", "몬스터 스킬이 늦어도 나오는 턴", 5, 1, 50, "5 = 늦어도 5턴 안에 한 번은 스킬"),
    MAX_TURNS("배틀", "최대 턴 (넘기면 패배)", 50, 5, 200, ""),
    // 키우기
    BASE_MAX_LEVEL("키우기", "기본 캐릭터 최고 레벨", 20, 2, 100, "전직 캐릭터는 캐릭터마다 따로 정해요"),
    EVOLVE_LEVEL("키우기", "전직할 수 있는 레벨", 5, 1, 100, ""),
    EVOLVE_FIRST_COST("키우기", "첫 전직 조각 수", 8, 1, 10_000, "퀘스트로 주는 조각 합계(1+2+2+3)와 맞춰야 해요"),
    EVOLVE_NEXT_COST("키우기", "그다음 전직 조각 수", 30, 1, 10_000, ""),
    EXCHANGE_COST("키우기", "조각 1개로 바꿀 흔한 재료 수", 10, 1, 10_000, ""),
    // 재화
    DAILY_COIN("재화", "하루 신발코인 한도", 20, 1, 1000, "운동 + 걸음 합산"),
    GACHA_COST("재화", "뽑기 가격 (골드)", 1400, 0, 1_000_000, "경제 통계의 뽑기 횟수는 지금 가격으로 뽑은 것만 세요"),
    EXTRA_SLOT_COST("재화", "캐릭터 칸 11칸부터 가격 (골드)", 5000, 0, 1_000_000, "10칸까지는 정해진 가격표 그대로");

    public final String group;
    public final String label;
    public final int defaultValue;
    public final int min;
    public final int max;
    public final String help;
    private volatile int value;

    GameRule(String group, String label, int defaultValue, int min, int max, String help) {
        this.group = group;
        this.label = label;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
        this.help = help;
        this.value = defaultValue;
    }

    public String key() {
        return "game." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public int get() {
        return value;
    }

    public void set(int value) {
        this.value = value;
    }
}
