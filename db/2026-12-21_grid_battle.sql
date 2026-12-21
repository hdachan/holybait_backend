-- 새 배틀 (3×3 맵 · 룰렛 카드) — 2026-12-21
-- 새 서버를 한 번 켠 뒤 실행 (state_json 등 새 칸은 ddl-auto가 만듦). 여러 번 실행해도 안전
-- 싸우는 중인 배틀은 결과가 아직 없으므로 result 를 비울 수 있게 바꿈
-- 이 SQL을 실행하기 전에는 새 배틀 시작이 실패함

-- 1) 지금 칸 종류 확인: Type 이 enum('LOSE','WIN') 이면 2)를, varchar 면 3)을 실행
SHOW COLUMNS FROM battles LIKE 'result';

-- 2)
ALTER TABLE battles MODIFY COLUMN result ENUM('LOSE','WIN') NULL;

-- 3)
-- ALTER TABLE battles MODIFY COLUMN result VARCHAR(255) NULL;

-- 새 배틀 확인이 끝난 뒤 (코드에서 BattleLog 를 지운 서버를 올린 다음에만) 실행
-- DROP TABLE battle_logs;
