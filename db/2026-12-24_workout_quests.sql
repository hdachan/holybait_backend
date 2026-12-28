-- 2026-12-24 운동 퀘스트 12개 (일일 1 · 주간 3 · 업적 8)
-- 진행도는 서버가 운동 기록을 직접 셈 (workout_days 등, 퀘스트 창을 열 때). 이미 운동한 기록도 인정
-- 같은 종류·이름이 있으면 건너뜀 (여러 번 실행해도 안전). 새 서버(이 코드) 뒤에 실행. 보상은 관리자 퀘스트 화면에서 바꿀 수 있음
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_exercises', NOW(), '오늘 서로 다른 운동 3가지를 기록해 보세요', 1, 0, 50, 3, 3, '오늘 3종목 운동', 'daily', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'daily' AND title = '오늘 3종목 운동');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_days', NOW(), '이번 주(월~일) 3일 운동해 보세요', 1, 0, 150, 1, 3, '이번 주 운동 3일', 'weekly', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'weekly' AND title = '이번 주 운동 3일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_days', NOW(), '이번 주(월~일) 5일 운동해 보세요', 1, 0, 300, 2, 5, '이번 주 운동 5일', 'weekly', 10 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'weekly' AND title = '이번 주 운동 5일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_parts_days', NOW(), '이번 주 3일 동안 3부위를 운동해 보세요 (하루에 몰아서는 안 돼요)', 1, 0, 150, 3, 3, '이번 주 부위 3곳', 'weekly', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'weekly' AND title = '이번 주 부위 3곳');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_days', NOW(), '운동한 날이 모두 10일이 되면 달성', 1, 0, 300, 10, 10, '운동한 날 10일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '운동한 날 10일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_days', NOW(), '운동한 날이 모두 30일이 되면 달성', 1, 0, 800, 11, 30, '운동한 날 30일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '운동한 날 30일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_days', NOW(), '운동한 날이 모두 100일이 되면 달성', 1, 0, 2000, 12, 100, '운동한 날 100일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '운동한 날 100일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_streak', NOW(), '하루 쉬는 건 괜찮아요. 이틀 연속 쉬면 다시 처음부터', 1, 0, 200, 20, 3, '연속 운동 3일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '연속 운동 3일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_streak', NOW(), '하루 쉬는 건 괜찮아요. 이틀 연속 쉬면 다시 처음부터', 1, 0, 500, 21, 7, '연속 운동 7일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '연속 운동 7일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_streak', NOW(), '하루 쉬는 건 괜찮아요. 이틀 연속 쉬면 다시 처음부터', 1, 0, 1000, 22, 14, '연속 운동 14일', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '연속 운동 14일');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'workout_parts', NOW(), '가슴·등·하체·어깨·팔을 한 번씩 운동해 보세요', 1, 0, 300, 30, 5, '5부위 모두 운동', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '5부위 모두 운동');
INSERT INTO quests (action_type, created_at, description, is_active, reward_exp, reward_gold, sort_order, target_count, title, type, reward_shoe_coin)
SELECT 'create_routine', NOW(), '루틴을 3개 만들어 보세요 (이 퀘스트가 생긴 뒤 만든 것부터 세요)', 1, 0, 200, 31, 3, '내 루틴 3개', 'achievement', NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE type = 'achievement' AND title = '내 루틴 3개');
