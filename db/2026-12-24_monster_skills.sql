-- 2026-12-24 몬스터마다 전용 스킬 (3×3 맵, 칸 0 = 앞줄)
-- 줄마다 % = 홀리가 앞/가운데/뒷줄에 서 있을 때 그 스킬이 나올 확률 (한 줄 합 100, 판 뒤집기는 뒷줄에서 안 나옴)
-- 스테이지 번호(stages.code)로 몬스터를 찾음 = 로컬·운영 id 가 달라도 됨
-- 이미 전용 스킬이 있는 몬스터는 건너뜀 (여러 번 실행해도 안전). 바꾸려면 관리자 몬스터 → [스킬]에서
-- 1-1 나뭇잎: 앞줄(60/40/30), 모서리(40/60/70)
-- 1-2 검은: 앞줄(50/30/20), 세로 가운데(30/40/40), 모서리(20/30/40)
-- 1-3 분홍 뱀: 세로 가운데(40/40/40), 왼쪽 두 줄(30/30/30), 오른쪽 두 줄(30/30/30)
-- 1-4 불덩이: 앞 두 줄(40/30/20), 가운데 십자(30/40/50), 모서리(10/10/30), 판 뒤집기(20/20/0)
-- 2-1 분홍 뱀: 세로 가운데(30/30/40), 왼쪽 두 줄(25/25/30), 오른쪽 두 줄(25/25/30), 판 뒤집기(20/20/0)
-- 2-2 불덩이: 앞 두 줄(35/30/20), 가운데 십자(30/35/40), X자(15/15/40), 판 뒤집기(20/20/0)
-- 2-3 불꽃 검은: 앞줄(30/20/10), 뒷줄(10/20/40), 가운데 십자(30/30/50), 판 뒤집기(30/30/0)
-- 3-1 불덩이: 앞 두 줄(30/30/20), X자(20/20/40), 테두리(20/20/40), 판 뒤집기(30/30/0)
-- 3-2 불꽃 검은: 앞줄(25/15/10), 뒷줄(15/20/40), X자(30/35/50), 판 뒤집기(30/30/0)
-- 3-3 불꽃 유령: 테두리(30/30/40), 한가운데(20/20/20), X자(20/20/40), 판 뒤집기(30/30/0)
-- 4-1 불꽃 유령: 테두리(35/35/45), 가운데 십자(15/15/30), 한가운데(10/10/25), 판 뒤집기(40/40/0)
-- 4-2 파란 불꽃: 앞 두 줄(30/25/15), 뒤 두 줄(10/20/40), X자(20/20/45), 판 뒤집기(40/35/0)
-- 4-3 마법사 모자: 테두리(30/30/40), 가운데 십자(15/15/30), X자(15/20/30), 판 뒤집기(40/35/0)

