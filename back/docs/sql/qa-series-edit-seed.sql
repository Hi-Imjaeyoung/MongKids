-- [QA] 정기 수업 묶음 수정(EMP-FR-026, #139) 화면 확인용 가짜 데이터. 로컬 DB 전용, 운영에 넣지 않는다.
-- 대상(target)이 '[QA] 묶음' 으로 시작하는 정기 수업·회차만 만들고, 다시 실행하면 지우고 새로 만든다.
-- 기관은 로컬의 '[QA]' 가짜 기관, 직원은 임시직원1~5(id 6~10)를 쓴다. 기준일은 실행한 날(curdate()).
--
-- 시나리오 (수업 할당 > 전체 수업에서 해당 회차의 "묶음 수정")
--  A. [QA] 묶음A 기간  : 월·수 15:00–15:50, 3주 전 ~ +8주, 임시직원1
--     - 늘리기(최대 시작일 + 1년)·줄이기(어제까지). 지난 회차는 그대로
--     - 오늘 임시직원1 하루 시작 기록 → 오늘이 월·수면 오늘 회차는 "그대로 두는 수업"
--     - +2주 첫 회차에 수업 시작 기록 → 줄여도 남음
--  B. [QA] 묶음B 직원  : 화·목 10:00–10:50, 1주 전 ~ +10주, 임시직원2
--     - +1주 첫 회차는 한 회만 임시직원3으로 고친 상태 → 직원 변경 때 함께 바뀜
--     - 임시직원4는 +2주 첫 회차와 같은 시간(10:30–11:20)에 다른 수업 → 임시직원4로 바꾸면 겹침 거절
--  C. [QA] 묶음C 미정  : 금 13:00–13:50, 오늘 ~ +12주, 직원 미정 → 임시직원5로 바꾸기, 다시 미정으로

-- ───────── 지우기 (다시 실행할 때) ─────────
delete cs from class_start cs join class_session s on s.id = cs.class_session_id where s.target like '[QA] 묶음%';
delete from day_start where reason = '[QA] 묶음 수정 확인';
delete from class_session where target like '[QA] 묶음%';
delete from class_series where target like '[QA] 묶음%';

-- ───────── 묶음 ─────────
set @inst_a = (select id from institution where name = '[QA] 무지개태권도장');
set @inst_b = (select id from institution where name = '[QA] 숲속태권도장');
set @inst_c = (select id from institution where name = '[QA] 아이숲어린이집');
set @inst_x = (select id from institution where name = '[QA] 새싹키즈센터');

insert into class_series (institution_id, staff_id, target, class_type, days_of_week, start_time, end_time,
    first_date, last_date, created_at, updated_at)
values (@inst_a, 6, '[QA] 묶음A 기간', 'REGULAR', 'MONDAY,WEDNESDAY', '15:00', '15:50',
    curdate() - interval 21 day, curdate() + interval 56 day, now(6), now(6));
set @series_a = last_insert_id();
insert into class_series (institution_id, staff_id, target, class_type, days_of_week, start_time, end_time,
    first_date, last_date, created_at, updated_at)
values (@inst_b, 7, '[QA] 묶음B 직원', 'REGULAR', 'TUESDAY,THURSDAY', '10:00', '10:50',
    curdate() - interval 7 day, curdate() + interval 70 day, now(6), now(6));
set @series_b = last_insert_id();
insert into class_series (institution_id, staff_id, target, class_type, days_of_week, start_time, end_time,
    first_date, last_date, created_at, updated_at)
values (@inst_c, null, '[QA] 묶음C 미정', 'REGULAR', 'FRIDAY', '13:00', '13:50',
    curdate(), curdate() + interval 84 day, now(6), now(6));
set @series_c = last_insert_id();

-- ───────── 회차: 묶음 기간 안의 요일마다 1회 (관리자 반복 등록과 같은 결과) ─────────
insert into class_session (series_id, institution_id, staff_id, class_date, start_time, end_time, target,
    class_type, created_at, updated_at)
with recursive days as (
    select (select min(first_date) from class_series where id in (@series_a, @series_b, @series_c)) as d
    union all
    select d + interval 1 day from days
    where d < (select max(last_date) from class_series where id in (@series_a, @series_b, @series_c))
)
select se.id, se.institution_id, se.staff_id, days.d, se.start_time, se.end_time, se.target, se.class_type,
    now(6), now(6)
from class_series se
join days on days.d between se.first_date and se.last_date
    and find_in_set(upper(dayname(days.d)), se.days_of_week) > 0
where se.id in (@series_a, @series_b, @series_c);

-- B: +1주 첫 회차는 한 회만 임시직원3으로
update class_session set staff_id = 8
where series_id = @series_b and class_date = (
    select d from (select min(class_date) d from class_session
        where series_id = @series_b and class_date >= curdate() + interval 7 day) x);

-- B: 임시직원4의 겹치는 다른 수업 (+2주 첫 회차와 같은 날 10:30–11:20, 정기 수업 아님)
set @overlap_date = (select min(class_date) from class_session
    where series_id = @series_b and class_date >= curdate() + interval 14 day);
insert into class_session (series_id, institution_id, staff_id, class_date, start_time, end_time, target,
    class_type, created_at, updated_at)
values (null, @inst_x, 9, @overlap_date, '10:30', '11:20', '[QA] 묶음 겹침용', 'REGULAR', now(6), now(6));

-- A: +2주 첫 회차에 수업 시작 기록 (관리자 직접 등록, 확정)
set @recorded_id = (select id from class_session
    where series_id = @series_a and class_date >= curdate() + interval 14 day order by class_date limit 1);
insert into class_start (class_session_id, method, status, started_at, reason, processed_by, processed_at,
    created_at, updated_at)
values (@recorded_id, 'ADMIN', 'CONFIRMED', now(6), '[QA] 묶음 수정 확인', 1, now(6), now(6), now(6));

-- A: 오늘 임시직원1 하루 시작 기록 (관리자 직접 등록, 확정)
insert into day_start (staff_id, work_date, institution_id, method, status, checked_at, reason, processed_by,
    processed_at, created_at, updated_at)
values (6, curdate(), @inst_a, 'ADMIN', 'CONFIRMED', now(6), '[QA] 묶음 수정 확인', 1, now(6), now(6), now(6));

-- ───────── 확인 ─────────
select se.id, se.target, se.staff_id, se.first_date, se.last_date, count(s.id) as sessions,
    sum(s.class_date >= curdate()) as upcoming
from class_series se left join class_session s on s.series_id = se.id
where se.target like '[QA] 묶음%'
group by se.id order by se.id;
