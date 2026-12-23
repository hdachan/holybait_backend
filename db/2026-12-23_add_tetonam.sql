-- 기본 캐릭터 테토남 추가 (사용자 기획 2026-12-23)
-- 겉은 양아치, 속은 착한 태토남 미어캣. 주먹이 셈 / 방어가 약해서 잘 맞음
-- 스탯은 예전 파이어 드래곤 값 그대로 (공 20 / 방 3 / 체 80 / 더블 15%)
-- 그림: 앱 assets/images/characters/dragon/frame_01-removebg-preview.png (image_key char_manly로 연결)
-- 실행 순서: ① 이 파일 → ② 2026-12-23_remove_old_characters.sql → ③ 2026-12-23_reset_admin_game.sql
-- 여러 번 실행해도 안전 (이미 있으면 안 넣음)

INSERT INTO characters (name, description, image_key, base_atk, base_def, base_hp, double_attack_chance)
SELECT '테토남', '겉은 양아치, 속은 착한 태토남. 주먹이 세지만 방어가 약해요', 'char_manly', 20, 3, 80, 0.15
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM characters WHERE image_key = 'char_manly');

-- 확인: 1줄 나와야 함
SELECT id, name, image_key, base_atk, base_def, base_hp, double_attack_chance, base_character_id
FROM characters WHERE image_key = 'char_manly';