INSERT INTO battle_skills (monster_id, code, name, kind, anchor, cells, grid_size, weight, row_weights, sort_order, is_hidden, created_at)
SELECT m.id, NULL, v.nm, v.kd, v.an, v.ce, 3, v.wt, v.rw, v.so, 0, NOW()
FROM monsters m
JOIN stages s ON s.id = m.stage_id
JOIN (
  SELECT '1-1' st, '앞줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2' ce, 60 wt, '60,40,30' rw, 1 so
  UNION ALL
  SELECT '1-1' st, '모서리' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;2,0;2,2' ce, 70 wt, '40,60,70' rw, 2 so
  UNION ALL
  SELECT '1-2' st, '앞줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2' ce, 50 wt, '50,30,20' rw, 1 so
  UNION ALL
  SELECT '1-2' st, '세로 가운데' nm, 'AREA' kd, 'MAP' an, '0,1;1,1;2,1' ce, 40 wt, '30,40,40' rw, 2 so
  UNION ALL
  SELECT '1-2' st, '모서리' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;2,0;2,2' ce, 40 wt, '20,30,40' rw, 3 so
  UNION ALL
  SELECT '1-3' st, '세로 가운데' nm, 'AREA' kd, 'MAP' an, '0,1;1,1;2,1' ce, 40 wt, '40,40,40' rw, 1 so
  UNION ALL
  SELECT '1-3' st, '왼쪽 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;1,0;2,0;0,1;1,1;2,1' ce, 30 wt, '30,30,30' rw, 2 so
  UNION ALL
  SELECT '1-3' st, '오른쪽 두 줄' nm, 'AREA' kd, 'MAP' an, '0,1;1,1;2,1;0,2;1,2;2,2' ce, 30 wt, '30,30,30' rw, 3 so
  UNION ALL
  SELECT '1-4' st, '앞 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,1;1,2' ce, 40 wt, '40,30,20' rw, 1 so
  UNION ALL
  SELECT '1-4' st, '가운데 십자' nm, 'AREA' kd, 'MAP' an, '0,1;1,0;1,1;1,2;2,1' ce, 50 wt, '30,40,50' rw, 2 so
  UNION ALL
  SELECT '1-4' st, '모서리' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;2,0;2,2' ce, 30 wt, '10,10,30' rw, 3 so
  UNION ALL
  SELECT '1-4' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 20 wt, '20,20,0' rw, 4 so
  UNION ALL
  SELECT '2-1' st, '세로 가운데' nm, 'AREA' kd, 'MAP' an, '0,1;1,1;2,1' ce, 40 wt, '30,30,40' rw, 1 so
  UNION ALL
  SELECT '2-1' st, '왼쪽 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;1,0;2,0;0,1;1,1;2,1' ce, 30 wt, '25,25,30' rw, 2 so
  UNION ALL
  SELECT '2-1' st, '오른쪽 두 줄' nm, 'AREA' kd, 'MAP' an, '0,1;1,1;2,1;0,2;1,2;2,2' ce, 30 wt, '25,25,30' rw, 3 so
  UNION ALL
  SELECT '2-1' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 20 wt, '20,20,0' rw, 4 so
  UNION ALL
  SELECT '2-2' st, '앞 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,1;1,2' ce, 35 wt, '35,30,20' rw, 1 so
  UNION ALL
  SELECT '2-2' st, '가운데 십자' nm, 'AREA' kd, 'MAP' an, '0,1;1,0;1,1;1,2;2,1' ce, 40 wt, '30,35,40' rw, 2 so
  UNION ALL
  SELECT '2-2' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 40 wt, '15,15,40' rw, 3 so
  UNION ALL
  SELECT '2-2' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 20 wt, '20,20,0' rw, 4 so
  UNION ALL
  SELECT '2-3' st, '앞줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2' ce, 30 wt, '30,20,10' rw, 1 so
  UNION ALL
  SELECT '2-3' st, '뒷줄' nm, 'AREA' kd, 'MAP' an, '2,0;2,1;2,2' ce, 40 wt, '10,20,40' rw, 2 so
  UNION ALL
  SELECT '2-3' st, '가운데 십자' nm, 'AREA' kd, 'MAP' an, '0,1;1,0;1,1;1,2;2,1' ce, 50 wt, '30,30,50' rw, 3 so
  UNION ALL
  SELECT '2-3' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 30 wt, '30,30,0' rw, 4 so
  UNION ALL
  SELECT '3-1' st, '앞 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,1;1,2' ce, 30 wt, '30,30,20' rw, 1 so
  UNION ALL
  SELECT '3-1' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 40 wt, '20,20,40' rw, 2 so
  UNION ALL
  SELECT '3-1' st, '테두리' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,2;2,0;2,1;2,2' ce, 40 wt, '20,20,40' rw, 3 so
  UNION ALL
  SELECT '3-1' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 30 wt, '30,30,0' rw, 4 so
  UNION ALL
  SELECT '3-2' st, '앞줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2' ce, 25 wt, '25,15,10' rw, 1 so
  UNION ALL
  SELECT '3-2' st, '뒷줄' nm, 'AREA' kd, 'MAP' an, '2,0;2,1;2,2' ce, 40 wt, '15,20,40' rw, 2 so
  UNION ALL
  SELECT '3-2' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 50 wt, '30,35,50' rw, 3 so
  UNION ALL
  SELECT '3-2' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 30 wt, '30,30,0' rw, 4 so
  UNION ALL
  SELECT '3-3' st, '테두리' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,2;2,0;2,1;2,2' ce, 40 wt, '30,30,40' rw, 1 so
  UNION ALL
  SELECT '3-3' st, '한가운데' nm, 'AREA' kd, 'MAP' an, '1,1' ce, 20 wt, '20,20,20' rw, 2 so
  UNION ALL
  SELECT '3-3' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 40 wt, '20,20,40' rw, 3 so
  UNION ALL
  SELECT '3-3' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 30 wt, '30,30,0' rw, 4 so
  UNION ALL
  SELECT '4-1' st, '테두리' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,2;2,0;2,1;2,2' ce, 45 wt, '35,35,45' rw, 1 so
  UNION ALL
  SELECT '4-1' st, '가운데 십자' nm, 'AREA' kd, 'MAP' an, '0,1;1,0;1,1;1,2;2,1' ce, 30 wt, '15,15,30' rw, 2 so
  UNION ALL
  SELECT '4-1' st, '한가운데' nm, 'AREA' kd, 'MAP' an, '1,1' ce, 25 wt, '10,10,25' rw, 3 so
  UNION ALL
  SELECT '4-1' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 40 wt, '40,40,0' rw, 4 so
  UNION ALL
  SELECT '4-2' st, '앞 두 줄' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,1;1,2' ce, 30 wt, '30,25,15' rw, 1 so
  UNION ALL
  SELECT '4-2' st, '뒤 두 줄' nm, 'AREA' kd, 'MAP' an, '1,0;1,1;1,2;2,0;2,1;2,2' ce, 40 wt, '10,20,40' rw, 2 so
  UNION ALL
  SELECT '4-2' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 45 wt, '20,20,45' rw, 3 so
  UNION ALL
  SELECT '4-2' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 40 wt, '40,35,0' rw, 4 so
  UNION ALL
  SELECT '4-3' st, '테두리' nm, 'AREA' kd, 'MAP' an, '0,0;0,1;0,2;1,0;1,2;2,0;2,1;2,2' ce, 40 wt, '30,30,40' rw, 1 so
  UNION ALL
  SELECT '4-3' st, '가운데 십자' nm, 'AREA' kd, 'MAP' an, '0,1;1,0;1,1;1,2;2,1' ce, 30 wt, '15,15,30' rw, 2 so
  UNION ALL
  SELECT '4-3' st, 'X자' nm, 'AREA' kd, 'MAP' an, '0,0;0,2;1,1;2,0;2,2' ce, 30 wt, '15,20,30' rw, 3 so
  UNION ALL
  SELECT '4-3' st, '판 뒤집기' nm, 'FLIP' kd, NULL an, NULL ce, 40 wt, '40,35,0' rw, 4 so
) v ON v.st = s.code
WHERE NOT EXISTS (SELECT 1 FROM battle_skills b WHERE b.monster_id = m.id);
