-- 홀리(char_holy)와 전직 홀리(char_holy_evo1)만 남기고 예전 캐릭터 4개 삭제 (사용자 승인 2026-12-23, 전직 홀리는 남기기로 바꿈)
-- 삭제: 파이어 드래곤, 아이언 나이트, 전직 아이언 나이트, 전직 파이어 드래곤
--       + 모든 계정이 가진 그 캐릭터 (테스트 계정 포함)
-- 새 캐릭터(테토남 등)를 넣는 SQL과 같은 날 실행. 여러 번 실행해도 안전.
-- 주의: 예전 2026-12-21_evolution.sql을 다시 실행하면 전직 3개가 다시 생김 → 다시 실행하지 말 것

-- 0) 미리 보기: 지워질 캐릭터와 가진 수
SELECT c.id, c.name, c.image_key, COUNT(cs.id) AS owned
FROM characters c LEFT JOIN character_stats cs ON cs.character_id = c.id
WHERE c.image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1')
GROUP BY c.id, c.name, c.image_key;

START TRANSACTION;

-- 1) 이 캐릭터로 하던 끝나지 않은 배틀 (끝난 배틀은 기록으로 남김)
DELETE bl FROM battle_logs bl
JOIN battles b ON b.id = bl.battle_id
JOIN character_stats cs ON cs.id = b.character_stat_id
JOIN characters c ON c.id = cs.character_id
WHERE b.result IS NULL
  AND c.image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1');

DELETE b FROM battles b
JOIN character_stats cs ON cs.id = b.character_stat_id
JOIN characters c ON c.id = cs.character_id
WHERE b.result IS NULL
  AND c.image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1');

-- 2) 계정이 가진 캐릭터
DELETE cs FROM character_stats cs
JOIN characters c ON c.id = cs.character_id
WHERE c.image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1');

-- 3) 몬스터 드롭에 걸려 있으면 비움
UPDATE monsters m JOIN characters c ON c.id = m.drop_character_id
SET m.drop_character_id = NULL
WHERE c.image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1');

-- 4) 캐릭터 (전직 먼저)
DELETE FROM characters WHERE image_key IN ('char_knight_evo1','char_dragon_evo1');
DELETE FROM characters WHERE image_key IN ('char_dragon','char_knight');

-- 5) 착용 캐릭터가 없어진 계정 → 남은 캐릭터 중 레벨 높은 것 착용
UPDATE character_stats cs
JOIN (
  SELECT t.user_id, MAX(t.id) AS id FROM character_stats t
  JOIN (SELECT user_id, MAX(level) AS lv FROM character_stats GROUP BY user_id HAVING SUM(is_active) = 0) top
    ON top.user_id = t.user_id AND top.lv = t.level
  GROUP BY t.user_id
) pick ON pick.id = cs.id
SET cs.is_active = 1;

COMMIT;

-- 6) 확인: 둘 다 0
SELECT COUNT(*) AS left_chars FROM characters
WHERE image_key IN ('char_dragon','char_knight','char_knight_evo1','char_dragon_evo1');
SELECT COUNT(*) AS users_without_active FROM (
  SELECT user_id FROM character_stats GROUP BY user_id HAVING SUM(is_active) = 0) x;
