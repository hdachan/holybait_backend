-- 새 행성 4개 · 스테이지 13개 · 몬스터 · 재료 — 2026-12-21
-- 새 서버를 한 번 켠 뒤 실행 (stages.code 등 새 칸과 stage_clears 표는 ddl-auto가 만듦). 여러 번 실행해도 안전
-- 예전 행성·구역·몬스터는 지우지 않음: 행성만 숨기고 이름 앞에 (예전)을 붙임
--   되돌리려면: UPDATE planets SET is_active = 1 WHERE name LIKE '(예전)%'; 그리고 새 행성은 is_active = 0
-- 숫자는 계산기 값 그대로. 행성 이름·테마는 임시 (관리자 사이트에서 바꿀 수 있음)

SET SQL_SAFE_UPDATES = 0; -- 이 접속에서만 (Workbench의 UPDATE 막기 해제)

-- 1) 예전 행성 숨기기 · 예전 구역 이름 표시
UPDATE planets SET is_active = 0, name = CONCAT('(예전) ', name)
WHERE (image_key IS NULL OR image_key NOT LIKE 'planet\\_%') AND name NOT LIKE '(예전)%';
UPDATE stages SET name = CONCAT('(예전) ', name)
WHERE code IS NULL AND name NOT LIKE '(예전)%';

-- 2) 행성 4개
INSERT INTO planets (name, theme, image_key, is_active, created_at)
SELECT '소방관 행성', '새벽', 'planet_1', 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM planets WHERE image_key = 'planet_1');
INSERT INTO planets (name, theme, image_key, is_active, created_at)
SELECT '등산가 행성', '산악', 'planet_2', 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM planets WHERE image_key = 'planet_2');
INSERT INTO planets (name, theme, image_key, is_active, created_at)
SELECT '돌기사 행성', '바위', 'planet_3', 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM planets WHERE image_key = 'planet_3');
INSERT INTO planets (name, theme, image_key, is_active, created_at)
SELECT '4번 행성', '준비 중', 'planet_4', 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM planets WHERE image_key = 'planet_4');

-- 3) 스테이지 13개 (max_level = 권장 레벨, 입장 코인 2·3·4·5)
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '1-1', '1-1', '나뭇잎 몬스터가 기다리고 있어요', 1, 1, 2, 0, 'exploration_page1-1', 3, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '1-1');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '1-2', '1-2', '검은 몬스터가 기다리고 있어요', 1, 2, 2, 0, 'exploration_page1-2', 3, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '1-2');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '1-3', '1-3', '분홍 뱀이 기다리고 있어요', 1, 3, 2, 0, 'exploration_page1-3', 3, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '1-3');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '1-4', '1-4', '불덩이 몬스터가 기다리고 있어요', 1, 5, 2, 0, 'stage_1_4', 3, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '1-4');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '2-1', '2-1', '분홍 뱀이 기다리고 있어요', 1, 5, 3, 0, 'stage_2_1', 5, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '2-1');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '2-2', '2-2', '불덩이 몬스터가 기다리고 있어요', 1, 6, 3, 0, 'stage_2_2', 5, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '2-2');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '2-3', '2-3', '불꽃 검은 몬스터가 기다리고 있어요', 1, 8, 3, 0, 'stage_2_3', 5, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '2-3');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '3-1', '3-1', '불덩이 몬스터가 기다리고 있어요', 1, 8, 4, 0, 'stage_3_1', 6, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '3-1');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '3-2', '3-2', '불꽃 검은 몬스터가 기다리고 있어요', 1, 10, 4, 0, 'stage_3_2', 6, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '3-2');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '3-3', '3-3', '불꽃 유령이 기다리고 있어요', 1, 12, 4, 0, 'stage_3_3', 6, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '3-3');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '4-1', '4-1', '불꽃 유령이 기다리고 있어요', 1, 12, 5, 0, 'stage_4_1', 8, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '4-1');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '4-2', '4-2', '파란 불꽃 몬스터가 기다리고 있어요', 1, 14, 5, 0, 'stage_4_2', 8, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '4-2');
INSERT INTO stages (code, name, description, min_level, max_level, shoe_coin_cost, required_steps, image_key, material_win, material_lose)
SELECT '4-3', '4-3', '마법사 모자 몬스터가 기다리고 있어요', 1, 16, 5, 0, 'stage_4_3', 8, 1 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM stages WHERE code = '4-3');

-- 4) 행성에 스테이지 연결
INSERT INTO planet_stages (planet_id, stage_id, sort_order)
SELECT p.id, s.id, CAST(SUBSTRING_INDEX(s.code, '-', -1) AS UNSIGNED)
FROM stages s JOIN planets p ON p.image_key = CONCAT('planet_', SUBSTRING_INDEX(s.code, '-', 1))
WHERE s.code IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM planet_stages x WHERE x.planet_id = p.id AND x.stage_id = s.id);

