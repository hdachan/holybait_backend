-- 2026-11-26 내 공격 이펙트 7종 추가 (상점 '공격 이펙트' 칸·가방에 나옴)
-- 앞의 2026-11-25_items_effects.sql (6종) 다음에 실행. 서버 코드 변경 없음
-- 여러 번 실행해도 결과가 같음 (NOT EXISTS)
-- item_key = 앱 assets/images/effects/{item_key} → 이 그림이 든 새 앱이 나가야 미리보기가 보임
--   (예전 앱은 상점에 이름만 나오고 미리보기가 비어 있음. 오류는 아님)

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'ice_slash', '얼음 베기', NULL, 2200, NULL, 0, 7, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'ice_slash');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'triple_slash', '3연속 베기', NULL, 2200, NULL, 0, 8, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'triple_slash');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'holy_light', '성스러운 빛', NULL, 2200, NULL, 0, 9, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'holy_light');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'shadow_slash', '어둠 베기', NULL, 2200, NULL, 0, 10, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'shadow_slash');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'heart_pop', '하트 팡팡', NULL, 2200, NULL, 0, 11, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'heart_pop');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'meteor', '유성 낙하', NULL, 2200, NULL, 0, 12, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'meteor');

INSERT INTO items (type, item_key, name, description, price_krw, product_id, is_default, sort_order, is_active, created_at)
SELECT 'EFFECT', 'wind_slash', '바람 베기', NULL, 2200, NULL, 0, 13, 1, NOW() FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM items WHERE item_key = 'wind_slash');

-- 확인 (EFFECT 13줄)
SELECT id, item_key, name, price_krw, is_default, sort_order FROM items WHERE type = 'EFFECT' ORDER BY sort_order;
