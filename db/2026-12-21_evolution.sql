-- 전직 3종류 · 조각 · 첫 전직 퀘스트 · 첫 신발코인 20개 — 2026-12-21
-- ⚠️ 새 서버를 한 번 켠 뒤 실행 (새 칸은 ddl-auto가 만듦). 2026-12-21_planets_stages.sql 다음에. 여러 번 실행해도 안전
--    예전 서버가 켜져 있을 때 실행하면 뽑기에서 전직 캐릭터가 나올 수 있음
-- 이름·모습·스킬(70)·조각이 나오는 곳은 임시값

SET SQL_SAFE_UPDATES = 0; -- 이 접속에서만

-- 1) 조각 3종류
INSERT INTO items (type, item_key, name, description, is_default, sort_order, is_active, created_at)
SELECT 'MATERIAL', 'piece_holy', '홀리 조각', '홀리를 전직시킬 때 써요', 0, 2, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'piece_holy');
INSERT INTO items (type, item_key, name, description, is_default, sort_order, is_active, created_at)
SELECT 'MATERIAL', 'piece_knight', '나이트 조각', '아이언 나이트를 전직시킬 때 써요', 0, 3, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'piece_knight');
INSERT INTO items (type, item_key, name, description, is_default, sort_order, is_active, created_at)
SELECT 'MATERIAL', 'piece_dragon', '드래곤 조각', '파이어 드래곤을 전직시킬 때 써요', 0, 4, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'piece_dragon');
UPDATE items SET description = '배틀을 하면 얻어요. 첫 전직을 하면 10개를 조각 1개로 바꿀 수 있어요'
WHERE item_key = 'material_common';

-- 2) 전직 캐릭터 3종류 (시작 능력치는 기본 캐릭터와 같게: 화면의 "시작보다 +얼마" 계산용)
INSERT INTO characters (name, description, image_key, base_atk, base_def, base_hp, double_attack_chance, base_character_id, piece_key, skill_damage, max_level)
SELECT CONCAT('전직 ', c.name), '스킬이 더 세지고 25레벨까지 클 수 있어요', 'char_holy_evo1', c.base_atk, c.base_def, c.base_hp, c.double_attack_chance, c.id, 'piece_holy', 70, 25
FROM characters c
WHERE c.image_key = 'char_holy' AND c.base_character_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM (SELECT image_key FROM characters) x WHERE x.image_key = 'char_holy_evo1');
INSERT INTO characters (name, description, image_key, base_atk, base_def, base_hp, double_attack_chance, base_character_id, piece_key, skill_damage, max_level)
SELECT CONCAT('전직 ', c.name), '스킬이 더 세지고 25레벨까지 클 수 있어요', 'char_knight_evo1', c.base_atk, c.base_def, c.base_hp, c.double_attack_chance, c.id, 'piece_knight', 70, 25
FROM characters c
WHERE c.image_key = 'char_knight' AND c.base_character_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM (SELECT image_key FROM characters) x WHERE x.image_key = 'char_knight_evo1');
INSERT INTO characters (name, description, image_key, base_atk, base_def, base_hp, double_attack_chance, base_character_id, piece_key, skill_damage, max_level)
SELECT CONCAT('전직 ', c.name), '스킬이 더 세지고 25레벨까지 클 수 있어요', 'char_dragon_evo1', c.base_atk, c.base_def, c.base_hp, c.double_attack_chance, c.id, 'piece_dragon', 70, 25
FROM characters c
WHERE c.image_key = 'char_dragon' AND c.base_character_id IS NULL
  AND NOT EXISTS (SELECT 1 FROM (SELECT image_key FROM characters) x WHERE x.image_key = 'char_dragon_evo1');

-- 3) 조각이 나오는 곳 (첫 전직 뒤부터, 이겼을 때)
UPDATE stages SET piece_chance = 0.05, piece_keys = 'piece_holy'   WHERE code LIKE '1-%';
UPDATE stages SET piece_chance = 0.10, piece_keys = 'piece_knight' WHERE code LIKE '2-%';
UPDATE stages SET piece_chance = 0.15, piece_keys = 'piece_dragon' WHERE code LIKE '3-%';
UPDATE stages SET piece_chance = 0.25, piece_keys = 'piece_holy,piece_knight,piece_dragon' WHERE code LIKE '4-%';

-- 4) 첫 전직 조각 퀘스트 (1·2·2·3 = 8개). 이미 깬 스테이지도 퀘스트 창을 열면 완료로 바뀜
INSERT INTO quests (type, title, description, action_type, target_code, target_count, reward_gold, reward_exp, reward_item_key, reward_item_count, sort_order, is_active, created_at)
SELECT 'tutorial', '1-1 깨기', '1-1에서 이기면 홀리 조각을 받아요', 'stage_clear', '1-1', 1, 0, 0, 'piece_holy', 1, 10, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE action_type = 'stage_clear' AND target_code = '1-1');
INSERT INTO quests (type, title, description, action_type, target_code, target_count, reward_gold, reward_exp, reward_item_key, reward_item_count, sort_order, is_active, created_at)
SELECT 'tutorial', '1-2 깨기', '1-2에서 이기면 홀리 조각을 받아요', 'stage_clear', '1-2', 1, 0, 0, 'piece_holy', 2, 11, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE action_type = 'stage_clear' AND target_code = '1-2');
INSERT INTO quests (type, title, description, action_type, target_code, target_count, reward_gold, reward_exp, reward_item_key, reward_item_count, sort_order, is_active, created_at)
SELECT 'tutorial', '1-3 깨기', '1-3에서 이기면 홀리 조각을 받아요', 'stage_clear', '1-3', 1, 0, 0, 'piece_holy', 2, 12, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE action_type = 'stage_clear' AND target_code = '1-3');
INSERT INTO quests (type, title, description, action_type, target_code, target_count, reward_gold, reward_exp, reward_item_key, reward_item_count, sort_order, is_active, created_at)
SELECT 'tutorial', '1-4 깨기', '1-4에서 이기면 홀리 조각을 받아요', 'stage_clear', '1-4', 1, 0, 0, 'piece_holy', 3, 13, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM quests WHERE action_type = 'stage_clear' AND target_code = '1-4');

-- 5) 첫 운동 기록하기 → 신발코인 20개 (하루 한도와 상관없음. 이미 보상을 받은 계정에는 다시 안 줌)
UPDATE quests SET reward_shoe_coin = 20 WHERE type = 'tutorial' AND action_type = 'log_workout';

-- 확인: 전직 캐릭터 3줄, 조각 퀘스트 4줄, 스테이지 13줄
SELECT c.id, c.name, b.name AS 전직전, c.piece_key, c.skill_damage, c.max_level
FROM characters c JOIN characters b ON b.id = c.base_character_id;
SELECT title, reward_item_key, reward_item_count, reward_shoe_coin FROM quests WHERE reward_item_key IS NOT NULL OR reward_shoe_coin IS NOT NULL;
SELECT code, piece_chance, piece_keys FROM stages WHERE code IS NOT NULL ORDER BY code;
