-- 예시 후기 20개 (docs/review-examples.md). 가상 후기다.
-- 모든 후기를 숨김 상태(hidden_at)로 넣는다. 숨긴 후기는 일반 조회에서 빠지고 관리자 후기 목록에만 보인다(FR-021).
-- 관리자 화면에서 숨김을 풀면 바로 공개되므로 숨김 해제를 누르지 않는다.
--
-- 쓰는 법
-- 1. 운영 DB에 넣을 때는 docs/deploy-checklist.md "운영 DB 조회"의 터널로 접속해 실행한다.
-- 2. 작성자는 예시 전용 회원 20명이다. provider_id가 'sample-review-NN'이라 실제 소셜 계정과 겹치지 않고 로그인할 수 없다.
--    이름은 후기 마스킹(FR-014) 결과가 예시 문서의 작성자 표기와 같도록 정했다. 이 회원들은 관리자 회원 목록(FR-022)에 보인다.
-- 3. 사진 36장은 사람·얼굴 없이 교구 도형과 "예시 사진" 글자만 그린 가상 이미지다 (가로·세로·정사각 섞음, 원본 비율 표시 확인용).
--    SQL 실행 전에 S3 버킷의 reviews/sample/ 아래에 올린다. 키는 reviews/sample/{파일 이름}이다 (sample-review-NN-K.jpg).
--      aws s3 cp <사진 폴더> s3://<버킷>/reviews/sample/ --recursive --content-type image/jpeg
-- 5. 사진을 지울 때: aws s3 rm s3://<버킷>/reviews/sample/ --recursive
-- 4. 지우는 법은 파일 맨 아래에 있다.

set names utf8mb4;

start transaction;

insert into member (provider, provider_id, name, sns_agreed, role, created_at, updated_at) values
('KAKAO', 'sample-review-01', '김민지', false, 'MEMBER', '2026-12-02 09:00:00', '2026-12-02 09:00:00'),
('KAKAO', 'sample-review-02', '이수현', false, 'MEMBER', '2026-12-01 09:00:00', '2026-12-01 09:00:00'),
('NAVER', 'sample-review-03', '박준호', false, 'MEMBER', '2026-11-29 09:00:00', '2026-11-29 09:00:00'),
('KAKAO', 'sample-review-04', '최유리', false, 'MEMBER', '2026-11-27 09:00:00', '2026-11-27 09:00:00'),
('NAVER', 'sample-review-05', '정하늘', false, 'MEMBER', '2026-11-25 09:00:00', '2026-11-25 09:00:00'),
('KAKAO', 'sample-review-06', '강솔', false, 'MEMBER', '2026-11-23 09:00:00', '2026-11-23 09:00:00'),
('KAKAO', 'sample-review-07', '조은비', false, 'MEMBER', '2026-11-21 09:00:00', '2026-11-21 09:00:00'),
('NAVER', 'sample-review-08', '윤서연', false, 'MEMBER', '2026-11-19 09:00:00', '2026-11-19 09:00:00'),
('KAKAO', 'sample-review-09', '장민호', false, 'MEMBER', '2026-11-17 09:00:00', '2026-11-17 09:00:00'),
('KAKAO', 'sample-review-10', '임지훈', false, 'MEMBER', '2026-11-14 09:00:00', '2026-11-14 09:00:00'),
('NAVER', 'sample-review-11', '한예린', false, 'MEMBER', '2026-11-12 09:00:00', '2026-11-12 09:00:00'),
('KAKAO', 'sample-review-12', '오지민', false, 'MEMBER', '2026-11-10 09:00:00', '2026-11-10 09:00:00'),
('KAKAO', 'sample-review-13', '서동현', false, 'MEMBER', '2026-11-07 09:00:00', '2026-11-07 09:00:00'),
('NAVER', 'sample-review-14', '신율', false, 'MEMBER', '2026-11-05 09:00:00', '2026-11-05 09:00:00'),
('KAKAO', 'sample-review-15', '권나래', false, 'MEMBER', '2026-11-03 09:00:00', '2026-11-03 09:00:00'),
('KAKAO', 'sample-review-16', '황보람', false, 'MEMBER', '2026-10-31 09:00:00', '2026-10-31 09:00:00'),
('NAVER', 'sample-review-17', '안소희', false, 'MEMBER', '2026-10-28 09:00:00', '2026-10-28 09:00:00'),
('KAKAO', 'sample-review-18', '송다은', false, 'MEMBER', '2026-10-24 09:00:00', '2026-10-24 09:00:00'),
('KAKAO', 'sample-review-19', '유진우', false, 'MEMBER', '2026-10-21 09:00:00', '2026-10-21 09:00:00'),
('NAVER', 'sample-review-20', '봄', false, 'MEMBER', '2026-10-17 09:00:00', '2026-10-17 09:00:00');

