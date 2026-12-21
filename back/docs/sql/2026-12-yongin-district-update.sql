-- 용인 기관을 구 단위로 다시 분류 (EMP-FR-025, #156). 컬럼 변경은 없다(region varchar(20) 그대로).
-- 새 jar가 배포된 "뒤에" 실행한다. 옛 jar는 CHEOIN·SUJI·GIHEUNG을 읽지 못해 기관을 읽는 화면이 모두 실패한다.
-- 새 jar는 YONGIN(구 미확인)도 읽으므로 실행 전까지는 용인 기관이 "구 미확인"으로 보일 뿐이다.
-- 화면의 추천 규칙(front/src/components/admin/institutionRegion.js)과 같게 "용인시" 바로 다음 구 이름만 본다.

update institution set region = 'CHEOIN'
    where region = 'YONGIN'
      and (address like '경기 용인시 처인구%' or address like '경기도 용인시 처인구%' or address like '용인시 처인구%');
update institution set region = 'SUJI'
    where region = 'YONGIN'
      and (address like '경기 용인시 수지구%' or address like '경기도 용인시 수지구%' or address like '용인시 수지구%');
update institution set region = 'GIHEUNG'
    where region = 'YONGIN'
      and (address like '경기 용인시 기흥구%' or address like '경기도 용인시 기흥구%' or address like '용인시 기흥구%');

-- 확인: 지역별 수, 구를 찾지 못해 남은 용인 기관(관리자 화면에서 구를 고른다)
select region, count(*) from institution group by region;
select id, name, address from institution where region = 'YONGIN' order by name;

-- 이전 jar로 되돌려야 하면 되돌리기 전에 먼저 실행한다
-- update institution set region = 'YONGIN' where region in ('CHEOIN', 'SUJI', 'GIHEUNG');
