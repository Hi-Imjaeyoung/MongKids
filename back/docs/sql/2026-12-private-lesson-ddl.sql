-- 1:1 수업 수업비 관리 (EMP-FR-028, #158).
-- 운영 DB는 ddl-auto: validate라서 이 변경을 배포하기 전에 운영 RDS에 먼저 실행한다.
-- 새 테이블 하나만 추가하므로 지금 운영 중인 jar에도 영향이 없다.

create table private_lesson (
    id bigint not null auto_increment,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    child_name varchar(50) not null,
    count_adjustment integer not null,
    cycle_number integer not null,
    cycle_started_at datetime(6) not null,
    days_of_week varchar(70) not null,
    end_time time(0) not null,
    ended_at datetime(6),
    instructor_note varchar(1000),
    last_paid_at datetime(6),
    makeup_used bit not null,
    material_rental_used bit not null,
    monthly_fee integer not null,
    parent_request varchar(1000),
    start_date date not null,
    start_time time(0) not null,
    staff_id bigint not null,
    primary key (id)
) engine=InnoDB;

alter table private_lesson add constraint fk_private_lesson_staff foreign key (staff_id) references member (id);
