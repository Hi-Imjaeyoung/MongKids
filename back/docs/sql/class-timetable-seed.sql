-- 몽키즈 수업시간표(바탕화면 "수업 시간표.jpg") → 정기 수업(class_series) + 회차(class_session) 등록.
-- 관리자 화면의 "기간·요일 반복 등록"과 같은 결과를 만든다: 묶음 1건 + 기간 안의 해당 요일마다 회차 1건, 회차는 series_id로 묶음을 가리킨다.
--
-- 기관 id는 몰라도 된다. 기관 "이름"으로 institution 테이블에서 찾는다.
-- 담당 직원은 비워 둔다(직원 미정). 등록 뒤 관리자 화면의 정기 수업 배정(EMP-FR-022)에서 묶음 단위로 배정한다.
--
-- 쓰는 법
-- 1. 아래 @first_date, @last_date(최대 1년), @biweekly_start(숲속초병설 화요일 격주 첫 수업일)를 실제 값으로 바꾼다.
-- 2. [사전 점검] 두 쿼리를 먼저 실행한다. 결과가 한 줄이라도 나오면 멈추고 기관 이름을 맞추거나 기관을 먼저 등록한다.
-- 3. [등록]을 실행하고 [확인] 결과를 본 뒤 commit (이상하면 rollback).

set @first_date     = '2026-12-03';  -- 시작일
set @last_date      = '2026-12-31';  -- 종료일
set @biweekly_start = '2026-12-08';  -- 숲속초병설 화요일 격주 첫 수업일 (화요일, 바꿀 것)

-- 시간표 원본 (요일 이름은 java.time.DayOfWeek 이름)
create temporary table tmp_timetable (
    institution_name varchar(100) not null,
    day_of_week varchar(10) not null,
    start_time time not null,
    end_time time not null,
    biweekly tinyint not null default 0,
    series_id bigint null
);

insert into tmp_timetable (institution_name, day_of_week, start_time, end_time, biweekly) values
    ('하늘샘어린이집',   'MONDAY',    '11:50', '12:20', 0),
    ('예빛어린이집',     'MONDAY',    '12:35', '13:05', 0),
    ('쌍용더플래티넘',   'MONDAY',    '14:40', '16:40', 0),
    ('도평초병설',       'MONDAY',    '15:50', '16:20', 0),
    ('숲속초병설',       'TUESDAY',   '09:00', '10:30', 1),
    ('성가정어린이집',   'TUESDAY',   '11:50', '12:20', 0),
    ('광주유치원',       'TUESDAY',   '13:00', '15:00', 0),
    ('꿈초롱어린이집',   'TUESDAY',   '15:30', '16:00', 0),
    ('토토리어린이집',   'WEDNESDAY', '12:00', '12:25', 0),
    ('광주유치원',       'WEDNESDAY', '13:00', '14:00', 0),
    ('광지원초병설',     'WEDNESDAY', '14:30', '15:00', 0),
    ('금호키즈스쿨',     'THURSDAY',  '11:50', '12:20', 0),
    ('꿈꾸는아이',       'THURSDAY',  '12:35', '13:05', 0),
    ('정평초병설',       'THURSDAY',  '13:20', '13:50', 0),
    ('망포유치원',       'THURSDAY',  '14:30', '15:00', 0),
    ('포도나무어린이집', 'THURSDAY',  '15:20', '15:50', 0),
    ('숲속초병설',       'FRIDAY',    '10:50', '11:20', 0),
    ('작은별어린이집',   'FRIDAY',    '12:00', '12:30', 0),
    ('상하초병설',       'FRIDAY',    '13:10', '13:40', 0),
    ('한국유치원',       'FRIDAY',    '14:20', '15:40', 0);

-- ───────── [사전 점검] ─────────
-- (1) institution에 없는 기관 이름 → 결과가 있으면 이름을 고치거나 기관을 먼저 등록
select distinct t.institution_name as missing_institution
from tmp_timetable t
left join institution i on i.name = t.institution_name
where i.id is null;

-- (2) 같은 이름의 기관이 여러 개 → 결과가 있으면 묶음이 중복으로 만들어지므로 멈춤
select i.name, count(*) as cnt, group_concat(i.id) as ids
from institution i
where i.name in (select institution_name from tmp_timetable)
group by i.name
having count(*) > 1;

-- 참고: 같은 기간에 이미 등록된 수업이 있는지 (중복 등록 방지용으로 눈으로 확인)
select i.name, count(*) as existing_sessions
from class_session cs
join institution i on i.id = cs.institution_id
where cs.class_date between @first_date and @last_date
  and i.name in (select institution_name from tmp_timetable)
group by i.name;

-- ───────── [등록] ─────────
start transaction;

set @now = now(6);

-- 정기 수업 묶음 (직원 미정)
insert into class_series (created_at, updated_at, class_type, days_of_week, start_time, end_time,
                          first_date, last_date, target, institution_id, staff_id)
select @now, @now, 'REGULAR', t.day_of_week, t.start_time, t.end_time,
       if(t.biweekly = 1, @biweekly_start, @first_date), @last_date, null, i.id, null
from tmp_timetable t
join institution i on i.name = t.institution_name;

-- 방금 만든 묶음 id를 시간표에 연결
update tmp_timetable t
join institution i on i.name = t.institution_name
join class_series s on s.institution_id = i.id
                   and s.days_of_week = t.day_of_week
                   and s.start_time = t.start_time
                   and s.created_at = @now
set t.series_id = s.id;

-- 회차: 기간 안의 해당 요일마다 1건 (격주는 @biweekly_start부터 14일 간격)
insert into class_session (created_at, updated_at, class_date, start_time, end_time, target,
                           institution_id, staff_id, class_type, series_id)
select @now, @now, d.dt, s.start_time, s.end_time, null, s.institution_id, null, 'REGULAR', s.id
from tmp_timetable t
join class_series s on s.id = t.series_id
join (
    select date(@first_date) + interval (a.n + b.n * 10 + c.n * 100) day as dt
    from (select 0 n union all select 1 union all select 2 union all select 3 union all select 4
          union all select 5 union all select 6 union all select 7 union all select 8 union all select 9) a
    cross join (select 0 n union all select 1 union all select 2 union all select 3 union all select 4
          union all select 5 union all select 6 union all select 7 union all select 8 union all select 9) b
    cross join (select 0 n union all select 1 union all select 2 union all select 3) c
) d on d.dt <= @last_date
   and elt(weekday(d.dt) + 1, 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY') = t.day_of_week
where t.biweekly = 0
   or (d.dt >= @biweekly_start and mod(datediff(d.dt, @biweekly_start), 14) = 0);

-- ───────── [확인] ─────────
-- 묶음 20건, 기관·요일별 회차 수와 첫·마지막 날짜
select i.name, s.days_of_week, s.start_time, s.end_time, count(cs.id) as sessions,
       min(cs.class_date) as first_class, max(cs.class_date) as last_class
from class_series s
join institution i on i.id = s.institution_id
left join class_session cs on cs.series_id = s.id
where s.created_at = @now
group by s.id
order by field(s.days_of_week, 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY'), s.start_time;

-- 결과가 맞으면 commit, 아니면 rollback
-- commit;
-- rollback;

drop temporary table tmp_timetable;