-- 5) 몬스터 (스테이지마다 1마리, 경험치 = 입장 코인, 기본 캐릭터가 나올 확률 1%)
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '나뭇잎 몬스터', 1, 49, 8, 8, 30, 0.3, 2, 25, 0, 'monster_leaf', 'poison', NULL, 0.01 FROM stages s
WHERE s.code = '1-1' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '검은 몬스터', 2, 60, 10, 10, 35, 0.3, 2, 25, 0, 'monster_black_blob', 'slam', NULL, 0.01 FROM stages s
WHERE s.code = '1-2' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '분홍 뱀', 3, 76, 12, 12, 40, 0.3, 2, 25, 0, 'monster_pink_snake', 'bite', NULL, 0.01 FROM stages s
WHERE s.code = '1-3' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불덩이 몬스터', 5, 100, 16, 16, 50, 0.3, 2, 25, 0, 'monster_fire_blob', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '1-4' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '분홍 뱀', 5, 88, 16, 16, 50, 0.3, 3, 35, 0, 'monster_pink_snake', 'bite', NULL, 0.01 FROM stages s
WHERE s.code = '2-1' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불덩이 몬스터', 6, 96, 18, 18, 55, 0.3, 3, 35, 0, 'monster_fire_blob', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '2-2' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불꽃 검은 몬스터', 8, 112, 22, 22, 65, 0.3, 3, 35, 0, 'monster_flame_black', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '2-3' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불덩이 몬스터', 8, 103, 22, 22, 65, 0.3, 4, 50, 0, 'monster_fire_blob', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '3-1' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불꽃 검은 몬스터', 10, 127, 26, 26, 75, 0.3, 4, 50, 0, 'monster_flame_black', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '3-2' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불꽃 유령', 12, 126, 30, 30, 85, 0.3, 4, 50, 0, 'monster_flame_ghost', 'crack', NULL, 0.01 FROM stages s
WHERE s.code = '3-3' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '불꽃 유령', 12, 126, 30, 30, 85, 0.3, 5, 60, 0, 'monster_flame_ghost', 'crack', NULL, 0.01 FROM stages s
WHERE s.code = '4-1' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '파란 불꽃 몬스터', 14, 140, 34, 34, 95, 0.3, 5, 60, 0, 'monster_blue_flame', 'fire_breath', NULL, 0.01 FROM stages s
WHERE s.code = '4-2' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);
INSERT INTO monsters (stage_id, name, level, hp, atk, def, skill_damage, skill_chance, exp_reward, gold_reward, double_attack_chance, image_key, attack_effect, drop_character_id, drop_chance)
SELECT s.id, '마법사 모자 몬스터', 16, 166, 38, 38, 105, 0.3, 5, 60, 0, 'monster_witch_hat', 'crack', NULL, 0.01 FROM stages s
WHERE s.code = '4-3' AND NOT EXISTS (SELECT 1 FROM monsters m WHERE m.stage_id = s.id);

-- 6) 흔한 재료
INSERT INTO items (type, item_key, name, description, is_default, sort_order, is_active, created_at)
SELECT 'MATERIAL', 'material_common', '흔한 재료', '배틀을 하면 얻어요. 모아서 조각으로 바꿀 수 있어요 (준비 중)', 0, 1, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'material_common');

-- 7) 예전 경험치 정리: 필요한 경험치가 줄어서(예: 5→6레벨 450 → 36) 그대로 두면 한꺼번에 여러 레벨이 오름
--    레벨과 스탯은 그대로, 모아 둔 경험치만 "다음 레벨 바로 앞"까지로 맞춤
UPDATE character_stats SET exp = LEAST(exp, CAST(ELT(LEAST(level, 19), 21, 21, 21, 21, 35, 35, 35, 55, 54, 55, 54, 91, 91, 91, 91, 91, 91, 91, 91) AS SIGNED))
WHERE level < 20;

-- 확인: 13줄이 나오면 정상
SELECT p.id AS 행성, p.name, s.code, s.max_level AS 권장레벨, s.shoe_coin_cost AS 코인, m.name AS 몬스터,
       m.hp, m.atk, m.skill_damage, m.def, m.exp_reward, m.gold_reward, s.material_win
FROM planets p
JOIN planet_stages ps ON ps.planet_id = p.id
JOIN stages s ON s.id = ps.stage_id
JOIN monsters m ON m.stage_id = s.id
WHERE p.is_active = 1
ORDER BY p.id, ps.sort_order;