insert into review (member_id, satisfaction, content, reply_content, replied_at, hidden_at, created_at, updated_at)
select m.id, v.satisfaction, v.content, v.reply_content,
       case when v.reply_content is null then null else v.created_at + interval 1 day end,
       now(6), v.created_at, v.created_at
from (
    select 'sample-review-01' as provider_id, 5 as satisfaction, timestamp '2026-12-02 14:20:00' as created_at,
           '원장으로서 체육 업체를 여러 곳 겪어 봤는데, 몽키즈는 수업 전에 교구 안전 점검을 먼저 하시는 모습이 인상적이었어요. 매달 계획안도 미리 보내 주셔서 학부모님께 안내하기 편합니다. 이번 달 테마 수업은 "숲속 동물 친구들"이었는데, 아이들이 하루 종일 토끼처럼 뛰고 다녔어요. 선생님들도 함께 즐거워했습니다.' as content,
           '원장님, 늘 믿고 맡겨 주셔서 감사합니다. 다음 테마도 아이들이 즐겁게 참여할 수 있도록 준비하겠습니다!' as reply_content
    union all select 'sample-review-02', 5, timestamp '2026-12-01 19:05:00',
           '다섯 살 아들이 낯을 많이 가려서 걱정했는데, 상어쌤이 첫날 공 놀이로 자연스럽게 다가와 주셨어요. 3주째인 지금은 수업 날만 기다립니다. 거실이 좁은데도 그 공간에 맞게 활동을 짜 주셔서 좋았어요.',
           null
    union all select 'sample-review-03', 4, timestamp '2026-11-29 21:40:00',
           '태권도장 유아반에 체육 수업을 따로 넣었는데 아이들 반응이 좋아요. 도복 입고 하는 기술 수업과 달리 놀이처럼 몸을 쓰니 저학년 아이들 집중도가 확실히 올라갔습니다. 다만 도장 일정 때문에 수업 시간을 한 번 바꿨는데, 조율에 이틀 정도 걸린 점이 조금 아쉬웠어요.',
           '소중한 의견 감사합니다. 일정 변경 요청은 더 빠르게 답변드릴 수 있도록 개선하겠습니다.'
    union all select 'sample-review-04', 5, timestamp '2026-11-27 16:10:00',
           '발달이 조금 느린 아이라 일반 체육 수업은 엄두를 못 냈어요. 토끼쌤이 아이 속도에 맞춰 한 동작씩 기다려 주시는 게 느껴졌습니다. 처음엔 평균대 위에 올라가지도 못했는데 이번 주에는 혼자 끝까지 건넜어요. 집에 와서 자랑을 얼마나 하던지요.',
           '아이가 해낸 순간을 함께할 수 있어 저희도 정말 기뻤습니다. 앞으로도 천천히, 꾸준히 함께하겠습니다.'
    union all select 'sample-review-05', 5, timestamp '2026-11-25 11:30:00',
           '가을 운동회를 맡겼습니다. 원아 80명에 학부모님까지 150명 가까이 모였는데 진행이 매끄러웠어요. 몽키쌤이 레크리에이션을 이끄시니 부모님들까지 신나게 참여하셨습니다. 장소가 실외라 날씨가 걱정이었는데 비 올 때 대안까지 미리 준비해 주셔서 안심됐어요.',
           '큰 행사를 믿고 맡겨 주셔서 감사합니다. 아이들과 부모님 모두 즐거우셨다니 다행입니다!'
    union all select 'sample-review-06', 5, timestamp '2026-11-23 17:45:00',
           '유치원 담임입니다. 같은 교구로 4세반과 6세반 난이도를 다르게 하시는 게 신기했어요. 6세 아이들은 시간 재기 경쟁으로, 4세 아이들은 따라 하기 놀이로 진행하시더라고요. 수업 끝나고 짧게 피드백까지 주셔서 도움이 많이 됩니다.',
           null
    union all select 'sample-review-07', 4, timestamp '2026-11-21 20:15:00',
           '일곱 살 딸이 줄넘기를 못 해서 시작했어요. 한 달 만에 연속 10개를 넘었습니다! 수업 자체는 아주 만족하고, 수업 후에 집에서 해 볼 만한 놀이를 조금 더 알려 주시면 좋겠어요.',
           '연속 10개 축하드려요! 말씀해 주신 집에서 하는 놀이 안내는 다음 수업부터 짧게 정리해 드리겠습니다.'
    union all select 'sample-review-08', 5, timestamp '2026-11-19 13:25:00',
           '어린이집 영아반(만 1~2세)도 수업이 될까 반신반의했는데 고래쌤이 정말 잘 이끌어 주셨어요. 소리 나는 공과 터널 놀이로 아기들이 기어가고 굴러가고, 우는 아이 한 명 없이 끝났습니다. 영아 전담 선생님이 계셔서 안심이에요.',
           null
    union all select 'sample-review-09', 5, timestamp '2026-11-17 15:50:00',
           '복지센터에서 가족 체육 프로그램을 1회 진행했습니다. 참여 연령이 4세부터 초등 고학년까지 섞여 있었는데, 형제자매가 함께할 수 있는 활동으로 구성해 주셔서 모두 즐거워했어요. 사전 협의 때 센터 강당 크기와 바닥 재질까지 꼼꼼히 확인하셨습니다.',
           '다양한 연령이 함께한 뜻깊은 시간이었습니다. 다음 프로그램도 언제든 문의 주세요.'
    union all select 'sample-review-10', 3, timestamp '2026-11-14 22:05:00',
           '수업 내용은 괜찮았어요. 아이도 재미있어했고요. 다만 첫 수업 날 선생님이 15분 정도 늦게 오셔서 수업 시간이 짧아졌어요. 미리 연락은 주셨지만 보강 일정이 바로 안내되지 않아 아쉬웠습니다.',
           '불편을 드려 죄송합니다. 늦어진 시간만큼 보강 일정을 바로 안내드렸어야 했는데 그러지 못했습니다. 담당 강사와 함께 다시 연락드리겠습니다.'
    union all select 'sample-review-11', 5, timestamp '2026-11-12 18:35:00',
           '자폐 스펙트럼이 있는 아이예요. 소리와 접촉에 예민해서 수업 전에 미리 상담을 길게 했는데, 그 내용을 그대로 반영해 주셨어요. 큰 소리를 내는 활동은 빼고, 시작과 끝을 항상 같은 순서로 해 주셔서 아이가 편안해합니다.',
           null
    union all select 'sample-review-12', 5, timestamp '2026-11-10 12:40:00',
           '두 달마다 테마가 바뀌니 아이들이 질리지 않아요. 지난번 "바다 탐험대" 때는 교실에 파란 천을 깔고 물고기를 잡는 놀이를 했는데, 아이들이 집에 가서도 그 얘기만 했다고 학부모님들께 연락을 많이 받았습니다.',
           null
    union all select 'sample-review-13', 4, timestamp '2026-11-07 20:55:00',
           '도장 공간이 좁은 편인데도 동선을 잘 짜 주셔서 안전하게 진행됐어요. 아이들 반응도 좋습니다. 원래 수업 시간 앞뒤로 준비와 정리 시간이 조금 더 필요해서 그 부분만 미리 협의하면 더 좋을 것 같아요.',
           null
    union all select 'sample-review-14', 5, timestamp '2026-11-05 21:10:00',
           '쌍둥이 형제를 함께 수업받고 있어요. 둘이 성향이 완전히 다른데, 한 명은 경쟁 놀이로, 한 명은 협동 놀이로 동기를 주시는 걸 보고 감탄했습니다. 둘 다 체육 시간을 제일 좋아하게 됐어요.',
           '두 아이 모두 즐겁게 참여해 주어 고맙습니다. 형제가 함께 성장하는 모습을 계속 응원할게요!'
    union all select 'sample-review-15', 5, timestamp '2026-11-03 10:20:00',
           '어린이집 연합 체육대회를 처음 열었는데, 견적 상담부터 당일 진행까지 한 분이 끝까지 챙겨 주셔서 편했어요. 기관이 셋이라 아이들이 섞여서 어수선할까 걱정했는데, 팀 색깔 조끼로 나눠 주셔서 깔끔했습니다.',
           null
    union all select 'sample-review-16', 4, timestamp '2026-10-31 16:30:00',
           '전체적으로 만족합니다. 아이들이 매주 체육 시간만 기다려요. 반별로 수업 사진을 조금 더 많이 보내 주시면 학부모 공지에 활용하기 좋을 것 같습니다.',
           null
    union all select 'sample-review-17', 5, timestamp '2026-10-28 19:45:00',
           '여섯 살 딸이 몸 쓰는 걸 싫어해서 시작했는데, 지금은 수업 날 아침부터 운동복을 입고 기다려요. 방문 수업이라 이동이 없으니 둘째 키우는 입장에서 정말 편합니다.',
           null
    union all select 'sample-review-18', 5, timestamp '2026-10-24 11:15:00',
           '1년째 함께하고 있습니다. 강사님이 바뀌어도 수업 질이 똑같다는 게 가장 큰 장점이에요. 대표님이 직접 강사 교육을 하신다더니 그 말이 맞는 것 같습니다. 학부모 만족도 조사에서도 체육 수업 점수가 제일 높게 나왔어요.',
           '1년 동안 함께해 주셔서 진심으로 감사드립니다. 앞으로도 변함없는 수업으로 보답하겠습니다.'
    union all select 'sample-review-19', 5, timestamp '2026-10-21 20:30:00',
           '다운증후군이 있는 아들이 근력이 약해서 시작했어요. 매번 수업 후에 오늘 어떤 동작을 했고 어디가 좋아졌는지 알려 주셔서 변화를 눈으로 확인할 수 있어요. 계단을 혼자 오르게 된 날 정말 울컥했습니다.',
           null
    union all select 'sample-review-20', 4, timestamp '2026-10-17 15:00:00',
           '작은 가정 어린이집이라 인원이 적은데도 성의 있게 수업해 주셔서 감사해요. 교구가 다양해서 아이들이 매번 새로워합니다. 오전 시간대 수업이 조금 더 열리면 좋겠어요.',
           null
) v
join member m on m.provider_id = v.provider_id;

