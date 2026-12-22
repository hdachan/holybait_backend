-- 예전 게임 데이터 지우기 (2026-12-21)
-- 지우는 것: 예전 행성 · 예전 스테이지 · 그 몬스터 · 그 몬스터와 싸운 배틀과 배틀 로그 · 행성-스테이지 연결
-- 남는 것: 새 행성 4개, 번호(1-1 ~ 4-3)가 있는 스테이지, 새 몬스터, 새 배틀
--
-- 꼭 지킬 것
--   1) DB 백업 먼저 (지우면 되돌릴 수 없음)
--   2) 2026-12-21_planets_stages.sql 을 먼저 실행한 DB에서만 (그 SQL이 예전 것에 '(예전)' 표시를 붙임)
--      → 표시가 없는 것은 하나도 안 지움. 표시가 없으면 아래 개수가 모두 0으로 나옴
--   3) battle_logs 표 자체는 안 지움 (서버 코드가 아직 씀). 예전 배틀의 로그 줄만 지움
--
-- 사용법: [1] 개수 확인 → 숫자가 맞으면 [2] 부터 끝까지 실행

-- [1] 지울 개수 미리 보기 (아무것도 안 바뀜) -------------------------------------
SELECT
  (SELECT COUNT(*) FROM planets WHERE name LIKE '(예전)%')                                   AS old_planets,
  (SELECT COUNT(*) FROM stages  WHERE code IS NULL AND name LIKE '(예전)%')                   AS old_stages,
  (SELECT COUNT(*) FROM monsters m JOIN stages s ON s.id = m.stage_id
     WHERE s.code IS NULL AND s.name LIKE '(예전)%')                                        AS old_monsters,
  (SELECT COUNT(*) FROM battles b JOIN monsters m ON m.id = b.monster_id JOIN stages s ON s.id = m.stage_id
     WHERE s.code IS NULL AND s.name LIKE '(예전)%')                                        AS old_battles,
  (SELECT COUNT(*) FROM planets WHERE name NOT LIKE '(예전)%')                               AS keep_planets,
  (SELECT COUNT(*) FROM stages  WHERE code IS NOT NULL)                                     AS keep_stages;

-- [2] 지우기 ---------------------------------------------------------------------
START TRANSACTION;

-- 지울 번호를 먼저 따로 적어 둠 (같은 표를 보면서 지우면 MySQL이 막아서)
DROP TEMPORARY TABLE IF EXISTS old_planet_ids, old_stage_ids, old_monster_ids, old_battle_ids;
CREATE TEMPORARY TABLE old_planet_ids  AS SELECT id FROM planets WHERE name LIKE '(예전)%';
CREATE TEMPORARY TABLE old_stage_ids   AS SELECT id FROM stages  WHERE code IS NULL AND name LIKE '(예전)%';
CREATE TEMPORARY TABLE old_monster_ids AS SELECT id FROM monsters WHERE stage_id IN (SELECT id FROM old_stage_ids);
CREATE TEMPORARY TABLE old_battle_ids  AS SELECT id FROM battles  WHERE monster_id IN (SELECT id FROM old_monster_ids);

DELETE FROM battle_logs   WHERE battle_id  IN (SELECT id FROM old_battle_ids);
DELETE FROM battles       WHERE id         IN (SELECT id FROM old_battle_ids);
DELETE FROM monsters      WHERE id         IN (SELECT id FROM old_monster_ids);
DELETE FROM planet_stages WHERE planet_id  IN (SELECT id FROM old_planet_ids)
                             OR stage_id   IN (SELECT id FROM old_stage_ids);
DELETE FROM stage_clears  WHERE stage_id   IN (SELECT id FROM old_stage_ids);
DELETE FROM stages        WHERE id         IN (SELECT id FROM old_stage_ids);
DELETE FROM planets       WHERE id         IN (SELECT id FROM old_planet_ids);

DROP TEMPORARY TABLE old_planet_ids, old_stage_ids, old_monster_ids, old_battle_ids;

COMMIT;

-- [3] 확인: 예전 것 0, 새 행성 4줄 · 새 스테이지 13줄이 나오면 완료 --------------------
SELECT
  (SELECT COUNT(*) FROM planets WHERE name LIKE '(예전)%')                 AS old_planets_left,
  (SELECT COUNT(*) FROM stages  WHERE code IS NULL)                         AS stages_without_code_left;
SELECT p.id, p.name, COUNT(ps.id) AS stage_count
FROM planets p LEFT JOIN planet_stages ps ON ps.planet_id = p.id
GROUP BY p.id, p.name ORDER BY p.id;
SELECT s.code, s.name, COUNT(m.id) AS monsters
FROM stages s LEFT JOIN monsters m ON m.stage_id = s.id
GROUP BY s.id, s.code, s.name ORDER BY s.code;
