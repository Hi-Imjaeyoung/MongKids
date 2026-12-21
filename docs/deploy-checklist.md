# 배포 후 점검 체크리스트

정적 웹 호스팅(S3 + CloudFront, NFR-004)으로 배포한 뒤 확인할 항목이다. 프론트(S3)와 백엔드(API)가 한 도메인 뒤에서 함께 동작해야 하는 부분을 다룬다.
로컬에서는 Vite 프록시(`front/vite.config.js`)가 같은 출처와 Host 전달을 맡았고, 운영에서는 이 일을 CloudFront와 백엔드 설정이 대신한다.

`{도메인}`은 서비스 도메인 `mongkiz.com`으로 바꿔 읽는다.

## 운영 리소스

2026-10-22 프론트 정적 배포 기준. 비밀값(액세스 키 등)은 여기에 적지 않는다.

| 구분 | 값 |
|---|---|
| 도메인 | `mongkiz.com` (외부 등록업체, 네임서버는 Route 53 호스팅 영역) |
| 인증서 | ACM `us-east-1`, `mongkiz.com` + `www.mongkiz.com`, DNS 검증 |
| 프론트 버킷 | S3 `mongkiz-front-prod` (`ap-northeast-2`, 퍼블릭 차단, OAC로 CloudFront만 읽기) |
| CloudFront | 배포 `E1AWEJNTIYBX5U` (`d14t42trjr34p1.cloudfront.net`), 기본 루트 객체 `index.html` |
| CloudFront Function | `mongkiz-spa-router` (기본 동작 Viewer Request): `www.mongkiz.com` → `https://mongkiz.com` 301, 확장자 없는 경로 → `/index.html` |
| DNS | `mongkiz.com`, `www.mongkiz.com` A/AAAA 별칭 → CloudFront |
| 메일 DNS | `mongkiz.com` MX `10 aspmx.daum.net.` (Daum 메일, `official@mongkiz.com`). 네임서버 이전 때 빠져 수신이 끊겼다가 2026-10-28 추가. 네임서버·호스팅 영역을 다시 옮길 때 메일 레코드도 함께 옮긴다 |

2026-10-22 백엔드 배포 기준 (EC2 1대 + Caddy, RDS). 리전은 모두 `ap-northeast-2`.

| 구분 | 값 |
|---|---|
| 서버 | EC2 `i-01a62a936805035e1` (`mongkiz-back`, t4g.small, AL2023 arm64, gp3 20GB), Elastic IP `13.125.26.176` |
| 오리진 도메인 | `origin.mongkiz.com` A → EIP. Caddy가 Let's Encrypt 인증서로 443을 받고 `127.0.0.1:8080`(Spring Boot)으로 넘긴다 ([back/deploy/Caddyfile](../back/deploy/Caddyfile)) |
| 오리진 보호 | CloudFront가 붙이는 `X-Origin-Verify` 헤더가 없으면 Caddy가 403. 값은 Parameter Store `ORIGIN_VERIFY` |
| 접속 | SSH 없음(22 닫힘). SSM Session Manager로만 접속 |
| 보안 그룹 | `mongkiz-back-sg`(80/443 전체), `mongkiz-db-sg`(3306은 `mongkiz-back-sg`에서만) |
| DB | RDS `mongkiz-prod` (MariaDB 11.8.9, db.t4g.micro, 단일 AZ, gp3 20GB, 비공개, 암호화, 삭제 방지, 백업 7일), 파라미터 그룹 `mongkiz-mariadb118`(utf8mb4). TLS 필수(`require_secure_transport=ON`)라서 `DB_URL`에 `sslMode=verify-full` + RDS CA 번들(`/opt/mongkiz/rds-global-bundle.pem`) |
| 사진 버킷 | S3 `mongkiz-photos-prod` (퍼블릭 차단, CORS `PUT`) |
| 사진 CloudFront | 배포 `E21JTPP1GUA4UD` (`d3vc95fih5p9fq.cloudfront.net`, OAC). 기존 배포에 경로를 붙이지 않는다: 키 접두사 `reviews/`가 프론트 경로 `/reviews`와 겹친다 |
| 배포 jar | S3 `mongkiz-back-artifacts/releases/{sha}.jar` (30일 뒤 만료) |
| 환경 변수 | Parameter Store `/mongkiz/prod/*`. 서비스가 시작할 때마다 `load-env.sh`가 `/run/mongkiz/back.env`로 옮긴다 |
| IAM | 인스턴스 역할 `mongkiz-back-ec2`, GitHub OIDC 역할 `mongkiz-github-back-deploy` |

> 처음에는 계정이 AWS 무료 플랜이라 RDS 백업 보관을 1일로 만들었다. 2026-10-22 유료 플랜으로 바꾼 뒤 7일로 늘렸다.

### 운영 DB 조회

RDS는 비공개로 둔다. 로컬 DB 프로그램(DBeaver, HeidiSQL 등)으로 조회할 때는 SSM 포트 포워딩 터널을 쓴다. EC2를 거쳐 내 PC의 `127.0.0.1:13306`을 RDS 3306에 잇는 방식이라, 보안 그룹이나 퍼블릭 설정을 바꾸지 않고 IP가 바뀌어도 그대로 쓸 수 있다.

