# 5주차 영화 평점 API

## API

| 기능 | Method | URL |
| --- | --- | --- |
| 닉네임 중복 확인 | GET | `/members/nickname/{nickname}` |
| 이메일 중복 확인 | GET | `/members/email/{email}` |
| 회원별 평점 조회 | GET | `/members/{memberId}/ratings` |
| 회원가입 | POST | `/members` |
| 로그인 | POST | `/auth/login` |
| 내 정보 조회 | GET | `/members/me` |
| 내 정보 수정 | PATCH | `/members/me` |
| 평점 등록 | POST | `/ratings` |
| 평점 수정 | PATCH | `/ratings/{ratingId}` |
| 평점 삭제 | DELETE | `/ratings/{ratingId}` |
| 즐겨찾기 등록·목록 조회 | POST·GET | `/favorites` |
| 즐겨찾기 여부 조회·해제 | GET·DELETE | `/favorites/{movieId}` |
| 영화 기록 저장 | POST | `/movie-records` |

## 실행

1. `db/01_schema.sql`, `db/02_seed.sql` 실행
2. `DB_PASSWORD` 등 DB 환경 변수 설정
3. `gradlew.bat bootRun` 실행
4. `python -m http.server 5173 --directory mock-frontend` 실행

Postman에서는 `postman/week5-movie-api.postman_collection.json` 가져오기 후 요청 실행

6주차 저장 API는 `postman/week6-movie-api.postman_collection.json` 가져오기 후 순서대로 실행

7주차 JWT 인증 API는 `postman/week7-auth-api.postman_collection.json` 가져오기 후 순서대로 실행

8주차 즐겨찾기 API는 `postman/week8-favorite-api.postman_collection.json` 가져오기 후 순서대로 실행

## 10주차 배포

1. Java 21에서 `./gradlew build` 실행. Windows는 `gradlew.bat build` 사용. 실행 JAR은 `build/libs/movie-0.0.1-SNAPSHOT.jar`.
2. 같은 VPC에 EC2와 비공개 RDS MySQL을 준비. RDS의 3306은 EC2 보안 그룹에서만 허용. EC2의 SSH는 접속자 IP로, 8080은 실습 참가자의 IP 범위로 제한.
3. EC2에 JAR과 `db/01_schema.sql` 복사. EC2에서 `mysql --ssl-mode=REQUIRED -h "$DB_HOST" -u "$DB_ADMIN_USER" -p < 01_schema.sql`로 `umc_movie` 스키마 초기화. 앱용 DB 계정에는 해당 스키마의 SELECT, INSERT, UPDATE, DELETE 권한만 부여.
4. EC2에 Java 21 설치. 아래 환경 변수 설정 후 JAR 실행. Origin이 여러 개면 쉼표로 구분하고 경로는 제외.

```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_HOST='<RDS endpoint>'
export DB_USER='<application DB user>'
export FRONTEND_ORIGIN='<frontend scheme and host>'
read -rsp 'DB password: ' DB_PASSWORD && printf '\n'
read -rsp 'JWT secret: ' JWT_SECRET && printf '\n'
export DB_PASSWORD JWT_SECRET
nohup java -jar ~/movie-app.jar > ~/movie-app.log 2>&1 </dev/null &
unset DB_PASSWORD JWT_SECRET
```

5. SSH 종료 후 다른 환경에서 `http://<EC2 public IP>:8080/swagger-ui.html` 접속. 별도 실습 계정으로 회원가입 201, 로그인 200, 내 정보 401/200, 평점 또는 즐겨찾기 등록과 후속 조회 확인. HTTPS 프론트는 HTTPS API 주소 사용.
6. 생성 전 AWS Pricing Calculator와 계정 크레딧 확인. 실습 후 EC2·RDS를 중지하고, 재사용 여부에 따라 인스턴스·볼륨·스냅샷·퍼블릭 IP 정리. RDS 일시 중지는 최대 7일이며 스토리지·백업 과금은 별도.
