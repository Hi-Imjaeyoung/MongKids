-- 기관 지역 (EMP-FR-025, #137). 관리자 기관 표·미정 수업 배정의 지역 탭으로 거르는 데 쓴다.
-- 운영 DB는 ddl-auto: validate라서 이 변경을 배포하기 전에 운영 RDS에 먼저 실행한다.
-- 기본값 'OTHER'가 있어 지금 운영 중인 jar의 저장(region 없이 insert)도 그대로 동작한다.
-- 지역은 시 단위(동탄은 화성, 사용자 결정 2026-12-07). 화면은 같은 규칙으로 주소에서 지역을 추천한다
-- (front/src/components/admin/institutionRegion.js).

-- 1. 컬럼 추가
alter table institution
    add column region varchar(20) not null default 'OTHER';

-- 2. 기존 기관을 주소 앞부분(시·도 + 시)으로 채움. 카카오 검색 주소는 "경기 용인시 수지구 …" 형식이다.
--    시·도 없이 "용인시 …"로 시작하는 주소도 같은 시로 본다. 맞추지 못한 기관은 'OTHER'로 남는다.
--    광주는 "광주시"로만 맞춰 광주광역시("광주 북구 …", "광주광역시 …")는 'OTHER'
update institution set region = 'YONGIN'
    where address like '경기 용인시%' or address like '경기도 용인시%' or address like '용인시%';
update institution set region = 'SUWON'
    where address like '경기 수원시%' or address like '경기도 수원시%' or address like '수원시%';
update institution set region = 'SEONGNAM'
    where address like '경기 성남시%' or address like '경기도 성남시%' or address like '성남시%';
update institution set region = 'HWASEONG'
    where address like '경기 화성시%' or address like '경기도 화성시%' or address like '화성시%';
update institution set region = 'OSAN'
    where address like '경기 오산시%' or address like '경기도 오산시%' or address like '오산시%';
update institution set region = 'PYEONGTAEK'
    where address like '경기 평택시%' or address like '경기도 평택시%' or address like '평택시%';
update institution set region = 'GWANGJU'
    where address like '경기 광주시%' or address like '경기도 광주시%' or address like '광주시%';

-- 3. 확인: 지역별 수, 'OTHER'로 남은 기관은 관리자 화면에서 지역을 확인·수정한다
select region, count(*) from institution group by region;
select id, name, address from institution where region = 'OTHER' order by name;