-- 예시 사진 36장. 키는 reviews/sample/review-NN-K.jpg, sort_order는 0부터(0이 대표 사진).
-- 이 SQL보다 먼저 S3에 같은 키로 사진을 올려야 화면에 보인다 (맨 위 "쓰는 법" 3).
insert into review_image (review_id, image_key, sort_order, created_at, updated_at)
select r.id, concat('reviews/sample/', m.provider_id, '-', p.k, '.jpg'), p.k - 1, r.created_at, r.created_at
from (
    select 'sample-review-01' as provider_id, 3 as cnt
    union all select 'sample-review-02', 2
    union all select 'sample-review-04', 1
    union all select 'sample-review-05', 5
    union all select 'sample-review-07', 1
    union all select 'sample-review-08', 4
    union all select 'sample-review-09', 2
    union all select 'sample-review-12', 2
    union all select 'sample-review-13', 1
    union all select 'sample-review-14', 3
    union all select 'sample-review-15', 4
    union all select 'sample-review-17', 1
    union all select 'sample-review-18', 5
    union all select 'sample-review-19', 2
) c
join (select 1 as k union all select 2 union all select 3 union all select 4 union all select 5) p on p.k <= c.cnt
join member m on m.provider_id = c.provider_id
join review r on r.member_id = m.id;

-- 확인: 후기 20건 모두 hidden_at이 있고, 사진은 36장이어야 한다.
select count(*) as total, sum(r.hidden_at is not null) as hidden,
       (select count(*) from review_image ri join review r2 on r2.id = ri.review_id join member m2 on m2.id = r2.member_id
        where m2.provider_id like 'sample-review-%') as images
from review r join member m on m.id = r.member_id
where m.provider_id like 'sample-review-%';

commit;

-- ===== 지우는 법 =====
-- review-examples-delete.sql을 쓴다 (확인 쿼리·S3 삭제 명령 포함). 아래는 요약이다.
-- delete ri from review_image ri join review r on r.id = ri.review_id join member m on m.id = r.member_id where m.provider_id like 'sample-review-%';
-- delete r from review r join member m on m.id = r.member_id where m.provider_id like 'sample-review-%';
-- delete from member where provider_id like 'sample-review-%';
