-- 예시 후기(가상) 지우기. review-examples-hidden.sql로 넣은 데이터와 S3 reviews/sample/ 사진을 연결한 행을 모두 지운다.
-- 실제 고객 후기는 건드리지 않는다: 작성자가 예시 회원(provider_id 'sample-review-%')인 후기와, 키가 reviews/sample/인 사진 행만 대상이다.
--
-- 쓰는 법
-- 1. docs/deploy-checklist.md "운영 DB 조회"의 터널로 접속한다.
-- 2. 아래 "지우기 전 확인"을 먼저 실행해 건수를 본다. 예시 후기 20건, 예시 회원 20명이 기대값이다.
--    sample_images_on_real_reviews가 0이 아니면 실제 후기에 예시 사진이 붙어 있다는 뜻이다. 그 사진 행도 지운다.
-- 3. 트랜잭션 블록을 실행하고, 마지막 확인 결과가 모두 0이면 commit, 아니면 rollback.
-- 4. DB를 지운 뒤 S3 사진도 지운다 (DB 행이 남아 있으면 화면에 깨진 사진이 보인다).
--      aws s3 rm s3://mongkiz-photos-prod/reviews/sample/ --recursive

-- ===== 지우기 전 확인 =====
select
    (select count(*) from member where provider_id like 'sample-review-%') as sample_members,
    (select count(*) from review r join member m on m.id = r.member_id
     where m.provider_id like 'sample-review-%') as sample_reviews,
    (select count(*) from review_image ri join review r on r.id = ri.review_id join member m on m.id = r.member_id
     where m.provider_id like 'sample-review-%') as images_on_sample_reviews,
    (select count(*) from review_image ri join review r on r.id = ri.review_id join member m on m.id = r.member_id
     where ri.image_key like 'reviews/sample/%' and (m.provider_id is null or m.provider_id not like 'sample-review-%')) as sample_images_on_real_reviews;

-- ===== 지우기 =====
start transaction;

-- 1) 사진 행: 예시 후기의 사진 전부 + 어느 후기에 붙었든 reviews/sample/ 키
delete ri from review_image ri
join review r on r.id = ri.review_id
join member m on m.id = r.member_id
where m.provider_id like 'sample-review-%';

delete from review_image where image_key like 'reviews/sample/%';

-- 2) 예시 후기 (테스트 데이터라 soft delete가 아니라 행을 지운다)
delete r from review r
join member m on m.id = r.member_id
where m.provider_id like 'sample-review-%';

-- 3) 예시 회원
delete from member where provider_id like 'sample-review-%';

-- 확인: 모두 0이어야 한다
select
    (select count(*) from member where provider_id like 'sample-review-%') as sample_members,
    (select count(*) from review_image where image_key like 'reviews/sample/%') as sample_images;

-- 결과가 모두 0이면
commit;
-- 아니면 commit 대신
-- rollback;
