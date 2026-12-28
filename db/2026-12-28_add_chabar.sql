-- 새 기본 캐릭터 차바르 (건축가) 추가. 뽑기·몬스터 드롭에 나옴. 여러 번 실행해도 한 줄만 생김
-- 앱 그림(char_builder)은 새 APK부터 보임 → 예전 앱에서는 이름 박스로 보임
SET NAMES utf8mb4;
INSERT INTO characters (base_atk, base_def, base_hp, description, double_attack_chance, image_key, name,
                        base_character_id, max_level, piece_key, skill_damage, gacha_weight, is_hidden)
SELECT 15, 5, 100, '툭툭대지만 알고 보면 따뜻한 건축가. 능력이 고루 평범해요', 0.1, 'char_builder', '차바르',
       NULL, NULL, NULL, NULL, NULL, NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM characters WHERE image_key = 'char_builder');

-- 확인
SELECT id, name, image_key, base_hp, base_atk, base_def, double_attack_chance, gacha_weight, is_hidden
FROM characters WHERE base_character_id IS NULL ORDER BY id;
