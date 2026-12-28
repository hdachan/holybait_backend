-- 2026-12-23 스테이지에서 나오는 조각을 모두 '홀리 조각'으로 (나이트·드래곤 캐릭터를 지워서)
-- 조각 확률(piece_chance)은 그대로. 아이템 '나이트 조각'·'드래곤 조각' 행과 이미 가진 조각은 그대로 둠
-- 여러 번 실행해도 안전함. 로컬 먼저, 운영은 그다음

-- 0) 바꾸기 전 보기
SELECT id, name, piece_chance, piece_keys FROM stages WHERE piece_keys IS NOT NULL ORDER BY id;

-- 1) 바꾸기
UPDATE stages SET piece_keys = 'piece_holy'
WHERE piece_keys IS NOT NULL AND piece_keys <> 'piece_holy';

-- 2) 확인 (모두 piece_holy)
SELECT id, name, piece_chance, piece_keys FROM stages WHERE piece_keys IS NOT NULL ORDER BY id;
