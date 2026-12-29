-- 로그인 없이 둘러보기(게스트): users.provider 에 GUEST 추가
-- 지금 칸이 enum('APPLE','GOOGLE','KAKAO') 라서 GUEST 를 넣으면 실패함 → 새 서버를 올리기 전에 실행
-- 여러 번 실행해도 됨. 예전 서버도 그대로 동작함 (값 목록만 늘어남)
ALTER TABLE users MODIFY provider ENUM('APPLE','GOOGLE','KAKAO','GUEST') NOT NULL;

-- 확인
SHOW COLUMNS FROM users WHERE Field = 'provider';
