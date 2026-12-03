-- 개인 상담 신청 아이 여러 명(최대 3명)·희망 수업 일정 (SCR-010, FR-002, #130).
-- 운영 DB는 ddl-auto: validate라서 두 단계로 나눠 실행한다.
--   1단계: 새 jar 배포 전에 실행. 새 표·컬럼을 만들고 기존 아이 정보를 복사한다.
--          기존 아이 컬럼은 NULL 허용으로만 바꿔 두므로 지금 운영 중인 jar도 그대로 저장할 수 있다.
--   2단계: 새 jar 배포와 개인 상담 신청 확인이 끝난 뒤 실행. 배포 사이에 들어온 신청의 아이를 마저 옮기고
--          기존 아이 컬럼을 지운다(옮긴 뒤 바로 삭제, 사용자 결정 2026-12-03).
-- 기존 신청은 희망 일정이 NULL로 남는다(관리자 상세에서 항목을 빼고 보여 준다).

-- ===== 1단계 (배포 전) =====

create table personal_consultation_child (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    age_months integer,
    attends_daycare bit not null,
    birth_date date,
    gender varchar(10) not null,
    name varchar(50) not null,
    sort_order integer not null,
    consultation_id bigint not null,
    primary key (id)
) engine=InnoDB;

-- 상담 신청이 지워지면(보관 기간 파기, FR-023) 아이 정보도 함께 지운다
alter table personal_consultation_child add constraint fk_personal_consultation_child_consultation
    foreign key (consultation_id) references personal_consultation (id) on delete cascade;

-- 기관 상담 preferred_schedule과 같은 형태: "월·일 오후 4시 이후"
alter table personal_consultation add column preferred_schedule varchar(255) null;

insert into personal_consultation_child
    (created_at, updated_at, age_months, attends_daycare, birth_date, gender, name, sort_order, consultation_id)
select c.created_at, c.updated_at, p.child_age_months, p.attends_daycare, p.child_birth_date, p.child_gender,
       p.child_name, 0, p.id
from personal_consultation p
join consultation c on c.id = p.id;

-- 새 jar는 이 컬럼에 값을 넣지 않는다
alter table personal_consultation modify child_name varchar(50) null;
alter table personal_consultation modify child_gender varchar(10) null;
alter table personal_consultation modify attends_daycare bit null;

-- 확인: 두 값이 같아야 한다
select (select count(*) from personal_consultation) as consultations,
       (select count(*) from personal_consultation_child) as children;

-- ===== 2단계 (배포·확인 후) =====

-- 1단계와 배포 사이에 예전 jar로 들어온 신청(아이 행이 없는 것)만 옮긴다
insert into personal_consultation_child
    (created_at, updated_at, age_months, attends_daycare, birth_date, gender, name, sort_order, consultation_id)
select c.created_at, c.updated_at, p.child_age_months, p.attends_daycare, p.child_birth_date, p.child_gender,
       p.child_name, 0, p.id
from personal_consultation p
join consultation c on c.id = p.id
where p.child_name is not null
  and not exists (select 1 from personal_consultation_child ch where ch.consultation_id = p.id);

-- 확인: 0이어야 한다 (아이 행이 없는 신청)
select count(*) as without_child
from personal_consultation p
where not exists (select 1 from personal_consultation_child ch where ch.consultation_id = p.id);

alter table personal_consultation drop column child_name;
alter table personal_consultation drop column child_gender;
alter table personal_consultation drop column child_birth_date;
alter table personal_consultation drop column child_age_months;
alter table personal_consultation drop column attends_daycare;