1. 준비(1회): AWS CLI v2와 [Session Manager 플러그인](https://docs.aws.amazon.com/systems-manager/latest/userguide/install-plugin-windows.html)을 설치한다. IAM 사용자에게 `ssm:StartSession` 권한이 있어야 한다.
2. 터널 열기: 터미널을 새로 열고 아래 명령을 실행한 뒤 창을 둔다. `Waiting for connections...`가 나오면 준비된 것이다.
   ```bash
   aws ssm start-session --target i-01a62a936805035e1 \
     --document-name AWS-StartPortForwardingSessionToRemoteHost \
     --parameters "host=mongkiz-prod.cta02ii4kjp5.ap-northeast-2.rds.amazonaws.com,portNumber=3306,localPortNumber=13306"
   ```
3. DB 프로그램 연결 설정

   | 항목 | 값 |
   |---|---|
   | 호스트 / 포트 | `127.0.0.1` / `13306` |
   | 사용자 / DB | `jaeyoung` / `mongkids` |
   | 비밀번호 | Parameter Store `/mongkiz/db-users/jaeyoung` (SecureString) |
   | SSL | 켜기. 인증서(호스트명) 검증은 끈다. 접속 주소가 `127.0.0.1`이라 인증서의 호스트명과 다르다. 연결은 그대로 암호화된다 |

4. 다 쓰면 터널 창에서 `Ctrl+C`로 닫는다.

SQL 파일을 명령줄로 실행할 때 (Git Bash, 터널을 연 채로)

```bash
export MYSQL_PWD=$(MSYS_NO_PATHCONV=1 aws ssm get-parameter --name /mongkiz/db-users/jaeyoung --with-decryption --query Parameter.Value --output text)
mariadb --ssl --skip-ssl-verify-server-cert -h 127.0.0.1 -P 13306 -u jaeyoung mongkids < 파일.sql
unset MYSQL_PWD
```

- Git Bash는 `/`로 시작하는 인자를 Windows 경로로 바꾼다. `MSYS_NO_PATHCONV=1`이 없으면 `ParameterNotFound`가 나고, 빈 비밀번호로 접속해 `Access denied ... (using password: NO)`가 난다.

- `jaeyoung`은 `mongkids` 전체 권한 계정이다. 테이블·컬럼을 바꾸면 다음 배포에서 `validate`가 실패하므로 스키마 변경은 배포 절차에 맞춰 적용한다. 상담 신청 등 개인정보(FR-023)가 든 조회 결과는 파일로 내보내거나 공유하지 않는다.
- 설치 없이 쿼리 몇 개만 볼 때는 EC2 Session Manager 세션에서 `mariadb` 클라이언트를 쓴다 ([back/docs/database.md](../back/docs/database.md)).
- 터널을 쓸 수 없을 때만 RDS를 잠깐 퍼블릭으로 연다. `mongkiz-db-sg`에 내 IP `/32` 규칙을 추가하고 `--publicly-accessible`을 켠 뒤, 작업이 끝나면 둘 다 바로 되돌린다.

### 재배포

프론트 배포는 `main`에 `front/**` 변경이 반영되면 GitHub Actions(`.github/workflows/front.yml`)가 아래와 같은 순서로 실행한다. 직접 배포해야 할 때(`front/`에서 `npm run build` 후):

```bash
aws s3 sync dist/ s3://mongkiz-front-prod --delete --exclude index.html --exclude robots.txt --exclude sitemap.xml --cache-control "public,max-age=31536000,immutable"
for file in index.html robots.txt sitemap.xml; do aws s3 cp "dist/$file" "s3://mongkiz-front-prod/$file" --cache-control "no-cache"; done
aws cloudfront create-invalidation --distribution-id E1AWEJNTIYBX5U --paths "/index.html" "/robots.txt" "/sitemap.xml"
```

백엔드 배포는 `main`에 `back/**` 변경(`back/docs/**` 제외)이 반영되면 GitHub Actions(`.github/workflows/back.yml`)가 jar를 S3에 올리고, SSM으로 서버의 `/opt/mongkiz/deploy.sh {sha}`를 실행한다. `deploy.sh`는 jar 교체 → 재시작 → `/actuator/health` 확인 순서로 진행하고, 실패하면 직전 jar로 되돌린다. 직접 배포해야 할 때(`back/`에서 `./gradlew build` 후):

```bash
aws s3 cp build/libs/mongkids-0.0.1-SNAPSHOT.jar s3://mongkiz-back-artifacts/releases/{sha}.jar
aws ssm send-command --instance-ids i-01a62a936805035e1 --document-name AWS-RunShellScript \
  --parameters 'commands=["/opt/mongkiz/deploy.sh {sha}"]'
# 롤백: 이전 sha로 같은 명령 (서버 /opt/mongkiz/releases/에 최근 5개 보관)
# 로그: SSM 세션에서 journalctl -u mongkiz-back -f
```

- 운영 DB는 `ddl-auto: validate`다. Entity에 컬럼·테이블을 추가하면 배포 **전에** RDS에 `ALTER`/`CREATE`를 먼저 적용해야 기동한다 ([back/docs/database.md](../back/docs/database.md#ddl-auto-정책)).
- 서버 설정 원본은 [back/deploy/](../back/deploy/)에 있다. 바꾸면 서버의 `/etc/caddy/Caddyfile`, `/etc/systemd/system/*.service`, `/opt/mongkiz/*.sh`에 직접 반영해야 한다 (자동 배포는 jar만 바꾼다).

## A. CloudFront 경로 구성 (같은 출처 유지)

프론트 `src/api/client.js`는 상대 경로와 `credentials: 'same-origin'`으로 요청한다. 인증 쿠키도 같은 도메인에서 주고받아야 한다.

- [x] 기본 동작(`*`) → S3 오리진 (프론트 `dist/`)
- [x] `/api/*`, `/oauth2/*`, `/login/oauth2/*` → 백엔드 오리진 `mongkiz-back-origin`(`origin.mongkiz.com`, HTTPS only, 커스텀 헤더 `X-Origin-Verify`) (2026-10-22)
- [x] 백엔드 동작의 허용 메서드: GET, HEAD, OPTIONS, PUT, POST, PATCH, DELETE (로그아웃이 `POST`)
- [x] 백엔드 동작의 캐시 정책: `CachingDisabled`
- [x] 백엔드 동작의 오리진 요청 정책: 쿠키·쿼리 문자열·헤더 전체 전달. Host는 빼고 넘긴다(`AllViewerExceptHostHeader`). 서비스 도메인은 Caddy가 `X-Forwarded-Host`로 넘긴다 (B 참고)
  - 로그인 중 OAuth2 인가 요청(state)은 세션 쿠키(`JSESSIONID`)에 보관된다. 쿠키가 전달되지 않으면 `authorization_request_not_found`로 로그인이 실패한다.
  - 콜백의 `code`, `state` 쿼리 문자열도 전달되어야 한다.
- [x] 사용자 지정 오류 응답(403/404 → `index.html`)은 넣지 않는다
  - 이 설정은 배포 전체에 적용된다. 넣으면 API가 보낸 403/404(`M002`, `C002`) JSON이 HTML로 바뀐다.
  - 라우팅을 도입했으므로(`/news`, `/news/{id}` 등) SPA 폴백은 CloudFront Function 등으로 S3 기본 동작에만 적용한다 (확장자 없는 경로 → `/index.html`). → `mongkiz-spa-router`로 적용
  - 백엔드 경로 동작을 추가할 때 이 Function을 연결하지 않는다 (`/api/...`도 확장자가 없어 `index.html`로 바뀐다).
- [x] `/news/1`을 주소창에 직접 입력·새로고침해도 화면이 뜬다 (2026-10-22, 없는 정적 파일은 403 유지)

## B. 백엔드 redirect_uri / 프로토콜

`redirect-uri: "{baseUrl}/login/oauth2/code/{registrationId}"`의 `{baseUrl}`은 요청의 Host와 프로토콜로 만들어진다.

- [x] `{baseUrl}`이 `https://{도메인}`으로 만들어지는지 확인 (2026-10-22, 카카오·네이버 모두 `redirect_uri=https://mongkiz.com/login/oauth2/code/{kakao|naver}`, `JSESSIONID`는 `Secure; HttpOnly; SameSite=Lax`)
  - 확인 방법: `https://{도메인}/oauth2/authorization/kakao` 응답(302) Location의 `redirect_uri` 값
- [x] prod에 `server.forward-headers-strategy: framework` 설정 (`X-Forwarded-*` 반영)
- [x] 적용한 방식: CloudFront는 Host를 넘기지 않고(`AllViewerExceptHostHeader`, 오리진 인증서가 `origin.mongkiz.com`이라서), Caddy가 `X-Forwarded-Proto: https`, `X-Forwarded-Host: mongkiz.com`, `X-Forwarded-Port: 443`을 덮어써서 넘긴다. 앱은 `127.0.0.1`에만 열려 있어 이 헤더를 위조할 수 있는 경로가 없다.
  - 안 될 때 대안: `application-prod.yml`에서 redirect-uri를 `https://{도메인}/login/oauth2/code/{registrationId}`로 고정
- [ ] 로그인 성공/실패 후 `https://{도메인}/`로 돌아오는지 확인
  - `login-success-url: /`, `login-failure-url: /?loginError=true`는 상대 경로라서 콜백이 들어온 도메인 기준으로 이동한다. 콜백이 백엔드 도메인으로 바로 가면 백엔드 `/`에 핸들러가 없어 `C002`가 난다(로컬에서 겪은 문제와 같은 원인).

## C. 인증 쿠키

- [ ] `access_token` 쿠키가 `Secure; HttpOnly; SameSite=Lax; Path=/`로 발급된다 (`app.auth.cookie-secure: true`, prod profile)
- [ ] 로그인 후 `JSESSIONID`가 남아 있지 않다 (성공 시 세션 무효화)

## D. 개발자 콘솔

운영은 사업자 계정의 카카오·네이버 앱 키를 쓴다 (2026-10-22 교체, Parameter Store `KAKAO_*`, `NAVER_*`). 로컬 `.env`의 키와 다를 수 있다.

- [x] 카카오: 플랫폼 > Web 사이트 도메인에 `https://{도메인}` 등록 (2026-10-22, 사용자)
- [x] 카카오: Redirect URI `https://{도메인}/login/oauth2/code/kakao` 등록 (2026-10-22, 사용자)
- [ ] 카카오: 동의항목 `profile_nickname` 설정 확인
- [x] 네이버: 서비스 URL `https://{도메인}`, Callback URL `https://{도메인}/login/oauth2/code/naver` 등록 (2026-10-22, 사용자)
- [ ] 네이버: 앱이 "개발 중"이면 등록된 테스트 계정만 로그인된다. 공개 전에 검수를 요청한다.
- [ ] 로컬 개발용 URI(`http://localhost:5173/login/oauth2/code/{kakao|naver}`)는 그대로 둔다
- [ ] 회원 탈퇴(FR-028, #54) 본인 확인용 Redirect URI 등록 (사용자): 카카오 `.../login/oauth2/code/kakao-withdraw`, 네이버 Callback URL `.../login/oauth2/code/naver-withdraw`. 운영(`https://{도메인}`)과 로컬(`http://localhost:5173`) 모두. 운영 키 앱과 로컬 키 앱이 다르면 앱마다 등록한다 → [L](#l-회원-탈퇴-scr-025-fr-028-54)

## E. 운영 환경 변수

저장소에 커밋하지 않는다. Parameter Store `/mongkiz/prod/{이름}`에만 둔다 (비밀값은 SecureString).

- [x] `SPRING_PROFILES_ACTIVE=prod`
- [x] `KAKAO_CLIENT_ID`, `KAKAO_CLIENT_SECRET`, `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET` (사용자가 직접 입력)
- [x] `JWT_SECRET` (로컬과 다른 값, 생성 후 바로 저장)
- [x] `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
- [x] `AWS_S3_BUCKET`, `AWS_REGION`, `STORAGE_PUBLIC_BASE_URL` (자격 증명은 인스턴스 역할)
- [x] `ORIGIN_VERIFY` (CloudFront 오리진 커스텀 헤더와 같은 값)
- [x] `MAIL_FROM`, `MAIL_ADMIN_TO` = `official@mongkiz.com` (2026-12-03, 개인 상담 관리자 요약 메일, 아래 Q. 둘 중 하나라도 없으면 메일만 보내지 않고 기동은 된다)
- [x] `GA_PROPERTY_ID`, `GA_CLIENT_EMAIL`, `GA_PRIVATE_KEY`(SecureString) (관리자 대시보드 방문자 수, 아래 R. 하나라도 없으면 방문자 칸만 비고 기동은 된다) — 2026-12-21 등록
- 운영 DB 스키마를 처음 만들 때만 `SPRING_JPA_HIBERNATE_DDL_AUTO=update`를 넣고 기동한 뒤 지웠다 (2026-10-22)

## F. 정적 파일 캐시

- [x] `index.html`은 `Cache-Control: no-cache`
- [x] `robots.txt`·`sitemap.xml`도 `no-cache` (파일 이름이 그대로라 장기 캐시하면 수정이 반영되지 않음, NFR-006)
- [x] 해시가 붙은 `assets/*`는 장기 캐시 (`max-age=31536000, immutable`)
- [ ] 배포 후 `/index.html`·`/robots.txt`·`/sitemap.xml` 무효화(invalidation) (첫 배포는 캐시가 없어 생략, 재배포부터 매번)

## G. 기능 점검 시나리오 (FR-018)

카카오·네이버 각각 확인한다.

> 2026-10-22 카카오 점검 완료(사용자, 운영 DB에 카카오 회원 1명). 네이버는 운영 DB에 회원이 없어 아직 점검 전이다.

- [ ] 로그인 모달 → 소셜 로그인 → `https://{도메인}/`로 복귀 → 헤더가 로그인 상태
- [ ] 새로고침 후에도 로그인 유지
- [ ] 로그아웃 → 헤더가 비로그인 상태, `GET /api/v1/members/me`가 401 JSON
- [ ] 동의 화면에서 취소 → `/?loginError=true`로 복귀
- [ ] 첫 로그인 시 회원 생성, 같은 계정으로 다시 로그인하면 같은 회원 (DB 확인)

## H. 게시물·연구소 글 사진 저장소 (FR-008)

사진은 브라우저가 Presigned URL로 S3에 직접 올리고(`PUT`), 백엔드는 URL 발급과 `HeadObject`로 확인만 한다.

- [x] 사진용 S3 버킷 생성, 퍼블릭 액세스 차단 유지 (읽기는 CloudFront로만) — `mongkiz-photos-prod`
- [x] 버킷 CORS: `PUT`을 `https://{도메인}`과 `http://localhost:5173`에서 허용, 허용 헤더 `Content-Type`
- [x] 백엔드 IAM 권한: 버킷의 `posts/*`, `reviews/*`에 `s3:PutObject`(URL 서명용), `s3:GetObject`(`HeadObject`)
- [x] 백엔드 IAM 권한에 `lab/*` 추가 (연구소 사진 경로 분리, 2026-10-24). 빠지면 연구소 사진 업로드가 S3에서 403, 저장은 `P003`
- [x] 사진 전용 CloudFront(OAC) `E21JTPP1GUA4UD`, `STORAGE_PUBLIC_BASE_URL=https://d3vc95fih5p9fq.cloudfront.net`
- [x] 수명 주기 규칙 검토: 당분간 사진을 지우지 않기로 결정 ([ADR-002](adr/ADR-002-s3-orphan-photo-cleanup.md) 현상 유지). 업로드만 하고 저장하지 않았거나 수정·삭제로 빠진 사진은 남는다
- [ ] 작성 화면에서 사진 여러 장 업로드 → 목록 대표 사진·상세 갤러리 표시 → 수정으로 사진 교체 → 삭제 (업로드·표시는 확인 2026-10-27, 수정·삭제 남음)
- [x] 몽키즈 연구소(`/lab/write`)도 같은 흐름 확인. 업로드 URL은 `/api/v1/lab-posts/image-upload-urls`, 키는 `lab/*` (`lab_post_image`)
- [ ] 21장, 10MB 초과, 이미지가 아닌 파일은 거부된다
- [x] 후기(`/reviews`) 사진도 같은 흐름 확인 (`reviews/*` 키, 최대 5장)

## I. 신규 상담 건수 SSE (FR-005, [ADR-004](adr/ADR-004-admin-web-notification-transport.md))

관리자 브라우저가 `GET /api/v1/admin/consultations/new-count/stream`에 연결을 열어 두고 건수 이벤트를 받는다. 경로는 CloudFront → Caddy → Spring Boot다.

- [x] CloudFront `mongkiz-back-origin`: `OriginReadTimeout` 30초, `OriginKeepaliveTimeout` 5초 (2026-10-26, `aws cloudfront get-distribution-config`로 확인). 서버 하트비트 15초는 이 30초보다 짧게 잡은 값이다. 제한 시간을 줄이면 하트비트도 함께 줄인다
- [x] Caddy가 `text/event-stream` 응답을 버퍼링 없이 흘려보내는지 (2026-10-26, 사용자): 배포 뒤 관리자로 로그인해 DevTools Network → 구독 요청의 EventStream에 초기 `new-count`가 바로 보인다
- [x] 연결이 30초 넘게 유지된다 (2026-10-26, 사용자) (15초마다 `ping` 주석). 끊기면 `EventSource`가 3초 뒤 다시 연결한다
- [x] 다른 브라우저(비로그인)로 상담 신청 → 관리자 헤더 "관리자" 링크와 상담 신청 탭 배지가 새로고침 없이 늘어난다. 처리 상태를 바꾸면 줄어든다 (2026-10-26, 사용자)
- [ ] 재배포 뒤 배지가 자동으로 다시 연결된다 (로컬 재시작으로는 확인, 운영은 다음 백엔드 배포 때). 초기 몇 주 동안 애플리케이션 로그에서 끊김·재연결 빈도를 본다

## J. 도메인 메일 (`official@mongkiz.com`, Daum 메일)

네임서버가 Route 53이라 가비아 DNS 설정은 쓰이지 않는다. 메일 레코드는 Route 53 호스팅 영역 `Z08923271RXL4OJ3104JD`에 둔다.

- [x] MX `mongkiz.com` → `10 aspmx.daum.net.` (2026-10-28, 네임서버 이전 때 빠져 10-22부터 수신이 끊겼던 것을 복구)
- [x] `nslookup -type=MX mongkiz.com 8.8.8.8`에 `aspmx.daum.net`이 보인다 (2026-10-28)
- [x] 외부 메일에서 `official@mongkiz.com`으로 보낸 메일이 도착한다 (2026-10-28, 사용자)
- [ ] 가비아 DNS에 있던 SPF(`v=spf1 ...`)·DKIM·DMARC TXT를 확인하고 Route 53에 옮긴다. 없으면 `official@mongkiz.com`에서 보낸 메일이 스팸함으로 갈 수 있다
- [ ] 네임서버·호스팅 영역을 다시 바꿀 때 MX·메일 TXT를 먼저 옮기고 바꾼다

## K. 근태 수업 시작·종료 체크 (EMP-SCR-001, #61)

병합하면 백엔드가 `validate`로 기동하므로 아래 1~2를 **병합 전에** 끝낸다.

- [x] 1. 운영 RDS에 `back/docs/sql/attendance-ddl.sql` 실행 (위 "운영 DB 조회"의 터널). 테이블 6개(`institution`, `class_session`, `class_start`, `class_start_attempt`, `class_end`, `class_end_image`) — 2026-10-29 적용, 6개 테이블 확인
- [x] 2. 백엔드 IAM 권한에 사진 버킷 `attendance/*`의 `s3:PutObject`, `s3:GetObject` 추가. 빠지면 수업 사진 업로드가 S3에서 403, 저장은 `E010` — 2026-10-29 적용
- [ ] 3. (#63 이후: 관리자 화면 "기관 위치"·"수업 할당"에서 등록 → [M](#m-근태-관리자-화면-emp-scr-006-63)) 실제 기관·좌표·수업을 `back/docs/sql/attendance-seed.sql` 형식으로 넣는다. 직원은 관리자 화면 "회원·직원 권한"에서 먼저 지정. 좌표는 기관 출입구 쪽을 소수점 6자리까지
- [ ] 4. 직원 계정으로 로그인 → 헤더 "수업 체크" → `/attendance`에 오늘 수업이 보인다
- [ ] 5. 실제 휴대폰(아이폰 Safari, 안드로이드 Chrome, 삼성 인터넷): 기관 안에서 시작 확정, 기관에서 떨어진 곳에서 거리 안내 → 수동 등록, 위치 권한 거부·위치 꺼짐 안내
- [x] 6. 수업 종료 사진 여러 장 업로드 → 종료 완료 → 수업 기록 정정(사진 빼기·추가) — 2026-10-30 확인 (K-1 9)
- [ ] 7. 관리자 승인·반려는 #63 이후 관리자 화면 "수업 시작 승인"에서 확인. 그 전에는 API로 확인: `GET /api/v1/admin/attendance/pending-starts`, `POST .../classes/{id}/start/approve|reject`

### K-1. 사용자 직접 테스트 (배포 후)

실제 기관 시드를 넣기 전에, 테스트 계정 하나에 테스터가 직접 갈 수 있는 장소를 기관으로 할당해 위치 판정이 정확한지와 기능 전체를 직접 확인한다.

준비 (운영 DB 터널, `attendance-seed.sql` 형식)
- [x] 1. 테스트 계정을 정해 관리자 화면 "회원·직원 권한"에서 직원으로 지정하고 `member.id`를 확인한다
- [x] 2. 테스트 기관을 넣는다. 테스터가 갈 수 있는 곳(사무실·집 등)의 출입구 좌표를 지도에서 소수점 6자리까지 찍는다. 이름은 `[테스트]`로 시작해 실제 기관과 구분한다
- [x] 3. 그 계정에 오늘 수업을 3개 이상 할당한다(위치 확정, 수동 등록, 반려 후 재확인용). RDS 시간대가 KST가 아닐 수 있으니 `curdate()` 대신 날짜를 `'2026-10-30'`처럼 직접 쓴다

위치 정확성 (휴대폰 GPS 켜고, 실외 또는 창가에서)
- [x] 4. 기관 좌표 지점에서 "수업 시작" → 시작 확정. 화면·DB의 거리가 실제(0m 근처)와 크게 다르지 않은지 본다 — 2026-10-29 건물 안에서 16m(정확도 21m)·38m(24m)로 확정
- [x] 5. 지도로 잰 150~300m 떨어진 곳에서 시도 → 반경 밖 안내. 화면 거리와 지도 거리 차이를 적어 둔다 (오차가 50m를 넘기면 반경 100m 재검토) — 다가가며 594 → 332 → 171 → 168m 모두 거절, 오판정 없음. 두 테스트 기관 사이 거리(약 1.6km)도 1571m로 맞음
- [ ] 6. 경계 근처(80~120m)와 실내 깊은 곳에서도 시도해 판정이 흔들리는지 본다 — 실내는 확정됨, 80~120m 구간은 시도 기록 없음
- [x] 7. 시도 기록을 DB에서 확인: `select attempted_at, latitude, longitude, accuracy, distance_meters, within_radius from class_start_attempt where member_id = ? order by id;` 정확도(`accuracy`)가 큰 시도가 오판정과 겹치는지 본다 — 18건 확인. 정확도는 대부분 14~52m, 큰 값(116m, 185m)도 거리로 거절돼 오판정 없음. 결론: 반경 100m 유지

기능
- [ ] 8. 반경 밖 → 수동 등록(사유) → 승인 대기, 관리자 API로 반려 → 목록에 `반려` → 기관에서 다시 위치 확인 → 시작 확정
- [x] 9. 시작 특이사항 저장, 수업 종료(사진 여러 장) → 종료 완료, 당일 정정(사진 빼기·추가·메모 수정) — 2026-10-30 수업 시작부터 정정까지 정상. 수업 종료 제출이 오래 걸린 건 휴대폰이 3G 회선이라 사진 업로드가 느렸던 것으로, 기능 문제 아님
- [ ] 10. 위치 권한 거부, 휴대폰 위치 끔 상태에서 안내 화면이 맞게 나오는지 (기기별: 아이폰 Safari, 안드로이드 Chrome, 삼성 인터넷)
- [ ] 11. 다른 계정(일반 회원)으로는 헤더 "수업 체크"가 안 보이고 `/attendance` 접근 시 직원 아님 안내

정리
- [ ] 12. 결과(기기, 장소, 화면 거리 vs 지도 거리, 정확도)를 진행 로그(`docs/progress/` 그 주 파일)에 남기고, 테스트 기관·수업·기록을 지운다 (`class_end_image` → `class_end` → `class_start` → `class_start_attempt` → `class_session` → `institution` 순서, S3 `attendance/` 테스트 사진도 삭제). 테스트 계정 직원 권한이 필요 없으면 회수

### K-2. 하루 단위 수업 시작·종료 (EMP-FR-020, #94)

병합하면 백엔드가 `validate`로 기동하고 새 테이블이 없으면 기동에 실패하므로 1을 **병합 전에** 끝낸다. 기존 수업 단위 테이블은 그대로 둔다.

- [x] 1. 운영 RDS에 `back/docs/sql/2026-11-day-attendance-ddl.sql` 실행 (위 "운영 DB 조회"의 터널). 테이블 5개(`day_start`, `day_end`, `day_end_image`, `day_end_note`, `day_check_attempt`) — 2026-11-18 적용(사용자)
- [ ] 2. 배포 후 직원 계정: 오늘 하루 카드에 첫·마지막 기관이 보이고, 첫 기관에서 "현재 위치로 수업 시작" → 수업 중
- [ ] 3. 마지막 기관에서 "현재 위치로 수업 종료" → 반경 안 안내 → 사진 여러 장·기관별 특이사항 제출 → 수업 종료 → 당일 정정
- [ ] 4. 반경 밖 종료 → 사유 적어 수동 등록 → 관리자 "승인 대기"에서 종료 승인·반려, 반려되면 직원이 다시 제출
- [ ] 5. 하루 단위 적용 전 날짜는 내 수업 기록·관리자 수업 기록에서 기존 기록이 읽기 전용으로 보인다
- [ ] 6. 테스트 기록 정리: `day_end_note`·`day_end_image` → `day_end` → `day_start` → `day_check_attempt` 순서, S3 `attendance/` 테스트 사진도 삭제


## L. 회원 탈퇴 (SCR-025, FR-028, #54)

병합 전
- [x] 네이버 운영 앱 "제공 정보"에 이메일·휴대전화번호 추가 (2026-10-30, 사용자. 기존 회원은 다음 로그인 때 추가 동의 화면)
- 카카오 이메일·휴대폰 번호: 순서를 바꾸면 카카오 로그인 전체가 KOE205로 실패한다
  - [x] 비즈 앱 전환, 동의항목 `account_email`·`phone_number` 필수로 켜기 (로컬·운영 앱, 2026-11-03, 사용자)
  - [x] `application.yml` 카카오 scope 추가 (`feature/kakao-email-phone`, 병합 전)
  - [ ] 카카오 심사 통과 확인 (사용자)
  - [ ] 로컬 카카오 로그인: 동의 화면에 이메일·전화번호 표시, `member`에 `010…` 번호·이메일 저장
  - [ ] 병합·배포 후 운영 카카오 로그인 확인 (기존 회원은 다음 로그인 때 추가 동의 화면)
- [x] (2026-10-30 적용, `provider_id` NULL 허용·`uk_member_provider` 유지 확인) 운영 RDS에 [`back/docs/sql/member-withdraw-ddl.sql`](../back/docs/sql/member-withdraw-ddl.sql) 실행 (`member.provider_id` NULL 허용). `validate` 기동이라 먼저 적용하지 않으면 새 jar가 뜨지 않는다
- [ ] 카카오·네이버 콘솔에 `/login/oauth2/code/{kakao|naver}-withdraw` Redirect URI 등록 ([D](#d-개발자-콘솔))

배포 후 (탈퇴해도 되는 테스트 계정으로)
- [ ] `/oauth2/authorization/kakao-withdraw` 302의 `Location`에 `prompt=login`, `redirect_uri=https://{도메인}/login/oauth2/code/kakao-withdraw`. 네이버는 `auth_type=reauthenticate`
- [ ] `/me`에서 탈퇴 → 소셜 로그인 화면이 다시 뜨는지 → 홈으로 이동해 완료 모달, 로그아웃 상태
- [ ] 카카오: 내 카카오계정 > 연결된 서비스에서 몽키즈가 빠졌는지. 네이버: 네이버ID > 이력 관리 > 연결된 서비스에서 빠졌는지
- [ ] DB: 그 회원 행의 `name`="탈퇴 회원", `provider_id`·`email`·`phone` NULL, `deleted_at` 기록
- [ ] 같은 계정으로 다시 로그인하면 새 `member.id`로 가입되고, 탈퇴 전에 쓴 후기·댓글 작성자는 "탈퇴 회원"
- [ ] 다른 소셜 계정으로 본인 확인하면 "가입한 계정으로 확인" 안내가 나오고 탈퇴되지 않는지, 재로그인을 취소하면 취소 안내가 나오는지
- [ ] 직원·관리자 계정은 탈퇴 버튼 대신 안내

## M. 근태 관리자 화면 (EMP-SCR-006, #63)

새 테이블은 없다(운영 DDL 불필요). 지도는 카카오맵([ADR-007](adr/ADR-007-map-api-provider.md))이고 키는 프론트 빌드에 들어간다.

- [x] 1. (2026-11-02 사용자, 운영 키 앱 "몽키즈유아체육"에서 카카오맵 활성화, `https://mongkiz.com` 등록 확인. 활성화 전에는 SDK가 403 `disabled OPEN_MAP_AND_LOCAL service`) 카카오 개발자 콘솔: 카카오맵 활성화(계정의 첫 활성화 앱이어야 무료 제공량, "카카오맵 무료 쿼터" 확인), JavaScript 키의 Web 사이트 도메인에 `https://mongkiz.com`과 `http://localhost:5173` 등록 (사용자)
- [ ] 2. 로컬: `front/.env.local`에 `VITE_KAKAO_MAP_KEY=<JavaScript 키>` (커밋 안 함, `*.local`은 gitignore). 키가 없으면 지도 대신 위도·경도 직접 입력으로 동작한다
- [x] 3. 운영 빌드: GitHub Actions `front.yml`의 `npm run build`가 저장소 Variables `VITE_KAKAO_MAP_KEY`를 넘긴다(2026-11-02 반영). 값은 사용자가 `gh variable set VITE_KAKAO_MAP_KEY`로 등록. 값이 없으면 운영은 위도·경도 직접 입력으로 동작
- [ ] 4. 관리자 로그인 → `/admin` "기관 위치": 주소로 찾기 → 핀 끌어 보정 → 저장. 삭제는 M-1(#109)
- [ ] 5. "수업 할당": 기간·요일로 등록 → 목록에 날짜별 수업. 같은 직원 시간 겹침은 거절. 기록 있는 수업은 수정·삭제 불가
- [ ] 6. 직원 계정으로 기관 반경 안에서 수업 시작 → 시작 확정 (등록한 좌표로 판정되는지)
- [ ] 7. 직원 수동 등록 → "수업 시작 승인" 배지·목록 → 승인 / 반려(사유) → 직원 화면에 반려 사유
- [ ] 8. "수업 기록": 기간·직원·상태 필터, 종료 사진·특이사항 보기, 시작 전 수업 직접 등록
- [ ] 9. 모바일 폭(390px)에서 메뉴·목록·승인 화면 확인
- [ ] 10. #61 시드로 넣은 기관·수업은 일반 데이터로 그대로 쓰고, 좌표가 맞는지 "기관 위치"에서 지도로 다시 확인한다

## M-1. 기관 삭제 연쇄 삭제 (EMP-FR-012, #109)

DDL 변경 없음. 사진 S3 삭제에 새 권한이 필요하다.

병합 전
- [ ] 1. 백엔드 IAM 권한에 사진 버킷 `attendance/*`의 `s3:DeleteObject` 추가 (사용자). 빠지면 기관 삭제는 되지만 사진 객체가 S3에 남고 로그에 "수업 사진 …장을 S3에서 지우지 못했습니다"가 찍힌다

배포 후
- [ ] 2. 관리자 `/admin` "기관" 표 → 수업·기록이 있는 테스트 기관 줄의 "삭제" → 확인 화면의 수(수업·하루 기록·특이사항·사진)를 확인하고 동의 체크 → 삭제. 목록·수업 할당·수업 기록에서 사라지는지
- [ ] 3. 기관 등록·수정 모달: 배경을 눌러도 닫히지 않고, ✕·취소·Esc로 닫힘
- [ ] 4. 서버 로그에 S3 삭제 실패 경고가 없는지, S3 콘솔에서 지운 사진 키가 없어졌는지

## N. 회의록 2026-11-05 반영 (견적 신청 FR-031, 후기 유형·현장 사진 분류 삭제)

운영 DDL: [`back/docs/sql/2026-11-05-homepage-ddl.sql`](../back/docs/sql/2026-11-05-homepage-ddl.sql). 1단계는 지금 운영 jar와 새 jar 모두에서 안전하다.

병합 전
- [x] (2026-11-05 적용, 사용자) 운영 RDS에 1단계 실행: `quote_consultation` 생성, `post.category` EVENT → GENERAL, `review.type` FREE_TRIAL → CLASS와 기본값 'CLASS'. `validate` 기동이라 테이블이 없으면 새 jar가 뜨지 않고, EVENT 게시물이 남아 있으면 목록 조회가 실패한다
- [x] (2026-11-05, 사용자) 확인: `select count(*) from post where category = 'EVENT';`, `select type, count(*) from review group by type;`

배포 후
- [x] (2026-11-05, 사용자) `/programs/sportsday` → "운동회 견적 요청" 제출 → 접수 완료, 관리자 화면 신규 배지 +1
- [x] (2026-11-05, 사용자. 별도 견적 메뉴 없이 현행 유지 결정) `/admin` 상담 신청 "견적" 필터 → 상세에 행사 일정·장소·참여 대상·인원·희망 프로그램
- [x] (2026-11-05, 사용자) `/reviews` 후기 작성·수정 (`type` 없이 저장)
- [x] (2026-11-05, 사용자) `/news` 탭에 "현장 사진" 없음, 옮긴 게시물이 "게시글"로 보임
- [x] (2026-11-05 적용, 사용자) 2단계 실행: `review.type` 컬럼 삭제, `idx_review_created_at` 생성. 운영에는 `idx_review_type_created_at` 인덱스가 원래 없었다
- [x] 프론트 후기 저장 요청에서 `type: 'CLASS'`(`DEFAULT_REVIEW_TYPE`) 제거 (2026-11-05, `feature/remove-review-type`). 서버가 `type`을 무시하므로 2단계 전후 언제 배포해도 된다

## M-2. 직원 미정 수업 (EMP-FR-021, #114)

병합 전 (백엔드가 `validate`로 기동한다. 새 jar는 직원 없이 저장하므로 DDL이 먼저여야 한다)
- [x] 1. (2026-11-24 적용, 사용자) 운영 RDS에 [`back/docs/sql/2026-11-unassigned-class-session-ddl.sql`](../back/docs/sql/2026-11-unassigned-class-session-ddl.sql) 실행 (`class_session.staff_id` NULL 허용) — 사용자. NULL 허용만 하므로 지금 운영 중인 jar에도 영향이 없다

배포 후
- [ ] 2. 관리자 "수업 할당" → 수업 등록에서 담당 직원 "나중에 배정 (미정)"으로 등록 → 목록 직원 칸 "미정", 직원 필터 "직원 미정"
- [ ] 3. 미정 수업 고르기 → 직원 골라 "직원 배정" → 그 직원 수업 체크 화면에 보이는지. 겹치는 수업을 고르면 아무것도 배정되지 않는지
- [ ] 4. "기관" 표의 "미배정 N회", "근무 캘린더" 주간 "미정" 줄 → 칸 → 그날 미정 수업에서 배정, 월간 "미정 N개"

## M-3. 수업 유형 정기 / 행사·특별활동 (EMP-FR-004, #110)

병합 전 (백엔드가 `validate`로 기동한다)
- [x] 1. (2026-11-24 적용, 사용자) 운영 RDS에 [`back/docs/sql/2026-11-class-type-ddl.sql`](../back/docs/sql/2026-11-class-type-ddl.sql) 실행 (`class_session.class_type` 추가, 기본값 `REGULAR`) — 사용자. 기본값이 있어 지금 운영 중인 jar에도 영향이 없다. 없으면 새 jar가 기동하지 못한다

배포 후
- [ ] 2. 관리자 "수업 할당" → 수업 등록에서 수업 유형 "행사·특별활동" → 목록에 "행사" 태그. 기존 수업은 정기 수업
- [ ] 3. "근무 캘린더" 주간 칸 "행사 N", 월간 날짜 줄 "행사 N"·직원별 합계 정기/행사·특별활동 열, 하루 근무 상세 수업 목록 "행사" 태그

## M-4. 정기 수업 묶음 담당 직원 추천 (EMP-SCR-007, EMP-FR-022~024, #125, [ADR-010](adr/ADR-010-travel-time-route-api.md))

병합 전 (백엔드가 `validate`로 기동한다. 새 jar는 `class_series`·`travel_time`·`class_session.series_id`가 있어야 기동한다)
- [x] 1. (2026-12-03 적용, 사용자) 운영 RDS에 [`back/docs/sql/2026-11-class-series-ddl.sql`](../back/docs/sql/2026-11-class-series-ddl.sql) 실행 — 사용자. 새 테이블 두 개와 NULL 허용 컬럼만 추가하므로 지금 운영 중인 jar에도 영향이 없다
- [x] 2. (2026-12-03 Parameter Store 등록, 사용자. 지금은 `String` → SecureString으로 다시 만들기 남음) 카카오 개발자 콘솔에서 카카오모빌리티 길찾기 API 사용 설정, REST API 키(JavaScript 키 아님. JavaScript 키를 넣으면 401 `KA Header is required but neither os nor origin field is given`)를 Parameter Store `/mongkiz/prod/KAKAO_MOBILITY_REST_KEY`(SecureString)에 등록, 값을 바꾸면 `mongkiz-back` 재시작 — 사용자. 로컬은 `back/.env`의 `KAKAO_MOBILITY_REST_KEY`. 없으면 기동은 되고 추천만 502 `E022`. 이때 가격 페이지(developers.kakaomobility.com/price/)에서 무료 쿼터·무료 조건을 확인하고, 콘솔 설정 외에 별도 사용 권한 신청이 필요한지 본다(ADR-010 후속 작업)

배포 후
- [ ] 3. 관리자 "수업 할당" → "미정 수업 배정" → 직원 미정으로 반복 등록한 묶음이 보이는지 (정기 수업 기능 전에 등록한 수업은 안 나옴)
- [ ] 4. 묶음을 고르면 추천 직원 순위(주 평균 수업 수 → 추가 이동)·앞뒤 수업 이동 시간, 배정 불가 직원 사유가 나오는지. 처음 조회한 이동 시간이 실제 길찾기와 비슷한지
- [ ] 5. "OO님에게 N회 배정" → 오늘 이후 미정 회차만 그 직원에게 들어가고, 지난 미정 회차는 그대로인지
- [ ] 6. 반복 등록 기간 제한 → 최대 2년으로 바뀌어 M-4-1에서 확인

## M-4-1. 정기 수업 기간 최대 2년 (EMP-FR-004·024·026, #157)

DDL·설정 변경 없음. 이미 등록한 정기 수업의 기간은 바뀌지 않는다.
- [ ] 1. 수업 할당 → 수업 등록: 기간 아래에 "첫날부터 최대 2년" 안내가 나오고, 2년을 넘는 날짜는 등록되지 않는지. 주 5일 2년이면 예정 횟수가 약 520회로 나오는지(예전 화면은 401회에서 멈춤)
- [ ] 2. 정기 수업 묶음 수정: 마지막 날을 시작일부터 2년까지 고를 수 있고, 확인 창의 만들 수업 수가 맞는지

## M-5. 기관 지역 (EMP-FR-025, #137)

병합 전 (백엔드가 `validate`로 기동한다. 새 jar는 `institution.region`이 있어야 기동한다)
- [x] 1. (2026-12-07 적용, 사용자) 운영 RDS에 [`back/docs/sql/2026-12-institution-region-ddl.sql`](../back/docs/sql/2026-12-institution-region-ddl.sql) 실행 — 사용자. 컬럼 추가(기본값 `OTHER`) 뒤 기존 기관을 주소로 채우고, 끝의 `select`로 지역별 수와 `OTHER`로 남은 기관을 확인. 기본값이 있어 지금 운영 중인 jar에도 영향이 없다

배포 후
- [ ] 2. 관리자 "기관" → 지역 탭(전체 + 8개, 탭마다 수)으로 걸러지는지, 기관 이름 아래 지역이 보이는지. `그 외` 탭에 남은 기관은 수정에서 지역을 확인·변경
- [ ] 3. 새 기관 등록: 장소·주소를 고르면 지역이 자동으로 골라지고, 직접 바꾼 뒤에는 주소를 바꿔도 그대로인지. 지역 없이 저장 불가
- [ ] 4. "수업 할당" → "미정 수업 배정" → 지역 탭을 고르면 기관 필터·묶음 목록이 그 지역으로 좁혀지는지

### M-5-1. 용인 구 단위 (EMP-FR-025, #156)

컬럼 변경은 없다. **병합·백엔드 배포가 끝난 뒤** SQL을 실행한다. 먼저 실행하면 옛 jar가 새 값을 읽지 못해 기관을 읽는 화면(직원 수업 체크 포함)이 실패한다.
- [x] 1. (2026-12-21 실행, 사용자) 백엔드 배포 성공 확인 뒤 운영 RDS에 [`back/docs/sql/2026-12-yongin-district-update.sql`](../back/docs/sql/2026-12-yongin-district-update.sql) 실행. 끝의 `select`로 지역별 수와 구를 못 찾은 용인 기관을 확인
- [x] 2. (2026-12-21 확인, 사용자) 관리자 "기관"과 "미정 수업 배정" → "용인" 탭을 누르면 아래에 구 버튼과 수가 나오고 걸러지는지. "구 미확인" 기관은 수정에서 구를 고른다
- [x] 3. (2026-12-21 확인, 사용자) 새 기관 등록에서 용인 주소를 고르면 지역이 "용인 OO구"로 자동으로 골라지는지
- 이전 jar로 되돌릴 때는 SQL 파일 끝의 되돌리기 `update`를 먼저 실행한다. 배포 헬스 체크 실패로 자동 롤백된 경우는 SQL 실행 전이라 필요 없다

## O. 수업 계획안 PDF (SCR-027, FR-032, #107, [ADR-009](adr/ADR-009-monthly-plan-restricted-preview.md))

관리자가 `/plans`에서 PDF를 Presigned URL로 사진 버킷 `plans/*`에 올리고, 화면은 서버가 S3에서 읽어 주는 PDF(`/api/v1/class-plans/{id}/file`, 원본은 `/api/v1/admin/class-plans/{id}/original-file`)를 pdf.js로 그린다. 공개 CloudFront 주소는 쓰지 않는다.

병합 전 (백엔드가 `validate`로 기동한다)
- [x] 1. 운영 RDS에 [`back/docs/sql/2026-11-class-plan-ddl.sql`](../back/docs/sql/2026-11-class-plan-ddl.sql) 실행 (`class_plan` 생성) — 2026-11-19 적용, 사용자
- [x] 2. (2026-11-19 적용, 사용자) 백엔드 IAM 권한에 사진 버킷 `plans/*`의 `s3:PutObject`, `s3:GetObject` 추가. 빠지면 업로드가 S3에서 403(`L002`), PDF 보기가 500

배포 후
- [x] 3. (2026-11-19, 사용자) 관리자 로그인 → `/plans` "계획안 추가" → 연간 PDF 1개 등록 → 목록·보기·확대/축소
- [x] 4. (2026-11-19, 사용자) 월간: 블러 PDF + 원본 PDF 등록 → 관리자 화면에서 "블러본/원본" 전환. 로그아웃·일반 회원으로는 블러본 위 잠김 안내만 보이고, 원본 주소는 401/403
- [x] 5. (2026-11-19, 사용자) 수정(제목만, 파일 하나만 교체)·삭제
- [ ] 6. (선택) 사진 CloudFront `E21JTPP1GUA4UD`가 `plans/original/*`를 내주지 않도록 막기. 키는 응답에 나가지 않고 UUID라 추측은 어렵지만, 원본 경로는 공개할 이유가 없다

## P. 관리자 헤더·후기 작성 코드 (SCR-014, FR-029, #117)

병합 전 (백엔드가 `validate`로 기동한다)
- [x] 1. (2026-11-24 적용, 사용자) 운영 RDS에 [`back/docs/sql/2026-11-review-code-ddl.sql`](../back/docs/sql/2026-11-review-code-ddl.sql) 실행 (`review_code` 생성) — 사용자. 새 테이블만 만들어 지금 운영 중인 jar에도 영향이 없다. 없으면 새 jar가 기동하지 못한다

배포 후
- [ ] 2. 관리자 로그인 → `/admin`: 헤더가 로고 · 오늘 날짜 / [이름]님 / 로그아웃만 보이고 푸터가 없는지, 본문이 화면 폭을 넓게 쓰고 데스크톱에서 70% 배율로 보이는지, 모달 배경이 화면 전체를 덮는지. 모바일 폭은 날짜 숨김. 로그아웃하면 사이트 헤더와 로그인 안내로 바뀌는지
- [ ] 3. "후기 작성 코드" → 1회용 발급 → 코드 복사, 묶음(사용 횟수·메모) 발급 → 목록 맨 위에 보이는지
- [ ] 4. 사용 가능한 코드 폐기(확인 창) → 상태 "폐기", "끝난 코드" 필터에 보이는지

## Q. 개인 상담 관리자 요약 메일 (FR-005, #131, [ADR-003](adr/ADR-003-fast-consultation-check.md))

개인 상담 신청이 커밋되면 관리자 메일로 요약(가린 보호자 이름·접수 시각·관리자 화면 주소)을 보낸다. 10분에 5통까지, 넘치면 메일 없이 사이트 안 신규 건수로만 확인한다. 발송 실패는 신청 저장에 영향이 없다(로그 `상담 접수 메일 발송 실패`).

병합 전·후 상관없음 (설정이 없으면 메일만 건너뛴다)
- [x] 1. (2026-12-03, 사용자) SES(서울 `ap-northeast-2`) 도메인 `mongkiz.com` 인증(Easy DKIM). Route 53 `Z08923271RXL4OJ3104JD`에 `<토큰>._domainkey.mongkiz.com` CNAME 3개, 상태 `SUCCESS`·`VerifiedForSendingStatus` true. 보내는 주소·받는 주소 모두 `official@mongkiz.com`(J절의 Daum 메일함)
- [x] 2. (2026-12-03) 받는 주소가 인증한 도메인 안(`official@mongkiz.com`)이라 샌드박스여도 따로 인증하지 않는다. 받는 주소를 다른 도메인으로 바꾸면 그 주소를 인증하거나 샌드박스를 해제한다
- [x] 3. (2026-12-03, 사용자) 인스턴스 역할 `mongkiz-back-ec2`에 인라인 정책 `mongkiz-ses-send`(`ses:SendEmail`, `arn:aws:ses:ap-northeast-2:*:identity/*`)
- [x] 4. (2026-12-03, 사용자) Parameter Store `/mongkiz/prod/MAIL_FROM`·`/mongkiz/prod/MAIL_ADMIN_TO` = `official@mongkiz.com`(String) 등록. #133 배포 때 재시작으로 읽힌다. Windows Git Bash에서는 `/`로 시작하는 이름이 경로로 바뀌므로 `MSYS_NO_PATHCONV=1`을 앞에 붙인다

배포 후
- [ ] 5. 개인 상담 1건 신청 → 관리자 메일 도착, 본문에 전화번호·주소·아이·건강 정보가 없는지, 링크로 `/admin?tab=consultations`가 열리는지, 스팸함이 아닌지
- [ ] 6. 기관 상담·견적 신청은 메일이 오지 않는지

## Q-1. 상담 신청 삭제 (SCR-014, FR-035, #154)

DDL·설정 변경 없음. 배포 후 확인할 때는 테스트로 넣은 신청만 지운다(복구 불가).
- [x] 1. (2026-12-21 확인, 사용자) `/admin` 상담 신청 → 테스트 신청 상세 맨 아래 "신청 삭제" → 확인 창에 신청자·유형·접수 시각이 맞게 나오고, 취소하면 그대로인지
- [x] 2. (2026-12-21 확인, 사용자) 삭제하면 상세가 닫히고 목록에서 빠지며, 신규 신청이었다면 상담 신청 메뉴 배지 수가 바로 줄어드는지

## R. 관리자 대시보드 방문자 수 GA4 연동 (EMP-FR-030, #159, NFR-007)

서버는 방문자를 세지 않고, GA4 Data API(`runReport`, `activeUsers`)로 이번 주 요일별 방문자를 읽는다. 서비스 계정 키로 서버가 직접 인증한다(새 의존성 없음). 설정이 없거나 실패하면 대시보드 방문자 칸만 비고 경고 로그(`GoogleAnalyticsClient`)를 남긴다.

준비 (사용자)
- [ ] 0. 수집 코드(`front/src/api/analytics.js`, NFR-007): 저장소 Variables의 `VITE_GA_MEASUREMENT_ID`(측정 ID `G-…`, 2026-12-21 등록)로 켜지고, 개인정보처리방침 시행일 2026-12-28 0시(한국 시간)부터 자동으로 수집한다(`COLLECT_FROM`). 그 전까지 방문자는 0명. 28일 이후 GA 실시간 보고서에서 수신을 확인한다. GA 데이터 스트림의 향상된 측정에서 "브라우저 기록 이벤트를 기반으로 한 페이지 변경"은 끈다(화면 이동을 코드가 직접 보내 중복된다). 데이터 보관 기간은 방침과 같게 2개월로 둔다
- [x] 1. GA4 속성: [analytics.google.com](https://analytics.google.com) → 관리 → 속성 만들기(시간대 대한민국, 통화 KRW) → 데이터 스트림 "웹", `https://mongkiz.com`. 측정 ID(`G-…`)는 수집 코드용 — 2026-12-21 완료
- [x] 2. 속성 ID 확인: 관리 → 속성 설정 → 속성 세부정보의 **숫자** ID → `GA_PROPERTY_ID` — 2026-12-21 완료
- [x] 3. Google Cloud: [console.cloud.google.com](https://console.cloud.google.com) → 프로젝트 만들기(예: `mongkiz-analytics`) → API 및 서비스 → 라이브러리 → **Google Analytics Data API** 사용 설정 — 2026-12-21 완료
- [x] 4. 서비스 계정: IAM 및 관리자 → 서비스 계정 → 만들기(예: `mongkiz-ga-reader`, 프로젝트 역할은 주지 않음) → 키 → 키 추가 → JSON. 받은 파일은 저장소 밖에 두고 등록 뒤 지운다. 이메일(`…@….iam.gserviceaccount.com`) → `GA_CLIENT_EMAIL` — 2026-12-21 완료
   - 조직 정책으로 키 만들기가 막혀 있으면(`iam.disableServiceAccountKeyCreation`) 그 프로젝트에서 정책을 풀어야 한다
- [x] 5. GA 권한: GA 관리 → 속성 액세스 관리 → `+` → 사용자 추가 → 서비스 계정 이메일, 역할 **뷰어**, "이메일로 새 사용자에게 알림" 끔 — 2026-12-21 완료
- [x] 6. 키를 한 줄로 바꾸기 (Git Bash, JSON 파일이 있는 폴더). 운영 환경 파일은 값의 줄바꿈·역슬래시가 깨지므로 BEGIN·END 줄과 줄바꿈을 뺀 base64 본문만 쓴다 — 2026-12-21 완료
   ```bash
   python -c "import json,sys; k=json.load(open(sys.argv[1]))['private_key']; print(''.join(l for l in k.splitlines() if 'PRIVATE KEY' not in l), end='')" 키파일.json > ga-key.txt
   ```
- [ ] 7. 로컬: `back/.env`에 `GA_PROPERTY_ID=…`, `GA_CLIENT_EMAIL=…`, `GA_PRIVATE_KEY=`(ga-key.txt 내용) → `bootRun` → `/admin` 대시보드 방문자 칸 확인
- [x] 8. 운영: Parameter Store 등록 (Git Bash에서는 `MSYS_NO_PATHCONV=1`) — 2026-12-21 완료
   ```bash
   MSYS_NO_PATHCONV=1 aws ssm put-parameter --name /mongkiz/prod/GA_PROPERTY_ID --type String --value "123456789"
   MSYS_NO_PATHCONV=1 aws ssm put-parameter --name /mongkiz/prod/GA_CLIENT_EMAIL --type String --value "mongkiz-ga-reader@….iam.gserviceaccount.com"
   MSYS_NO_PATHCONV=1 aws ssm put-parameter --name /mongkiz/prod/GA_PRIVATE_KEY --type SecureString --value file://ga-key.txt
   rm ga-key.txt   # JSON 키 파일도 지운다
   ```
   #159 배포 때 재시작으로 읽힌다. 배포 뒤에 등록했다면 `mongkiz-back`을 재시작한다(`sudo systemctl restart mongkiz-back`, SSM)

배포 후
- [x] 9. (2026-12-21 확인, 사용자. 수집 전이라 0명) `/admin` 대시보드 방문자 칸에 숫자가 나오는지. 비어 있으면 `journalctl -u mongkiz-back | grep -i analytics`로 경고 확인(403: 5번 권한, 404/400: 2번 속성 ID, `invalid_grant`: 키·이메일)
- [ ] 10. GA 보고서는 처리에 몇 시간~하루가 걸려 오늘 숫자는 늦게 반영될 수 있다
