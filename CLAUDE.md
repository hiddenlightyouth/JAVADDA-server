# Javadda 서버

이 문서는 작업할 때마다 최신 상태로 유지해요. API를 더하거나 구조가 바뀌면 커밋 전에 이 문서를 함께 수정해서 같은 커밋에 포함해요.

## 서비스 개요

신입과 주니어 개발자가 특정 기업이나 공고를 기준으로 자기 역량의 갭을 보고, 채울 방법과 맞는 공고까지 받는 취업 갭 진단 서비스 Javadda의 백엔드예요. 프론트엔드 레포(JAVADDA-frontend)의 `src/lib/gap.ts`와 `src/lib/blogs.ts`가 가짜 API로 하던 일을 이 서버가 맡아요. 요청과 응답 모양은 그 파일의 타입(Company, JobPosting, Resume, Report, DocumentReview, InterviewQuestion, PracticeFeedback, BlogDigest)을 따라서, 프론트엔드는 함수 속만 fetch로 바꾸면 돼요.

서버가 하는 일은 아래와 같아요.

- 기업과 공고: 기업 12곳, 공고 22개, 필수와 우대 역량, 검색과 직군, 경력 필터, 최신순, 마감 임박순, 적합도순 정렬
- 이력서: PDF 파일이나 GitHub, 노션 링크를 AI가 읽어 역량(이름, 숙련도 1에서 5, 근거 문장)과 문단을 뽑아 계정에 저장, 대표 이력서 하나
- GitHub 연결: 계정에 GitHub 계정을 OAuth(repo 권한)로 연결하고, 비공개까지 내 레포를 골라 레포마다 이력서의 프로젝트 경험(포트폴리오)과 역량을 AI가 써요. 예전 Lofy(WhoIsLoafing)의 이력서 만들기를 옮겼어요
- 진단 리포트: `POST /reports` 202와 `GET /reports/{id}` 폴링. 숫자(적합도, 점수 구성, 레이더, 갭 종류, 12주 요구 변화)는 규칙으로, 글(해설, 갭 근거, 보완 방법, 예상 질문)은 AI가 써요
- 서류 검증: AI가 자기소개서, 이력서, 포트폴리오 관점으로 문단마다 태그와 피드백
- 면접: AI가 만든 예상 질문과 글로 답한 연습 답변의 AI 채점
- 공고와 기술 블로그 모으기: 회사 채용 페이지와 블로그 피드에서 매일 새벽 모으고, AI가 정리하고 요약해요
- 공모전 모으기: 같은 새벽 모으기 때 링커리어, 캠퍼스픽, 위비티, 씽굿의 공모전 목록을 읽어 분야를 정하고 같은 공모전을 한 줄로 합쳐요(잡아따 Labs의 공모전)
- 보완 계획과 면접 노트, 기술 블로그 요약, 역량 이름 추천
- AI 모델 고르기: OpenAI와 Claude 중 키가 있는 공급자의 모델을 요청마다 `X-AI-Model` 헤더로 골라요. AI를 쓸 수 없으면 모두 규칙 계산으로 돌아가요
- 회원: 회원가입, 로그인, 토큰 재발급, 로그아웃, 내 정보

## 기술 스택

- Java 21, Spring Boot 4.1 (Spring MVC, Spring Security, Spring Data JPA, Validation)
- MariaDB, Redis (로그인한 기기(세션)와 그 Refresh Token, 로그아웃한 토큰의 블랙리스트)
- JWT (jjwt 0.12), 비밀번호는 BCrypt
- Jackson 3 (`tools.jackson`). 어노테이션은 그대로 `com.fasterxml.jackson.annotation`이에요.
- PDFBox 3 (PDF에서 글자 꺼내기)
- AI: OpenAI Responses API(`/v1/responses`, Structured Outputs)와 Claude Messages API(`/v1/messages`, `output_config.format`)를 JDK HttpClient로 바로 불러요. SDK나 Spring AI는 쓰지 않아요
- 스케줄링: `@Scheduled`(배치 앱의 모으기와 새벽 정리), `@Async`(API의 리포트 계산)
- springdoc-openapi (Swagger UI: `/swagger-ui.html`)
- Lombok
- Gradle 멀티 모듈(javadda-common, javadda-domain, javadda-infra, javadda-core, javadda-api, javadda-batch). 실행 앱은 API와 배치 둘이에요

## 프로젝트 구조

Gradle 멀티 모듈이에요. Lofy(whoisloafing-server)처럼 계층 기준으로 나누고, 실행 앱을 API와 배치 둘로 나눠요. 루트에는 공통 빌드 설정만 있어요.

```
JAVADDA (루트)
  javadda-common   어디서나 쓰는 순수 공통 코드. 다른 모듈을 몰라요
  javadda-domain   엔티티, 리포지토리, 도메인 예외, JSON 컬럼 값과 변환기
  javadda-infra    외부 연동(Redis, OpenAI와 Claude 호출, 모으기용 HTTP)
  javadda-core     API와 배치가 함께 쓰는 서비스(AI 호출과 기록, 진행률, 스킬 사전, 모으기 요청 신호)와 함께 쓰는 설정(javadda-core.yml), AI 프롬프트
  javadda-api      실행되는 웹 앱(컨트롤러, 서비스, 요청과 응답 DTO, 보안, 시드, 시험)
  javadda-batch    실행되는 배치 앱. 웹 서버 없이 공고, 기술 블로그, 공모전을 모으고 새벽 정리를 해요
```

| 모듈 | 의존하는 모듈 | 들어 있는 패키지 |
| --- | --- | --- |
| `javadda-common` | 없음 | `common.response`(GlobalResponse, ErrorCode, GlobalException, ApiEnum 등), `common.text`(Josa, PiiMasker, ResultPattern, SeededRandom), `ai.data.enums`(AiProvider) |
| `javadda-domain` | common | `도메인.data.entity`, `enums`, `exception`, `repository`, `converter`, `model`, `common.jpa`(JsonConverter, StringListConverter) |
| `javadda-infra` | common | `infra.redis`(RedisService), `infra.ai`(AiClient, OpenAiClient, ClaudeClient, AiHttp, AiProperties 등), `infra.crawl`(CrawlHttp, CrawlException) |
| `javadda-core` | common, domain, infra | `ai.service`(AiService, AiCallRecorder, AiPricing), `ai.data.dto`, `progress.service`, `progress.data.dto`, `skill.service`(SkillService, SkillDictionary), `skill.data.dto`, `crawl.signal`(CrawlSignal, CrawlTarget) |
| `javadda-api` | core(와 그 아래 모두) | 그 밖의 모든 것. `common.security`, `common.web`(GlobalExceptionHandler 포함), `common.seed`, `도메인.controller`, `service`, `data.dto`, `crawl.admin`(관리자의 모으기 버튼) |
| `javadda-batch` | core(와 그 아래 모두) | `batch`(JavaddaBatchApplication), `batch.cleanup`(AiCallContentCleaner, ApiRequestLogCleaner), `crawl.service`와 `crawl.service.source`(모으기), `crawl.store`(모으기가 쓰는 PostingStore, CompanyStore, BlogStore, ContestStore), `contest.crawl`과 `contest.crawl.source`(공모전) |

- `javadda-domain`과 `javadda-infra`는 서로 몰라요. 둘 다 알아야 하는 값(AiProvider)은 common에 둬요. infra는 엔티티나 리포지토리를 받지 않고 자기 값(문자열, record)으로만 주고받아요.
- 엔티티가 JSON 컬럼으로 통째로 들고 있는 값(리포트의 갭, 이력서의 역량과 프로젝트, 질문 묶음, 피드백 등)은 domain의 `도메인.data.model`에 둬요. 이름은 예전 그대로 `...Dto`예요. 응답에만 쓰는 DTO는 api의 `도메인.data.dto`에 둬요.
- 패키지 하나는 한 모듈에만 둬요. 모든 모듈이 `dev.hidly.javadda` 아래라서 api의 `@SpringBootApplication`이 다른 모듈의 컴포넌트, 엔티티, 리포지토리를 그대로 찾아요. 배치 앱은 `dev.hidly.javadda.batch`에 있어서 `scanBasePackages`, `@EntityScan`, `@EnableJpaRepositories`로 `dev.hidly.javadda` 전체를 찾아요.
- api와 batch는 서로 몰라요. 둘이 함께 쓰는 서비스는 core에 둬요. 배치는 API의 서비스(GlobalResponse, 로그인, 이력서에 묶여 있어요) 대신 `crawl.store`에서 리포지토리를 바로 써요. 시드 로더와 함께 "다른 도메인은 서비스를 거쳐요" 규칙의 예외예요.
- 모든 모듈은 `-parameters`로 컴파일해요(루트 `build.gradle`). 빠지면 리포지토리의 `:이름` 쿼리 파라미터를 못 읽어 500이 나요.
- 실행 jar는 `javadda-api/build/libs/javadda-server.jar`와 `javadda-batch/build/libs/javadda-batch.jar` 둘이에요. `bootRun`과 시험은 레포 루트에서 돌아서 루트의 `.env`를 읽어요.
- 설정: 두 앱이 함께 쓰는 값(DB, Redis, JPA, AI 모델과 단가, local과 prod 프로필별 접속)은 core의 `javadda-core.yml`에 두고, 두 앱의 `application.yml`이 `spring.config.import`로 읽어요. 모으기 설정(`crawl`, `work24`, `alio`)은 배치에만, 로그인과 시드와 GitHub 설정은 API에만 있어요.
- 새 도메인은 엔티티, 리포지토리, 예외를 domain에, 컨트롤러, 서비스, DTO를 api에 둬요. 새 외부 API 클라이언트는 도메인 값을 모르게 만들 수 있으면 infra에 둬요.
- 정해진 시각에 도는 일(`@Scheduled`)은 모두 배치에 둬요. API에는 `@EnableScheduling`이 없어요.

도메인마다 `controller`, `service`, `data`(`dto`, `entity`, `enums`, `exception`, `repository`, `converter`, `model`)로 나눠요. `product` 도메인이 이 틀의 보기예요. 아래는 모듈을 합쳐 본 패키지예요.

```
src/main/java/dev/hidly/javadda/
  JavaddaApplication.java
  common/
    response/      GlobalResponse(data, error), ErrorCode, GlobalException, ApiEnum(소문자 값 enum), InvalidParameterException (common 모듈)
    security/      JWT 발급과 검증(JwtTokenProvider), 필터, 401과 403 응답, 경로별 권한(SecurityConfiguration), 로그인한 이메일 꺼내기(SecurityUtil)
    swagger/       Swagger 설정(Bearer 토큰)
    jpa/           JSON 컬럼 변환(JsonConverter, StringListConverter)
    text/          조사 고르기(Josa), 같은 글자로 같은 수를 내는 난수(SeededRandom), 숫자로 된 성과 찾기(ResultPattern)
    async/         @EnableAsync. 리포트를 뒤에서 계산해요
    web/           응답에 Content-Length와 ETag 붙이기(화면의 불러오기 퍼센트), 예외를 응답으로 바꾸기(GlobalExceptionHandler)
    text/          (위에 더해) 개인정보 가리기(PiiMasker)
    seed/          처음 띄울 때 resources/seed의 JSON으로 기업, 스킬, 강의, 공고, 블로그를 채워요(SeedDataLoader)
  infra/           (infra 모듈) redis/의 RedisService(값 쓰기, 읽기, 지우기), ai/의 공급자 호출(OpenAiClient, ClaudeClient, AiHttp, AiProperties), crawl/의 모으기용 HTTP(CrawlHttp)
  progress/        진행률(Progress, ProgressService: Redis에 두기, GET /progress/{id})
  apikey/          API 키(ApiKey, 권한 ApiScope, 요청과 승인 ApiKeyService, 호출량 ApiUsageService, 한도 ApiRateLimiter, 공개 API의 문지기 ApiKeyInterceptor와 @RequireScope, 호출 기록 ApiRequestLog)
  openapi/         키로 부르는 공개 API(PublicApiController, PublicApiService, PublicDtos)
  ai/              AI 호출(AiService: 모델 고르기, 프롬프트와 스키마 붙이기, 답 읽기), 공급자 설정 묶기(AiConfiguration), 호출 기록(AiCall, AiCallRecorder), 보낸 입력과 받은 답(AiCallContent, 보관 기간이 지나면 AiCallContentCleaner가 지워요), 비용 어림(AiPricing)
  crawl/           공고와 블로그 모으기(CrawlService), 회사별 채용 페이지 읽기(service/source의 GreenhouseSource, TossSource, KakaoSource, WoowaSource, NaverSource, LineSource, GreetingSource, 고용24 Open API의 Work24Source), 공고 정리(PostingExtractor), 피드 읽기(FeedParser), 모으는 곳(CrawlSource), 읽은 공고(CrawledItem)
  user/            회원가입, 로그인, 토큰 재발급, 로그아웃(AuthController), 내 정보(UserController)
  config/          서버가 지원하는 기능(/config). 프론트엔드가 버튼을 숨길지 정해요
  company/         기업 목록
  skill/           스킬 사전(Skill: 이름, 레이더 축, 시장 비율과 변화, 별칭), 강의(Course), 표기를 모으고 축과 강의를 찾는 표(SkillDictionary), 역량 이름 추천
  posting/         공고(JobPosting), 목록과 검색, 적합도 계산(FitCalculator)
  resume/          서류(Resume), PDF와 링크 읽기(ResumeTextReader), AI로 역량과 문단 뽑기(ResumeAiAnalyzer), 규칙으로 뽑기(ResumeAnalyzer, AI를 못 쓸 때), 대표 이력서, GitHub 레포로 프로젝트 경험 쓰기(ResumeProjectWriter)
  github/          GitHub 계정 연결(GithubConnection, GithubService), 토큰 암호화(GithubTokenCipher), 연결한 토큰으로 부르기(GithubClient), 레포 하나의 재료 모으기(GithubRepoMaterials)
  report/          리포트(AnalysisReport), 진단 시작과 재진단(ReportService), 뒤에서 계산(ReportGenerator), 계산 규칙(ReportCalculator), AI로 글 쓰기(ReportAiWriter)
  review/          서류 검증. AI(ReviewAiWriter)가 쓴 것은 저장해 두고(DocumentReview), 못 쓰면 규칙(DocumentReviewer)
  interview/       예상 질문과 연습 채점. AI(InterviewAiWriter), 규칙(QuestionGenerator, AnswerGrader), 리포트마다 저장한 질문(InterviewQuestionSet), 연습 답변(PracticeAnswer), 잡아따 Labs 기술 면접의 리포트 없는 채점과 기록(LabInterviewController, LabPracticeAnswer)
  plan/            보완 계획에 넣은 스킬(SkillPlan)
  seen/            읽음 표시(ReadMark)와 화면을 마지막으로 연 때(SectionVisit). 화면이 정한 키만 적어요
  note/            스킬마다 적는 면접 노트(InterviewNote)
  blog/            기업 기술 블로그 요약(BlogDigest)과 글(BlogPost)
  contest/         공모전(Contest), 사이트마다 목록 읽기(service/source의 LinkareerSource, CampuspickSource, WevitySource, ThinkgoodSource), 모으기(ContestCrawler), 분야 모으기(ContestCategory)
  product/         구조 보기용 예제 도메인이에요. 서비스 기능이 아니에요
javadda-core/src/main/resources/
  javadda-core.yml         API와 배치가 함께 쓰는 설정(DB, Redis, JPA, AI)
javadda-batch/src/main/resources/
  application.yml          배치 설정(웹 서버 없음, 모으기, 고용24, 공공기관)
javadda-api/src/main/resources/
  application.yml          API 설정(업로드 10MB, 시드, GitHub 토큰, JWT 만료)
  application-local.yml    로컬(ddl-auto update, SQL 로그)
  application-prod.yml     운영(ddl-auto validate, 값은 모두 환경 변수)
  seed/                    companies, skills, courses, postings, blogs, crawl-sources JSON. 앞의 다섯은 프론트엔드 목 자료에서 옮겼어요
  ai/prompts/이름.md       AI 프롬프트(resume, github-project, report, review, questions, answer, posting, blog-post, blog-digest, blog-outlook)
  ai/schemas/이름.json     AI 답의 JSON Schema. 모든 속성은 required이고 additionalProperties는 false예요(두 공급자의 strict 규칙)
```

## 코드 규칙

- 컨트롤러는 `/api/v1/복수형`에 두고, 서비스가 돌려준 `GlobalResponse`를 그대로 돌려줘요. 로그인한 사용자는 `SecurityUtil.getUsername()`(이메일)로 꺼내 서비스에 넘겨요. 로그인하지 않아도 여는 API는 `SecurityUtil.findUsername()`을 써요.
- 서비스는 API용 메서드(`GlobalResponse`를 돌려줘요)와 다른 도메인이 쓰는 조회(엔티티나 Optional을 돌려줘요)를 나눠 적어요. 다른 도메인의 리포지토리를 직접 부르지 않고 그 도메인의 서비스를 거쳐요. 시드 로더만 예외예요.
- 사용자는 `AuthService.getUserEntity(email)`로 찾고, 계정의 자료는 `findByIdAndUser`처럼 사용자로 걸러서 읽어요. 남의 리포트나 서류는 없는 것과 같이 404예요.
- 엔티티와 DTO는 Lombok `@Data @Builder @NoArgsConstructor @AllArgsConstructor`예요. DTO는 엔티티를 받는 `from`이나 `of`로 만들어요. 연관 엔티티는 `@ToString.Exclude`로 순환을 막아요.
- 응답의 enum은 소문자 값(`backend`, `coverLetter`)으로 오가고 DB에는 enum 이름으로 저장해요. 새 enum은 `ApiEnum`을 구현하고 `@JsonValue`와 `@JsonCreator`를 붙여요. 쿼리 파라미터와 경로 값은 문자열로 받아 `ApiEnum.from`으로 바꿔요. 없는 값이면 400(C002)이에요.
- 통째로 읽고 쓰는 목록(리포트의 갭, 공고의 역량)은 JSON 컬럼(`JsonConverter`를 상속한 변환기)에 둬요. 따로 조회하거나 걸러야 하는 값은 테이블로 나눠요.
- 예외는 도메인의 `data/exception`에 `GlobalException`을 상속해 만들고, 코드는 `ErrorCode`에 더해요. 코드 규칙은 `C` + HTTP 상태 + 순번(C4043)이에요.
- 오래 걸리는 외부 요청(PDF 읽기, GitHub, AI, 모으기)을 하는 동안에는 트랜잭션을 잡지 않아요. AI를 쓰는 서비스 메서드는 `@Transactional`을 붙이지 않고, 읽기와 저장을 짧은 트랜잭션으로 나눠요(리포트 계산은 TransactionTemplate).
- AI 결과는 늘 실패할 수 있는 값으로 다뤄요. `AiService.generate`가 빈 값이면 규칙으로 계산하고, 답의 enum은 대소문자를 가리지 않고 읽고(Claude가 첫 글자를 대문자로 쓸 때가 있어요), 없는 값은 버리거나 기본값으로 바꿔요.
- 새 AI 기능은 `resources/ai/prompts`와 `resources/ai/schemas`에 같은 이름으로 파일을 더하고, 입력은 record로 만들어 JSON으로 보내요. 서류와 답변은 `PiiMasker.mask`로 가려서 보내요. 사용자 글 안의 지시는 따르지 말라고 프롬프트에 적어요.
- 로그는 `[메서드 이름] 한국어 설명: 값` 모양이에요. 비밀번호, 토큰, 서류 원문은 로그에 남기지 않아요.
- 화면에 보이는 글(리포트 해설, 피드백, 질문)은 프론트엔드 텍스트 규칙을 따라요. 조사는 `Josa`로 붙여서 "을(를)"을 쓰지 않아요.
- 오류 메시지(`ErrorCode`)는 기존대로 "~습니다" 말투예요. 프론트엔드는 코드를 보고 자기 문구를 보여줘요.

## 로그인과 세션

- 로그인(가입 포함)할 때마다 세션(로그인한 기기)을 새로 만들어요. 세션 아이디(`sid`)는 Access Token과 Refresh Token의 `sid` 클레임에 들어가고, 토큰마다 `jti`도 붙어요.
- 세션은 Redis의 `session:세션아이디`(기기 이름, User-Agent, IP, 만든 때, 마지막으로 쓴 때, 마지막으로 내준 Refresh Token)와 `sessions:이메일`(그 계정의 세션 아이디 모음)에 Refresh Token 만료(기본 7일)까지 둬요(`SessionStore`).
- 기기 이름은 화면이 로그인 요청에 붙이는 `deviceName`(macOS의 Chrome 등)이고, IP는 CF-Connecting-IP, X-Forwarded-For의 첫 값, X-Real-IP, 연결 주소 순서로 읽어요(`ClientInfo`). 보내는 쪽이 바꿀 수 있는 값이라 보여주기만 하고 권한 판단에는 쓰지 않아요.
- 재발급은 세션의 마지막 Refresh Token과 같아야 하고, 같은 세션으로 새 토큰을 내주며 마지막으로 쓴 때와 IP를 고쳐요. 이미 바꾼 옛 Refresh Token은 받지 않아요.
- 세션을 지우면(로그아웃, 다른 기기 로그아웃) 그 `sid`를 가진 토큰은 남은 시간과 상관없이 다음 요청부터 막혀요(`JwtTokenProvider.validateToken`). 그래서 요청마다 Redis를 한 번 더 봐요.
- 세션을 쓰기 전에 발급한 토큰(`sid` 없음)은 예전처럼 `refresh:이메일`로 재발급하고, 그때 새 세션으로 옮겨요. 이 토큰은 Refresh Token 만료(7일)가 지나면 다 사라져서, 그 뒤에는 이 길을 지워도 돼요.
- 로그인 기록은 `login_history` 테이블에 로그인마다 한 줄(세션 아이디, 기기 이름, User-Agent, IP, 때)이에요. 계정을 지우면 같이 지워져요(`ON DELETE CASCADE`). 운영 DB는 `ddl-auto: validate`라 처음 올릴 때 아래 테이블을 먼저 만들어요.

```sql
CREATE TABLE login_history (
  id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint NOT NULL,
  session_id varchar(64) NOT NULL,
  device_name varchar(100) DEFAULT NULL,
  user_agent varchar(500) DEFAULT NULL,
  ip_address varchar(64) DEFAULT NULL,
  logged_in_at datetime(6) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_login_history_user (user_id, logged_in_at),
  CONSTRAINT fk_login_history_user FOREIGN KEY (user_id) REFERENCES user (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

## 응답 형식

모든 응답은 `GlobalResponse`예요. 성공이면 `error`의 값이 null이고, 실패면 `data`가 null이에요. 프론트엔드의 `readResult`(`src/lib/http.ts`)가 이 모양을 읽어요.

```json
{ "data": { ... }, "error": { "code": null, "message": null } }
{ "data": null, "error": { "code": "C4044", "message": "리포트를 찾을 수 없습니다." } }
```

시각은 시간대 없는 ISO 문자열(`2026-10-31T01:34:41.229939`, 서버 시각)이고, 블로그 글의 날짜는 `YYYY-MM-DD`예요. 이력서와 리포트의 아이디는 숫자, 기업과 공고와 강의와 블로그 글의 아이디는 영문 문자열(`toss`, `toss-be-1`)이에요.

## API

모든 주소 앞에 `/api/v1`이 붙어요. 로그인이 필요한 API는 `Authorization: Bearer 액세스 토큰`을 보내요.

로그인 없이 써요

| 메서드와 주소 | 하는 일 |
| --- | --- |
| `POST /auth/signup` | 회원가입. 토큰과 이메일, 이름을 돌려줘요 |
| `POST /auth/signin` | 로그인 |
| `POST /auth/reissue` | Refresh Token으로 재발급 |
| `POST /auth/app/token` `{ code, verifier, deviceName? }` | macOS 앱 로그인. 브라우저가 넘겨준 일회용 코드와 앱의 verifier로 새 세션 토큰을 받아요. 코드는 한 번만 쓰고, verifier의 SHA-256(base64url)이 코드의 challenge와 다르거나 코드가 없으면 401(C4011) |
| `GET /config` | 서버가 지원하는 기능. 관리자는 true, GitHub 로그인은 OAuth App이 있으면 `githubClientId`와 `socialUnlink: true`예요. 카카오 로그인, 피드백, 탈퇴, 사용량은 아직 꺼져 있어요 |
| `GET /companies` | 기업 목록(버튼 줄 순서) |
| `GET /postings?query=&family=&career=&sort=` | 공고 목록. sort는 recent(기본), deadline, fit. 로그인했고 대표 이력서가 있으면 `fitScore`가 채워져요 |
| `GET /postings/{id}` | 공고 하나 |
| `GET /skills?query=&exclude=&limit=` | 역량 이름 추천. 이름이나 별칭이 친 글자로 시작하면 앞에 와요 |
| `GET /blogs` | 기업 기술 블로그 요약(글은 최신순). 주제 흐름은 화면이 계산해요 |
| `GET /contests` | 마감하지 않은 공모전(id, title, organizer, categories, startDate, deadline, imageUrl, prize, links: site, url, firstSeenAt)을 마감이 가까운 순서로. 분야로 거르기와 검색은 화면이 해요. 로그인하지 않아도 돼요 |
| `GET /blogs/outlook` | 모든 블로그를 묶은 총정리(headline, summary, themes: theme, concern, prepare, companies, rising, skills: skill, reason, postings, generatedAt). 아직 쓰지 않았으면 data가 null이고 화면이 글에서 계산해요. 로그인하지 않아도 돼요 |

로그인해야 써요

| 메서드와 주소 | 하는 일 |
| --- | --- |
| `POST /auth/app/code` `{ challenge }` | macOS 앱으로 로그인을 넘길 일회용 코드(`{ code }`). challenge와 계정을 묶어 Redis(`app-code:코드`)에 5분 둬요 |
| `POST /auth/logout` | 로그아웃. 이 기기의 세션만 끝내고 Access Token을 블랙리스트에 넣어요. 다른 기기는 그대로예요 |
| `GET /auth/sessions` | 로그인한 기기(세션) 목록. 지금 쓰는 기기(`current`)가 맨 앞이고 나머지는 최근에 쓴 것부터예요 |
| `DELETE /auth/sessions/{sessionId}` | 다른 기기 로그아웃시키기. 그 기기의 토큰은 다음 요청부터 막혀요. 남의 세션이나 없는 세션은 404(C4046) |
| `GET /users/me` | 내 정보(id, email, name, role, registeredAt, passwordChangeRequired 등) |
| `PUT /users/me/password` `{ currentPassword, newPassword }` | 내 비밀번호 바꾸기. 새 비밀번호는 8자에서 64자, 지금과 같으면 400(C4008), 지금 비밀번호가 틀리면 401(C4012), GitHub로만 가입한 계정은 400(C4009). 바꾸면 `passwordChangeRequired`를 지우고 지금 기기만 남기고 다른 세션을 지워요 |
| `GET /users/me/login-history?page=&size=` | 로그인 기록(최근 것부터, `{ items, page, size, hasNext }`). size는 50까지, 지금 쓰는 기기의 로그인에 `current`가 붙어요 |
| `GET /resumes` | 내 서류 전부(`list`, 최근 것부터)와 대표 서류 아이디(`primaryId`) |
| `GET /resumes/{id}` | 서류 하나 |
| `POST /resumes` (multipart `file`) | PDF 올리기. 10MB까지, `.pdf`이고 내용이 PDF여야 해요. AI가 읽느라 1분 가까이 걸릴 수 있어요 |
| `POST /resumes/link` `{ link }` | GitHub나 노션 링크 올리기 |
| `POST /resumes/github` `{ repos: ["소유자/레포"] }` | 연결한 GitHub 계정의 레포(비공개 포함, 1개에서 3개)로 서류 만들기. 레포마다 프로젝트 경험과 포트폴리오 여덟 항목을 함께 써요(포트폴리오를 쓰지 못해도 서류는 만들어요). 레포마다 나란히 AI를 불러도 1분이 넘게 걸릴 수 있어요. 연결하지 않았으면 404(C4047), 볼 수 없는 레포면 404(C4048) |
| `POST /resumes/{id}/projects/{project}/revise` `{ problem?, revision }` | GitHub로 만든 서류의 문제 해결 경험 하나를 AI로 고치기(`shorter` 더 짧게, `concrete` 더 구체적으로, `numbers` 수치 넣기, `rewrite` 다시 쓰기, `another` 다른 경험으로 바꾸기)나 새로 하나 더하기(`add`, problem 없이). project와 problem은 0부터 세는 순서이고 없으면 400(C002). 고친 서류 전체를 돌려줘요. AI를 못 쓰면 503(C5031) |
| `POST /resumes/{id}/projects` `{ repos: ["소유자/레포"] }` | GitHub로 만든 서류에 레포를 더하기(1개에서 3개, 서류 하나에 프로젝트 6개까지 `MAX_GITHUB_PROJECTS`). 이미 있는 레포는 빼요. 만들 때처럼 프로젝트 경험과 포트폴리오를 써서 뒤에 붙이고, 역량은 숙련도가 높은 쪽으로 합치고, 서류 이름과 문단을 다시 만들어요. GitHub 서류가 아니거나 더할 레포가 없거나 6개를 넘으면 400(C002) |
| `POST /resumes/{id}/projects/{project}/portfolio` `{ sections? }` | GitHub 프로젝트의 포트폴리오 항목(intro, period, team, stack, role, features, trouble, result)을 AI로 쓰기. sections를 비우면 여덟 항목 모두, 고른 항목만 새로 쓰고 나머지는 그대로 둬요. 30초에서 1분쯤 걸려요. AI를 못 쓰면 503(C5031) |
| `POST /resumes/{id}/projects/{project}/portfolio/{section}/revise` `{ revision }` | 포트폴리오 항목 하나를 AI로 고치기(`shorter`, `longer`, `numbers`, `formal`, `list`, `story`, `rewrite`) |
| `PUT /resumes/{id}/projects` `{ projects: [{ repo, name, headline, summary, role, stack, problems, portfolio? }] }` | 프로젝트 경험과 포트폴리오를 직접 고쳐 저장. repo로 맞춰서 레포, 주소, 공개 여부, 팀이나 개인, 기간은 저장된 값을 두고, 제목이 빈 경험과 모르는 항목, 빈 항목은 빼요. portfolio를 보내지 않으면 포트폴리오는 그대로예요. 문단도 다시 만들어요 |
| `GET /github/connection` | 연결한 GitHub 계정(`connected`, `login`, `name`, `avatarUrl`, `privateAccess`, `connectedAt`). 연결하지 않았으면 connected만 false |
| `POST /github/connection` `{ code, redirectUri }` | GitHub 인가 코드로 연결(이미 있으면 바꿔요). 코드를 바꾸지 못하면 400(C4005) |
| `DELETE /github/connection` | 연결 끊기. GitHub에 준 권한도 거둬요 |
| `GET /github/repos` | 연결한 계정이 볼 수 있는 레포(내 것, 협업, 조직, 비공개 포함) 300개까지, 최근에 푸시한 것부터. 항목은 `fullName`, `name`, `owner`, `description`, `language`, `privateRepo`, `fork`, `archived`, `stars`, `pushedAt`, `url` |
| `PUT /resumes/{id}/skills` `{ skills: [{ name, level, evidence }] }` | 역량 고치기. 이름은 하나의 표기로 모아요 |
| `PUT /resumes/{id}/primary` | 대표 이력서로 정하기 |
| `DELETE /resumes/{id}` | 서류 지우기. 대표면 남은 것 중 가장 최근 것이 대표가 돼요 |
| `POST /reports` `{ postingId, resumeId? }` | 진단 시작(202). resumeId가 없으면 대표 이력서로 해요 |
| `GET /reports` | 내 리포트 목록(사이드바용 요약) |
| `GET /reports/{id}` | 리포트. pending이면 계산 값이 비어 있어요 |
| `POST /reports/{id}/rerun` | 지금의 대표 이력서로 다시 진단(202) |
| `DELETE /reports/{id}` | 리포트 지우기 |
| `GET /reports/{id}/reviews/{docType}` | 서류 검증. docType은 coverLetter, resume, portfolio |
| `GET /reports/{id}/questions?interviewer=` | 예상 질문(확률 순서). interviewer(friendly, strict)를 주면 그 면접관의 질문을 따로 만들어 돌려줘요. 비우면 실무 팀장(balanced)이고 예상 질문 탭이 이 질문을 봐요 |
| `POST /reports/{id}/questions/{questionId}/answers` `{ answer, interviewer }` | 연습 답변 채점. 비어 있지 않으면 짧아도 채점해요. interviewer는 고른 가상 면접관(balanced, friendly, strict, 없으면 balanced)이에요 |
| `POST /labs/interview/answers` `{ questionId, question, topic?, answer, interviewer? }` | 잡아따 Labs 기술 면접의 답변 채점. 리포트 없이 화면이 보낸 질문 아이디(be-1)와 질문 글(300자까지), 분야로 채점하고, 답과 피드백을 계정에 저장해요(`lab_practice_answer`, 계정을 지우면 같이 지워져요). 의도와 답변 포인트가 없어서 AI가 좋은 답의 요소를 스스로 떠올려요. AI를 못 쓰면 규칙으로 채점해요 |
| `GET /labs/interview/answers` | 잡아따 Labs 기술 면접에서 답한 기록(최근 것부터). 질문 아이디, 질문 글, 분야, 면접관, 내 답, 피드백, 때를 담아요 |
| `GET /reports/{id}/questions/answers` | 이 리포트에서 연습한 답변(최근 것부터). 질문 글, 내 답, 피드백(모범 답변 포함)을 담아요 |
| `GET /plans`, `PUT /plans/{skill}`, `DELETE /plans/{skill}` | 보완 계획. 넣고 뺀 뒤의 목록을 돌려줘요 |
| `GET /notes`, `PUT /notes/{skill}` `{ text }` | 면접 노트. 스킬마다 하나예요 |
| `GET /reads`, `POST /reads` `{ keys }` | 읽음 표시. 원문을 한 번 열어 본 것의 키(공고는 `posting:아이디`, 글과 공모전은 `page:주소`, 700자까지)를 적어요. 한 번에 1000개까지 받고(로그인하며 그 기기에 쌓인 것을 올려요), 이미 적은 키는 그대로 둬요. 목록은 최근 것부터 3000개예요 |
| `GET /visits`, `PUT /visits/{section}` | 화면(explore, blogs, contests)마다 마지막으로 연 때. 사이드바의 New를 정해요. 처음 묻는 화면은 지금으로 적어서, 원래 있던 것이 New로 뜨지 않아요. 둘 다 `{ explore, blogs, contests }`를 돌려줘요 |
| `GET /progress/{id}` | `X-Progress-Id`로 보낸 AI 요청의 진행률 |

관리자(ADMIN)만 써요

| 메서드와 주소 | 하는 일 |
| --- | --- |
| `POST /admin/crawl?target=all` | 공고와 블로그, 공모전을 바로 모아요(202). 배치 앱이 몇 초 안에 시작해요. target은 all, postings, blogs, contests. 이미 돌고 있거나 배치가 아직 집어 가지 않은 요청이 있으면 409(C4093) |
| `GET /admin/crawl/sources` | 모으는 곳과 마지막 결과(때, 더한 수, 오류) |

AI를 쓰는 요청(`POST /resumes`, `POST /resumes/link`, `POST /resumes/github`, `POST /resumes/{id}/projects`, `POST /resumes/{id}/projects/{project}/revise`, `POST .../portfolio`, `POST .../portfolio/{section}/revise`, `POST /reports`, `POST /reports/{id}/rerun`, `GET /reports/{id}/reviews/{docType}`, `GET /reports/{id}/questions`, `POST .../answers`, `POST /labs/interview/answers`)은 `X-AI-Model` 헤더로 모델을 골라요. 없으면 기본 모델이고, `/config`의 `ai.models`에 없는 값이면 400(C4004)이에요. `/config`의 `ai`는 `{ defaultModel, models: [{ id, provider, label }] }`이고, 키가 없는 공급자의 모델은 빠져요.

## AI

- 공급자와 모델은 `application.yml`의 `ai`에 적어요. 지금은 OpenAI(gpt-6.1-sol 기본, gpt-6-luna, gpt-6-astra)와 Claude(claude-sonnet-5-5, claude-haiku-5-5, claude-opus-5-5)예요. 모델 아이디는 2026년 10월 문서 기준이라, 바뀌면 이 목록만 고쳐요. 키(`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`)가 있는 공급자만 켜져요.
- 모델 고르기(`AiService.resolve`): 헤더의 모델, 없으면 `AI_DEFAULT_MODEL`, 그 공급자의 키가 없으면 쓸 수 있는 첫 모델이에요. 쓸 수 있는 모델이 없으면 AI 없이 규칙으로 해요. 리포트는 고른 모델을 `ai_model`에 적어 두고 뒤에서 계산할 때 그 모델을 써요. 모으기는 기본 모델을 써요.
- 속도: 기다리는 시간은 대부분 모델이 생각하는 시간(추론 토큰)과 답의 길이예요. 그래서 이렇게 줄여요.
  - 생각하는 양(`AI_EFFORT`, 기본 low): OpenAI는 `reasoning.effort`, Claude는 `output_config.effort`로 보내요. 비우면 모델의 기본값(대체로 medium이나 high)이에요. gpt-6.1-sol은 none을 받지 않아서 low가 가장 낮아요.
  - 답을 짧게: 이력서는 AI가 역량만 돌려주고 문단은 서버가 규칙으로 나눠요(예전에는 원문을 다시 옮겨 써서 답이 몇 배 길었어요).
  - 나눠서 나란히: 리포트 글은 갭을 셋씩 묶어 AI를 동시에 불러요(`ReportAiWriter.GAPS_PER_CALL`). 첫 묶음이 해설도 써요. 진행률은 묶음들의 평균이에요(`Progress.split`).
  - 미리 만들기(`AI_PREFETCH`, 기본 true): 리포트를 다 만들면(`ReportCompletedEvent`) 서류 검증 세 가지와 예상 질문을 뒤에서 나란히 만들어 저장해요(`ReviewPrefetcher`, `QuestionPrefetcher`). 탭을 열면 저장된 것을 바로 보여주고, 아직 만드는 중이면 같은 일을 다시 부르지 않고 기다리며 그 진행률을 이어 보여줘요(`SingleFlight`). 대신 열지 않는 탭의 AI 비용도 들어요.
  - 2026년 10월 로컬 기록(ai_call)으로는 effort를 정하기 전 gpt-6.1-sol이 리포트 60초, 예상 질문 54초, 이력서 47초, 서류 검증 30초쯤 걸렸고, 같은 리포트를 claude-haiku-5-5는 23초에 썼어요.
- 호출(`AiHttp`): 429와 5xx는 한 번 더 보내고, 시간 제한은 `AI_TIMEOUT_SECONDS`(기본 90초)예요. OpenAI는 `status`가 completed가 아니거나 refusal이면, Claude는 `stop_reason`이 refusal이나 max_tokens면 실패로 봐요.
- 기록: 호출마다 `ai_call`에 공급자, 모델, 용도, 토큰 수, 걸린 시간, 성공, 오류를 남겨요. 서류 원문과 답은 남기지 않아요.
- 이력서(`ResumeAiAnalyzer`): 원문(3만 자까지, 개인정보 가림)과 스킬 사전의 이름을 보내고 역량만 받아요. 문단은 규칙으로 나눠요. 이름은 사전으로 한 번 더 모으고, 같은 스킬은 숙련도가 높은 것을 남겨요. 근거 문장이 원문에 없으면(띄어쓰기를 빼고 비교) 근거를 비우고 숙련도를 2까지 낮춰요. 서류의 `analyzedBy`에 모델 아이디나 rules가 남아요.
- GitHub 이력서(`ResumeProjectWriter`, 프롬프트 `github-project`): 레포마다 재료(`GithubRepoMaterials`: 레포 정보와 주제, 언어 비율, 폴더 두 단계, README 6000자, 의존성 파일 다섯 개, 참여자, 내 커밋 80개와 PR 40개, 팀의 최근 커밋과 PR)를 개인정보를 가려 보내고, 이름, 한 줄 소개, 요약, 역할, 기술 스택, 문제 해결 경험(문제, 원인, 개선, 효과, 판단), 역량을 받아요. 예전 Lofy의 이력서 만들기 프롬프트를 옮겼어요. 팀이나 개인(참여자 둘 이상이면 team)과 기간(만든 달부터 마지막 푸시, 30일 안이면 진행 중)은 서버가 정해요. 역량 이름이 재료와 스택 어디에도 없으면 숙련도를 2까지 낮추고, 근거 앞에 레포 이름을 붙여요. 레포끼리 같은 역량은 숙련도가 높은 것을 남겨요. 프로젝트는 서류의 `projects`(JSON)에 두고, 서류 검증과 예상 질문이 읽도록 문단(제목 줄, 맡은 역할, 기술 스택, 문제 해결 경험마다 한 문단)으로도 풀어 둬요. AI가 없으면 레포 설명과 언어, 스킬 사전으로 채우고 문제 해결 경험은 비워요.
- 경험 고치기(`ResumeProjectWriter.revise`, 프롬프트 `github-problem`): 레포 재료, 프로젝트 요약, 지금 경험(사용자가 고쳤을 수 있어요), 서류의 다른 경험 제목(avoid, 10개까지), 요청 하나(`ProjectRevision`의 문장, 예전 Lofy의 ResumeRevision)를 보내 경험 하나를 받아요. 사용자가 채운 숫자와 글은 지우지 않게 해요. 재료는 계정과 레포마다 Redis(`github:material:v1:*`)에 6시간 둬서 고칠 때마다 GitHub를 다시 부르지 않아요(`GithubRepoMaterials.cached`). AI를 쓸 수 없으면 규칙으로 대신하지 않고 503(C5031)이에요. 직접 고친 글과 AI의 글은 긴 대시, 가운데점, 화살표를 쉼표로 바꾸고, 제목과 소개는 한 줄, 문제 해결 칸은 세 줄까지로 다듬어요.
- 포트폴리오(`PortfolioWriter`, 프롬프트 `portfolio`, `portfolio-revise`): 예전 Lofy의 포트폴리오 만들기를 옮겼어요. 항목과 항목마다의 안내는 `PortfolioSection`, 고치기 요청은 `PortfolioRevision`이에요. 레포 재료와 이력서의 프로젝트 요약을 보내고 항목마다 제목 없는 마크다운 본문을 받아요. 노션에 그대로 붙여 넣는 글이라 소개는 친근한 존댓말, 역할 요약과 문제 해결은 격식체예요. 자료로 알 수 없는 수치는 "[직접 입력: ...]"으로 남겨요(항목마다 둘까지). 받은 글과 직접 고친 글은 특수문자와 이모지를 걷어 내고 #, ## 머리글은 ###로 낮춰요(6000자까지). 포트폴리오는 프로젝트의 `portfolio`(서류의 `projects` JSON 안)에 항목 순서대로 두고, 서류 검증이 읽도록 항목마다 "포트폴리오 항목 이름" 문단(마크다운 기호를 뺀 글)으로도 풀어 둬요.
- 리포트(`ReportAiWriter`): 규칙 계산이 끝난 뒤 공고, 서류, 갭(종류 포함)을 보내 해설과 갭마다 근거, 보완 방법(부족과 보완만), 어필 포인트와 주의(강점만), 예상 질문 둘을 받아요. 점수와 갭 종류는 바꾸지 않아요. 비거나 모자란 칸은 규칙의 글을 둬요.
- 서류 검증(`ReviewAiWriter`): 관점(docType), 공고, 갭, 문단 여덟 개, 기술 블로그 최근 글 제목 셋을 보내요. 부합도는 규칙대로(리포트 적합도 60%, 좋아요 문단 비율 40%) 계산해요. AI가 쓴 검증은 `document_review`에 리포트와 문서 종류마다 저장하고 다시 써요.
- 예상 질문(`InterviewAiWriter`): 질문을 확률 순서로 14개까지 받아 `q-1`부터 아이디를 붙이고 `interview_question_set`에 저장해요. 규칙으로 만든 질문도 저장해서 연습 답변이 늘 같은 아이디로 찾아요. 확률은 0에서 1로 자르고, 모르는 유형은 tech, 모르는 출처는 corpus로 봐요.
- 연습 채점: 점수(0에서 100), 좋았어요, 보완할 점, 이렇게 말해 보세요, 꼬리 질문, 모범 답변(modelAnswer, 이렇게 답했으면 좋았어요)을 받아요. 모범 답변은 지원자가 말한 경험을 바탕으로 빠진 답변 포인트를 채우고, 없는 경험이나 숫자는 지어내지 않아요. 빈 칸은 규칙의 문장으로 채우고, 답변과 피드백은 `practice_answer`에 남겨 `GET .../questions/answers`로 다시 보여줘요. 모범 답변을 더하기 전에 저장한 답변은 modelAnswer가 null이에요.
- 면접관 성격(`InterviewerPersona`): 화면에서 고른 면접관에 따라 채점이 달라져요. balanced(실무 팀장)는 보통의 기준, friendly(다정한 선배)는 경험과 협업을 중요하게 보고 조금 후하게 매기며 칭찬부터 해요, strict(깐깐한 기술 리드)는 정확성과 근거를 엄격하게 보고 박하게 매기며 빈틈을 파고드는 꼬리 질문을 해요. AI에는 성격 설명(`description`)을 넘기고(`answer.md`), AI를 쓸 수 없으면 규칙 점수에 `scoreShift`(0, +6, -10)를 더하고 말투를 바꿔요. 모범 답변과 사실 판단은 성격과 상관없이 같아요.
- 면접관마다 질문: 예상 질문은 리포트마다 질문 묶음 하나(`interview_question_set`)에 저장하고, 면접관마다 따로 만든 질문을 같은 묶음에 더해요(DB 구조는 그대로예요). 어느 면접관의 질문인지는 아이디 앞부분으로 나눠요(실무 팀장 `q-1`, 다정한 선배 `friendly-q-1`, 깐깐한 기술 리드 `strict-q-1`, `InterviewerPersona.ofQuestionId`). 질문 목록은 그 면접관의 질문만 돌려주고, 연습 채점은 질문 아이디로 면접관의 질문을 찾아요. AI에는 면접관이 묻는 방식(`questionFocus`)을 넘기고(`questions.md`), AI를 쓸 수 없으면 규칙 질문에서 면접관이 먼저 묻는 유형(`focus`) 순서로 골라 아이디를 바꿔요(`ruleQuestions`). 리포트를 다 만든 뒤 미리 만드는 질문은 실무 팀장의 것뿐이고, 다른 면접관의 질문은 처음 물을 때 만들어요. 같은 리포트의 다른 면접관 질문을 동시에 만들면 늦게 저장한 쪽이 앞의 것을 덮을 수 있어요(드물어서 잠금은 두지 않았어요).
- 리포트를 지우면 서류 검증, 질문, 연습 답변이 DB에서 같이 지워져요(`ON DELETE CASCADE`).

## 진행률

AI를 기다리는 화면이 실제로 얼마나 됐는지 보여주려고 진행률을 남겨요(`progress` 도메인).

- 동기 요청(`POST /resumes`, `POST /resumes/link`, `POST /resumes/github`, `POST /resumes/{id}/projects`, `POST .../projects/{project}/revise`, `POST .../portfolio`, `POST .../portfolio/{section}/revise`, `GET /reports/{id}/reviews/{docType}`, `GET /reports/{id}/questions`, `POST .../answers`): 화면이 `X-Progress-Id` 헤더(`[A-Za-z0-9-]{8,64}`)를 붙이면, 요청이 끝날 때까지 `GET /progress/{id}`로 `{ progress, stage, status }`를 물어요. 계정마다 따로 둬서 남의 진행률은 읽을 수 없고, 시작 전이면 0%, waiting이에요.
- 리포트: `GET /reports/{id}`에 `progress`와 `stage`가 붙어요. done이면 100, done이에요.
- 저장: Redis `progress:user:이메일:아이디`, `progress:report:아이디`에 15분 동안 둬요. 서버가 여러 대여도 같은 값이에요. 1% 이상 바뀌거나 단계가 바뀔 때만 써요.
- 계산(`Progress`): 단계마다 구간을 정해요. 이력서는 reading 0에서 12(링크는 15), analyzing 92까지, saving 99까지. GitHub 이력서와 레포 더하기는 reading 20까지(레포를 하나 읽을 때마다), analyzing 92까지(레포마다 경험과 포트폴리오 두 몫으로 나눠 나란히 써요), saving 99까지. 경험 고치기와 포트폴리오 항목 고치기는 preparing 20, revising 97, saving 99, 포트폴리오 쓰기는 preparing 15, writingPortfolio 97, saving 99예요. 리포트는 queued 0에서 5, preparing 10, calculating 20, writing 96, saving 99. 서류 검증은 preparing 8, reviewing 97. 예상 질문은 preparing 8, writingQuestions 98. 채점은 질문이 없으면 writingQuestions 5에서 50을 먼저 하고 grading 97까지예요. 끝나면 100, done이고 실패하면 status가 failed예요. 진행률은 줄지 않아요.
- AI 단계 안(`AiService.generate`): AI 답을 스트림으로 받아요(OpenAI `stream: true`의 `response.output_text.delta`, Claude `stream: true`의 `content_block_delta`). 첫 글자가 오기 전(모델이 생각하는 동안)은 단계의 25%까지 시간에 따라 천천히 오르고, 글자가 오기 시작하면 받은 글자 수를 어림한 답 길이(expectedChars)로 나눠 채워요. 어림한 길이는 이력서가 원문 길이, 리포트가 갭 수, 서류 검증이 문단 길이, 질문이 3600자, 채점이 1500자예요. 실제 답이 더 짧으면 끝에서 한 번에 100%로 가요.
- 일반 응답: `/api/*` 응답은 다 만든 뒤에 `Content-Length`와 `ETag`를 붙여요(`ShallowEtagHeaderFilter`, `common/web`). 화면은 받은 바이트를 Content-Length로 나눠 불러오는 정도를 퍼센트로 보여주고, 같은 응답이면 304로 다시 받지 않아요.
- 스트림은 이벤트를 받기 전 429, 5xx, 연결 오류면 한 번 더 보내고, 전체 시간이 `AI_TIMEOUT_SECONDS`(기본 180초)를 넘으면 끊어요.

## 공고와 기술 블로그 모으기

- 모으기는 배치 앱(`javadda-batch`)에서만 돌아요. `CrawlService`가 `crawl.cron`(기본 매일 새벽 4시, 한국 시각)에 돌고, 배치를 띄울 때도 한 번 모아요(`crawl.on-startup`). 관리자가 `POST /admin/crawl`을 누르면 API가 Redis `crawl:request`에 요청을 남기고(10분 동안), 배치가 `crawl.poll-ms`(기본 5초)마다 읽어 지우고 돌려요(`CrawlSignal`). 배치는 도는 동안 `crawl:running`을 2분짜리로 잡고 30초마다 늘려서, 배치가 죽으면 잠시 뒤 저절로 풀려요. API의 `GET /admin/crawl/status`는 둘 중 하나라도 있으면 running이에요. 배치가 꺼져 있으면 요청은 10분 뒤 사라져요. 한 번에 하나만 돌고, 한 곳이 실패해도 나머지는 계속해요. 결과는 `crawl_source`의 lastRunAt, lastAdded, lastError에 남아요.
- 모으는 곳(`crawl_source`, 시드는 `seed/crawl-sources.json`)
  - 공고: 토스(채용 API), 카카오(채용 API), 네이버(목록 API), 우아한형제들(채용 API), 쿠팡과 당근(Greenhouse 보드), 라인(채용 사이트 page-data, LINE Plus), 무신사와 직방(그리팅 채용 페이지의 __NEXT_DATA__). 직군으로 거르지 않고 모든 공고를 읽어요
  - 블로그: 토스, 카카오, 네이버 D2, 우아한형제들, 쿠팡, 라인(LY), 당근, 무신사, 직방, 원티드의 RSS나 Atom 피드
  - 컬리, 마이리얼트립, 야놀자는 그리팅, 크래프톤은 Greenhouse로 모아요. 야놀자는 채용 페이지에 공개 공고 자료가 비어 있어서 공고가 없을 수 있어요.
  - 두나무, 원티드랩, 오늘의집은 공고를 모으지 못해요(공개 채용 API나 페이지 자료를 찾지 못했어요). 오늘의집은 블로그 피드도 없어요. 이 기업들은 시드 공고와 시드 블로그 글만 있어요.
- 공고 흐름(`PostingCrawler`): 직무와 상관없이 처음 보는 공고만 출처마다 `crawl.max-new-postings-per-source`(기본 20)개까지 본문을 읽어요. AI가 한국 근무인지, 직군(개발이 아니면 other), 경력(3년 넘게 요구하면 버려요), 지역, 필수와 우대 역량(개발이 아니면 엑셀, Figma 같은 직무 역량), 소개, 마감을 정리해요. 필수 역량을 하나도 못 뽑으면 버려요. AI가 없으면 제목과 스킬 사전으로 어림하고(개발 제목이 아니면 other) 해외 근무지와 "경력"만 적힌 공고, 사전에 있는 스킬이 없는 공고는 버려요. 읽은 공고는 버린 것까지 `crawled_item`에 남겨서 다시 AI로 읽지 않아요.
- 원문 주소는 채용 페이지의 공고 상세 주소예요. Greenhouse가 회사 첫 화면 주소를 주는 보드(당근)는 상세 주소를 따로 만들어요(`GreenhouseSource.DETAIL_URLS`). 이미 올린 공고도 모을 때마다 지금 주소로 맞춰요.
- 공고 아이디는 `기업아이디-채용페이지아이디`(`toss-6576715003`)예요. 모은 공고는 `origin`이 CRAWL이고, 채용 페이지 목록에서 사라지면 `closed_at`을 적어 목록(`GET /postings`)에서 빼요. 다시 나타나면 열어요. 공고 목록을 하나라도 받으면 시드 공고(SEED)는 모두 닫아요. 시드 공고의 원문 주소는 회사 채용 첫 화면이라 "원문 보기"가 대표 사이트로 가서, 실제 공고와 섞지 않아요. 닫힌 공고도 리포트에서는 그대로 열려요. 목록을 하나도 못 받은 날은 사이트가 바뀌었을 수 있어서 아무것도 닫지 않아요.
- 블로그 흐름(`BlogCrawler`): 피드에서 처음 보는 글만 블로그마다 `crawl.max-new-posts-per-blog`(기본 5)개까지 AI가 요약하고 주제(14개 중 셋까지)와 기술을 붙여요. 새 글이 있으면 최근 글 15개로 요즘 고민 분석(headline, analysis, concerns, interview)을 다시 써요. AI가 없으면 본문 앞 두 문장과 낱말로 어림한 주제, 스킬 사전의 기술을 넣고 분석은 그대로 둬요. 글 아이디는 `post-` + 원문 주소 해시예요.
- 블로그 총정리(`BlogOutlookWriter`, 프롬프트 `blog-outlook`): 블로그를 모은 뒤(ALL, BLOGS, 모으지 않고 띄울 때의 COMPANIES) 새 글이 있었거나, 총정리가 없거나, 7일이 지났으면 다시 써요. 최근 넉 달 모든 기업의 글 60개까지, 주제마다 쓴 기업 수와 글 수와 늘고 있는지(최근 두 달이 그 전 두 달보다 많고 둘 이상), 열린 공고가 많이 적은 역량 25개와 공고 수를 보내고, 요즘 고민 한 문장, 흐름과 채용 예측 한 문단, 주제 셋(고민, 준비), 역량 여섯에서 여덟(까닭)을 받아요. 주제의 기업과 늘고 있는지, 역량의 공고 수는 서버가 센 값을 붙이고, 역량은 스킬 사전 표기로 맞춰요. `blog_outlook`에 줄 하나(id 1)로 덮어써요. AI가 없거나 답하지 않으면 그대로 둬요.
- 안전: https만, 정해 둔 도메인(`CrawlHttp.ALLOWED_HOSTS`)과 하위 도메인으로만 요청하고, 리다이렉트한 곳도 다시 확인해요. 피드는 DOCTYPE과 외부 엔티티를 막고 읽어요(XXE). 같은 사이트에는 `crawl.request-delay-ms`(기본 500ms) 간격으로 요청해요.
- 고용24(`Work24Source`, `PostingCrawler.crawlBoard`): 여러 기업의 공고가 모인 출처예요. `WORK24_API_KEY`가 있어야 돌고, 없으면 `lastError`에 남기고 넘어가요. 일반 채용정보(210L01)는 기업회원 키만 받아요. 개인회원 키면 고용24가 "개인회원은 사용할 수 없는" 오류를 돌려주고, 그때 공채속보(210L21, 상세 210D21)를 읽어요. 키를 바꾸면 저절로 일반 채용정보로 넘어가요. 공채속보는 중견기업과 공공기관 공고 400건 안쪽이 전부 오고, 직무와 상관없이 상세를 읽어 정리해요. 일반 채용정보는 낱말(`WORK24_KEYWORDS`, 비우면 낱말 없이 전체)마다 최신 공고를 100개씩 `WORK24_PAGES`쪽 읽어 합치고, 최소 경력이 3년을 넘는 공고는 AI에 보내기 전에 버려요. 처음 보는 공고를 한 번에 `WORK24_MAX_POSTINGS`(기본 100)개까지 AI로 정리해요. 본문 API는 응답 글자만 통째로 읽고, 실패하면 목록 내용으로 정리해요. 기업은 공고를 올릴 때 `CompanyStore.ensureBoardCompany`가 만들어요. 업종은 고용24가 보내는 값이고(비면 기업), 공공기관이나 공기업으로 온 국립대 병원과 대학(이름에 병원, 의료원, 대학교, 학교법인)은 병원, 대학으로 바꿔 저장해요(`boardIndustry`). 나누기 전에 저장한 기업은 배치를 켤 때 한 번 고쳐요(`CompanyStore.relabelInstitutions`). 아이디는 사업자등록번호를 드러내지 않게 해시(`w24-...`)로 만들고, 순서는 `Company.BOARD_ORDER`(1000)라 응답의 `featured`가 false예요. 프론트엔드는 이 기업을 기업 버튼 줄에 보여주지 않아요. 고용24 공고의 `source`는 worknet이에요. 목록을 다 읽지 않아서 목록에 없다고 닫지 않고, 마감이 지났거나 마감일 없이 `WORK24_MAX_OPEN_DAYS`(기본 60일)가 지나면 닫아요(`closeExpiredBoardPostings`). 인증키가 URL에 들어가서 `CrawlHttp.masked`로 오류 기록과 로그에서 가려요.
- 공공기관(`AlioSource`): 재정경제부 공공기관 채용정보 조회서비스(청년 일자리 올인원, `opendata.alio.go.kr/new/v1/recruit`)예요. `ALIO_API_KEY`가 있어야 돌아요. 공공데이터포털의 조회서비스(`apis.data.go.kr/1051000/recruitment`, 키는 `DATA_GO_KR_API_KEY`)는 같은 자료를 GET으로 줘서, 공고를 섞지 않고 올인원이 실패할 때만 불러요. 두 곳의 키는 서로 바꿔 쓸 수 없어요. 안내에 적힌 `/v1/...` 주소는 첫 화면으로 돌려보내서 `/new/v1/...`을 불러요. 조건은 주소에 담고 POST로 부르며, `Content-Type: application/json`이 없으면 406이에요(`CrawlHttp.postJson`). 진행 중인 공고를 직무와 상관없이 다 읽어요. 공고의 `source`는 public이고, 나머지 흐름은 고용24와 같아요. 공공기관은 공채속보에도 있어서, 기업은 이름으로 가려내고 같은 기관에 같은 제목의 열린 공고가 있으면 AI 없이 건너뛰어요.
- 기업 분류(`Company.category`, `CompanyClassifier`): service, saas, commerce, finance, ai, it-service, manufacturing, public, other 중 하나예요. 응답의 `category`로 나가고, 프론트엔드는 공고 탐색과 마감 달력에서 기업 대신 이 분류로 골라요. 시드 기업 12곳은 시드에 적혀 있어요. 나머지는 모으기가 끝날 때 한 번에 50곳까지 정해요. 업종이 공공기관이면 public, 이름이 금융사면 finance로 AI 없이 정하고, 나머지는 열린 공고를 읽어 AI에 물어요(`ai/prompts/company.md`). AI가 없으면 비워 두고 다음에 다시 정해요. 배치를 띄울 때 모으기를 꺼 뒀어도 분류는 돌아요(`CrawlTarget.COMPANIES`). 틀린 분류는 DB의 값을 고치면 다시 바뀌지 않아요.
- 공모전(`ContestCrawler`): 모으기가 ALL이나 CONTESTS일 때(모으지 않고 띄울 때의 COMPANIES는 공모전이 하나도 없을 때만) 네 사이트의 목록만 읽어요. 상세 페이지는 읽지 않고 AI도 쓰지 않아요. 한 사이트가 실패해도 나머지는 저장해요. 같은 사이트의 다음 쪽은 `crawl.request-delay-ms` 뒤에 불러요.
  - 링커리어: 화면이 쓰는 GraphQL(`api.linkareer.com/graphql`, `activities`, activityTypeID 3, status OPEN)을 50개씩 20쪽까지. 날짜는 밀리초예요.
  - 캠퍼스픽: 목록 API(`api2.campuspick.com/find/activity/list`, 폼 POST, target 1, sort deadline)를 50개씩 읽고, 마감한 것만 남은 쪽에서 멈춰요. 분야는 번호(101 기획/아이디어부터 109 기타)라 `CampuspickSource.CATEGORIES`로 이름으로 바꿔요.
  - 위비티: 목록 HTML(`?c=find&s=1&gp=쪽`)을 30쪽까지 정규식(`WevitySource.ROW`)으로 읽어요. 마감일 대신 D-28만 있어서 오늘에서 셈하고, 다른 사이트에 마감일이 있으면 그쪽을 믿어요. 목록에 포스터가 없어서 위비티에만 있는 공모전은 그림이 없어요.
  - 씽굿: 목록 JSON(`thinkcontest.com/thinkgood/user/contest/subList.do`, searchProcess ING)을 한 쪽 10개씩 60쪽까지. 상금은 씽굿만 줘요. 포스터는 목록의 poster_path와 poster_name을 씽굿 그림 주소(`/thinkgood/common/display.do`)로 이어요.
  - 같은 공모전: 제목을 소문자로 바꾸고 "(~11/10)" 같은 꼬리와 글자, 숫자가 아닌 것을 지운 값의 해시(`c-...`)가 아이디예요. 사이트가 달라도 이 값이 같으면 한 줄로 합치고, links에 사이트마다 주소를 더하고 주최, 그림, 상금, 시작일은 빈 칸만 채워요.
  - 분야(`ContestCategory`): it, idea, marketing, video, design, naming, writing, science, startup, thesis, arts, etc예요. 사이트의 분야 이름을 / 와 쉼표로 나눈 낱말마다 맞추고, 제목에 해커톤, 코딩, 소프트웨어, 앱 개발 같은 말이 있으면 it을 더해요. 모을 때마다 그날 읽은 사이트들로 다시 정해요.
  - 공모전은 지우지 않고 DB에 쌓아요(공고도 지우지 않고 `closedAt`으로 닫아요). 열린 목록(`findOpen`)은 마감이 지나지 않은 것과, 마감을 모르는데 30일(`ContestRepository.KEEP_UNSEEN_DAYS`) 안에 어느 사이트에 보인 것이에요.
  - 사이트 화면이 바뀌면 그 사이트의 `contest/service/source/*Source`만 고쳐요.
- 운영 DB는 `ddl-auto: validate`라서 배포 전에 공모전 테이블을 만들어야 해요.

  ```sql
  CREATE TABLE contest (
    id VARCHAR(40) NOT NULL PRIMARY KEY,
    title VARCHAR(500) NOT NULL,
    organizer VARCHAR(300) NULL,
    categories TEXT NOT NULL,
    start_date DATE NULL,
    deadline DATE NULL,
    image_url VARCHAR(1000) NULL,
    prize VARCHAR(200) NULL,
    links TEXT NOT NULL,
    first_seen_at DATETIME(6) NOT NULL,
    last_seen_at DATETIME(6) NOT NULL
  ) DEFAULT CHARSET=utf8mb4;
  ```
- 운영 DB는 `ddl-auto: validate`라서 배포 전에 블로그 총정리 테이블을 만들어야 해요.
  `CREATE TABLE blog_outlook (id BIGINT NOT NULL PRIMARY KEY, headline VARCHAR(500) NOT NULL, summary TEXT NOT NULL, themes LONGTEXT NOT NULL, skills LONGTEXT NOT NULL, generated_at DATETIME(6) NOT NULL);`
- 운영 DB는 `ddl-auto: validate`라서 배포 전에 새 컬럼을 더해야 해요.
  `ALTER TABLE company ADD COLUMN category ENUM('AI','COMMERCE','FINANCE','IT_SERVICE','MANUFACTURING','OTHER','PUBLIC','SAAS','SERVICE') NULL;`
- 운영 DB는 enum 컬럼에도 값을 더해야 해요. 안 하면 출처를 넣다가 서버가 뜨지 않을 수 있어요.
  `ALTER TABLE crawl_source MODIFY kind ENUM('ALIO','BLOG_RSS','GREENHOUSE','GREETING','KAKAO','LINE','NAVER','TOSS','WOOWA','WORK24') NOT NULL;`
  `ALTER TABLE job_posting MODIFY source ENUM('COMPANY','PUBLIC','WORKNET') NOT NULL;`
- 채용 페이지의 모양이 바뀌면 그 회사의 `source/*Source`만 고쳐요. 새 회사는 구현을 더하거나(같은 Greenhouse, 그리팅이면 시드에 한 줄) `crawl_source`에 줄을 더해요.

## 읽음 표시와 New

- 운영 DB는 `ddl-auto: validate`라서 배포 전에 아래를 먼저 실행해요.

```sql
CREATE TABLE read_mark (
  id bigint NOT NULL AUTO_INCREMENT,
  item_key varchar(700) NOT NULL,
  read_at datetime(6) NOT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_read_mark_user_key (user_id, item_key),
  KEY idx_read_mark_user (user_id, read_at),
  CONSTRAINT fk_read_mark_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE section_visit (
  id bigint NOT NULL AUTO_INCREMENT,
  section enum('BLOGS','CONTESTS','EXPLORE') NOT NULL,
  visited_at datetime(6) NOT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_section_visit_user_section (user_id, section),
  CONSTRAINT fk_section_visit_user FOREIGN KEY (user_id) REFERENCES user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

- 화면을 더하면 `VisitSection`과 `section_visit.section`의 enum 값을 같이 더해요.

## GitHub로 로그인

이메일과 비밀번호 말고 GitHub 계정으로도 로그인해요(`SocialLoginService`, `GithubLoginClient`). 카카오는 아직 없어요.

- 화면이 GitHub 권한 화면(`scope=read:user user:email`)으로 보내고, 돌아온 코드와 돌아올 주소(`redirectUri`, 화면의 `/auth/github/callback`)를 서버에 보내요. 서버는 코드를 토큰으로 바꿔 `/user`와 `/user/emails`를 읽고(인증된 대표 이메일), 토큰은 저장하지 않아요.
- 처음 오는 GitHub 계정은 그 이메일로 가입시켜요(이름은 GitHub 이름, 없으면 아이디). 비밀번호는 무작위 값이고 `social_only`가 true라 비밀번호로는 로그인할 수 없어요. 다음부터는 `github_id`로 찾아요.
- 그 이메일로 이미 이메일 가입한 계정이 있으면 합치지 않고 C4096이에요. 이메일 가입은 이메일을 인증하지 않아서, 남이 먼저 가입해 둔 계정에 GitHub 주인이 들어가는 일을 막으려는 거예요. 그 사람은 이메일로 로그인한 뒤 내 정보에서 GitHub를 연결해요.
- 연결(`POST /auth/social/github/link`)은 로그인한 계정에 GitHub를 붙여요. 다른 계정에 붙은 GitHub면 C4097이에요. 해제(`DELETE`)는 GitHub로만 가입한 계정이면 C4098이에요.
- OAuth App은 `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET`(`github.login.*`)이고, 비어 있으면 이력서 만들기의 GitHub 연결 App(`GITHUB_CONNECT_*`)을 같이 써요. 같이 쓰려면 그 App의 Authorization callback URL이 사이트 주소(https://javadda.hidly.dev)여야 `/auth/github/callback`도 받아요(GitHub는 콜백 주소 아래의 경로를 받아요). 둘 다 없으면 로그인 버튼이 나오지 않아요.
- 운영 DB는 `ddl-auto: validate`라서 비밀번호 초기화 표시와 이용 정지를 올리기 전에 아래를 먼저 실행해요.
  ``ALTER TABLE `user` ADD COLUMN password_change_required BIT(1) NOT NULL DEFAULT 0, ADD COLUMN suspended_at DATETIME(6) NULL, ADD COLUMN suspend_reason VARCHAR(200) NULL;``
- 내 정보(`GET /users/me`)에 `github`, `githubLogin`, `passwordSet`(GitHub로만 가입했으면 false), `kakao`(늘 false)가 있어요.
- 오류: 꺼져 있거나 모르는 서비스 C4006(400), GitHub 계정 확인 실패 C4018(401), 인증된 대표 이메일 없음 C4016(400), 이미 이메일로 가입함 C4096, 다른 계정에 연결됨 C4097, 마지막 로그인 방법 C4098(409).

| 메서드와 주소 | 기능 |
| --- | --- |
| `POST /auth/social/github` | `{code, redirectUri, deviceName?}`. 로그인(처음이면 가입)하고 토큰을 줘요. 로그인 없이 불러요 |
| `POST /auth/social/github/link` | `{code, redirectUri}`. 내 계정에 GitHub 연결 |
| `DELETE /auth/social/github/link` | 내 계정의 GitHub 연결 해제 |

운영 DB는 `ddl-auto: validate`라 배포 전에 아래를 먼저 실행해요.

```sql
ALTER TABLE `user` ADD COLUMN github_id BIGINT NULL, ADD COLUMN github_login VARCHAR(100) NULL, ADD COLUMN social_only BIT(1) NOT NULL DEFAULT 0, ADD UNIQUE KEY uk_user_github_id (github_id);
```

## GitHub 연결

- 연결: 화면이 GitHub 권한 화면(`scope=repo read:user`)으로 보내고, 돌아온 인가 코드를 `POST /github/connection`으로 보내요. 서버가 Client Secret으로 토큰을 바꾸고 `/user`를 읽어 `github_connection`에 계정마다 하나 저장해요. 토큰은 AES-GCM으로 암호화하고 응답에 내보내지 않아요(`GithubTokenCipher`).
- 레포를 읽을 때 GitHub가 401이면(사용자가 GitHub에서 권한을 거뒀으면) 연결을 지우고 404(C4047)예요. 화면은 다시 연결하라고 해요. 끊기(`DELETE`)는 GitHub에 준 권한(`DELETE /applications/{client_id}/grant`)도 거둬요. 실패해도 연결은 지워요.
- OAuth App의 repo 권한은 읽기와 쓰기가 같이 들어 있어요(GitHub가 읽기만 따로 주지 않아요). 서버는 GET만 부르고, 쓰기 권한이 걱정되면 읽기 전용 권한을 고를 수 있는 GitHub App으로 옮겨요.
- 조직의 레포는 조직이 OAuth App 접근을 막아 두었으면 목록에 나오지 않아요. 조직 관리자가 허락해야 해요.
- 운영 DB는 `ddl-auto: validate`라서 배포 전에 아래를 먼저 실행해요.

```sql
CREATE TABLE github_connection (
  id bigint NOT NULL AUTO_INCREMENT,
  access_token varchar(1000) NOT NULL,
  avatar_url varchar(500) DEFAULT NULL,
  connected_at datetime(6) NOT NULL,
  github_id bigint NOT NULL,
  login varchar(100) NOT NULL,
  name varchar(255) DEFAULT NULL,
  scopes varchar(255) DEFAULT NULL,
  user_id bigint NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_github_connection_user (user_id),
  CONSTRAINT fk_github_connection_user FOREIGN KEY (user_id) REFERENCES user (id)
);
ALTER TABLE resume ADD COLUMN projects LONGTEXT NULL;
```

## 진단 흐름과 계산 규칙

계산 규칙은 프론트엔드 `gap.ts`의 목 계산과 같아요. 한쪽을 바꾸면 다른 쪽도 같이 바꿔요.

- 스킬 사전(`skill`, `skill_alias`)이 표기를 하나로 모아요(스프링부트, springboot는 Spring Boot). 모르는 이름은 그대로 둬요. 축(언어, 프레임워크, 데이터베이스, 인프라, 협업, CS 기초)이 없으면 CS 기초, 시장 비율이 없으면 0.1, 변화가 없으면 0이에요. 사전은 처음 쓸 때 한 번 읽어 기억하고(`SkillService.getDictionary`), 스킬이나 강의를 바꾸면 `refresh()`를 불러요.
- 이력서 읽기(`ResumeAnalyzer`): PDF는 줄을 문단으로 이어 붙인 뒤 문장으로 나눠요. 스킬마다 이름과 별칭으로 찾아요. 앞뒤가 영문이나 숫자면 다른 낱말의 일부로 봐요(JavaScript 안의 Java, MySQL 안의 SQL). test, next, node는 찾지 않고, go, os, ts, js, sql, spring은 대소문자가 맞을 때만 세요(Go to market, Spring Batch는 빼요). 나온 횟수로 숙련도를 정해요(1번 1, 2번 2, 3번에서 4번 3, 5번에서 7번 4, 8번 이상 5). 한 일(구현, 개선 등)과 숫자로 된 성과가 같은 문장에 있으면 하나 더해요. 근거는 그런 문장을 먼저 골라 150자까지 둬요. 문단은 30자 이상, 12개까지예요.
- GitHub 링크: 레포 주소면 레포 설명, 언어, README를, 사용자 주소면 프로필 README와 포크가 아닌 레포 30개의 설명, 언어, 주제를 읽어요. `api.github.com`만 부르고, `GITHUB_TOKEN`이 있으면 붙여요(없으면 시간당 60번). 노션은 공개 페이지의 HTML에서 글자만 꺼내요. 링크는 https, 443 포트, github.com과 notion.so, notion.site만 받고 리다이렉트는 따라가지 않아요.
- 적합도(`FitCalculator`): 필수 역량 60%, 우대 역량 25%, 역량 폭(10개면 다 채워요) 15%예요. 역량마다 숙련도 3이면 1점이에요. 역량이 없으면 null이에요.
- 진단(`ReportService.createReport`): 같은 공고를 같은 서류로 만든 리포트가 있으면(실패 빼고) 그것을 돌려줘요. 없으면 같은 공고를 같은 서류로 만든 예전 리포트(실패한 것)만 지우고 pending을 저장한 뒤 202로 돌아가요. 다른 서류로 만든 리포트는 그대로 둬요. 다시 진단(`rerunReport`)은 그 리포트를 지우고 지금의 대표 이력서로 새로 만들어요. 커밋 뒤에 `ReportGenerator`가 다른 스레드에서 계산해 done으로 바꾸고, 실패하면 failed예요. 대표 이력서가 없으면 404(C4043), 역량이 비어 있으면 400(C4003)이에요.
- 리포트 계산(`ReportCalculator`)
  - 갭: 공고의 역량마다 숙련도 3 이상이면 강점, 1 이상이면 보완, 없으면 부족이에요. 부족, 보완, 강점 순서이고, 같은 묶음에서는 필수가 앞, 같은 요구면 시장 비율이 높은 것이 앞이에요. 부족과 보완에는 보완 방법 셋, 예상 소요(부족은 시장 비율 0.5 넘으면 4주, 아니면 3주, 보완은 2주), 올라갈 점수(필수 부족 9, 필수 보완 5, 우대 부족 4, 우대 보완 2), 강의 둘까지가 붙고, 강점에는 어필 포인트와 주의가 붙어요.
  - 점수 구성: 필수 역량(숙련도 3 이상 비율) 45%, 우대 역량(2 이상 비율) 20%, 프로젝트 근거(숙련도 3 이상 스킬 6개면 다 채워요) 20%, 요즘 뜨는 역량(변화 5 이상인 공고 스킬 중 가진 비율, 없으면 70점) 15%예요.
  - 레이더: 축마다 내 평균 숙련도에 스킬 수만큼(0.3씩, 1.5까지) 더하고, 요구는 공고가 그 축에 적은 스킬 수 + 2(최대 5, 없으면 1)예요.
  - 요구 변화: 공고 스킬 여섯 개까지, 12주의 공고 수를 시장 비율과 변화로 만들어요. 리포트 아이디로 난수를 정해서 다시 열어도 같아요. 실제 공고가 쌓이면 주간 집계로 바꿔요.
  - 강의는 부족과 보완의 강의에서 넷, 다른 공고는 같은 직군에서 적합도가 더 높은 셋이에요.
- 서류 검증(`DocumentReviewer`): 서류가 하나라 문서 종류마다 보는 관점을 달리해요. 숫자로 된 성과는 `ResultPattern`(1.8초, 40%, 3배처럼 단위가 붙은 숫자)으로 봐요.
  - 자기소개서: 문단마다 공고 역량이 나오고 성과가 있으면 좋아요와 면접 예상, 역량만 있으면 고쳐요, 성과만 있으면 고쳐요와 면접 예상, 둘 다 없는 마지막 문단에 빠진 필수 역량이 있으면 빠졌어요, 나머지는 고쳐요예요.
  - 이력서: 기술 스택 줄(필수 역량이 앞에 있으면 좋아요), 성과가 있는 문단 둘(좋아요와 면접 예상), 성과 문단이 없으면 고쳐요, 맡은 역할이 어디에도 없으면 빠졌어요예요.
  - 포트폴리오: 프로젝트 문단 셋(문제와 해결과 성과가 다 있으면 좋아요, 아니면 고쳐요와 면접 예상), 배포와 운영 이야기가 없으면 빠졌어요예요.
  - 부합도는 리포트 적합도 60%와 좋아요 문단 비율 40%예요. 더 어필할 점에는 그 기업 기술 블로그의 최근 글 제목을 넣어요.
- 예상 질문(`QuestionGenerator`): 성과가 있는 첫 문단(0.92), 강점 셋, 부족하거나 약한 필수 역량 둘, 직군별 공통 기출 둘, 기술 블로그 최근 글, 협업 질문으로 만들고 확률 순서로 돌려줘요. 기업별 기출 자료가 없어서 기출은 "백엔드 공통 기출"처럼 직군 공통으로만 적어요. 질문은 저장하지 않고 리포트와 서류로 매번 같게 만들어서, 아이디(`q-p-1`, `q-s-0`, `q-g-0`, `q-cs-0`, `q-b-0`, `q-c-0`)로 찾아요.
- 연습 채점(`AnswerGrader`): 40점에서 시작해 답변 포인트 하나마다 15점, 숫자 10점, 흐름을 잇는 말(먼저, 그래서, 결과, 이후, 때문) 10점을 더하고, 30낱말보다 짧으면 15점, 220낱말보다 길면 5점을 빼요. 20점에서 98점 사이예요. 모범 답변은 답변 포인트를 상황, 행동, 결과 순서로 잇는 말하기 틀이에요. 답변과 피드백은 `practice_answer`에 저장해요.
- 리포트를 만든 서류를 지우면 서류 검증과 예상 질문은 대표 서류로 해요. 재진단은 대표 서류로 하고, 대표가 없으면 그 리포트를 만든 서류로 해요.

## 시드 자료

`resources/seed`의 JSON은 프론트엔드 `gap.ts`(COMPANIES, POSTINGS, AXIS_OF, ALIASES, MARKET, COURSES)와 `blogs.ts`(DIGESTS)에서 옮겼어요. 서버를 띄울 때 테이블마다 비어 있으면 넣고, 이미 있으면 건드리지 않아요. 공고의 올린 날과 마감은 `postedDaysAgo`, `deadlineDaysLater`로 적어 두고 넣는 날을 기준으로 계산해요. 그래서 오래 띄운 로컬 DB에서는 마감이 지난 공고가 생겨요. 시드를 다시 넣으려면 그 테이블을 비우고 다시 띄워요. 끄려면 `SEED_ENABLED=false`예요.

## 환경 변수

`.env`는 절대 커밋하지 않아요. 로컬은 `application-local.yml`의 기본값으로 띄울 수 있어요. 비밀 값(`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`, `JWT_SECRET_KEY` 등)은 레포 루트의 `.env`에 `KEY=값`으로 적으면 서버가 읽어요(`spring.config.import: optional:file:.env[.properties]`, 서버를 레포 루트에서 띄울 때). yml에 키를 기본값으로 적지 않아요.

| 이름 | 쓰는 곳 |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | local(기본) 또는 prod |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | MariaDB |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Redis |
| `JWT_SECRET_KEY` | JWT 서명 키(Base64). 운영에서는 꼭 바꿔요 |
| `JWT_ACCESS_TOKEN_EXPIRE_TIME`, `JWT_REFRESH_TOKEN_EXPIRE_TIME` | 토큰 만료(ms). 기본 1시간, 7일 |
| `CORS_ALLOWED_ORIGINS` | 프론트엔드 주소(쉼표로 여러 개) |
| `SEED_ENABLED` (선택) | 시드 자료 넣기. 기본 true |
| `GITHUB_TOKEN` (선택) | GitHub API 토큰. 읽기 권한만 있으면 돼요. 링크로 올린 공개 레포를 읽을 때만 써요 |
| `GITHUB_CLIENT_ID`, `GITHUB_CLIENT_SECRET` (선택) | GitHub로 로그인에 쓰는 OAuth App. 비우면 아래 GitHub 연결 App을 같이 써요. 따로 만들면 Authorization callback URL을 `https://javadda.hidly.dev/auth/github/callback`(로컬은 `http://localhost:5173/auth/github/callback`)으로 둬요 |
| `GITHUB_CONNECT_CLIENT_ID`, `GITHUB_CONNECT_CLIENT_SECRET` (선택) | GitHub 계정 연결에 쓰는 OAuth App. 둘 다 있어야 `/config`의 `githubConnectClientId`가 채워지고 연결이 켜져요. 로그인용 OAuth App과 따로 만들고, Authorization callback URL은 사이트 주소(https://javadda.hidly.dev, 로컬은 http://localhost:5173)로 둬요. 화면은 그 아래 주소(`/app/resume/new`, macOS 앱은 `/resume/new`)로 돌아와요 |
| `GITHUB_TOKEN_SECRET` (선택) | 연결한 GitHub 토큰을 DB에 암호화해 두는 키(Base64, 32바이트). 비우면 JWT 서명 키에서 만들어요. 바꾸면 이미 연결한 계정은 다시 연결해야 해요 |
| `OPENAI_API_KEY`, `ANTHROPIC_API_KEY` (선택) | AI 공급자 키. 하나도 없으면 규칙으로만 계산해요 |
| `AI_DEFAULT_MODEL` (선택) | 기본 모델. 기본 gpt-6.1-sol |
| `OPENAI_BASE_URL`, `ANTHROPIC_BASE_URL` (선택) | 공급자 주소. 프록시나 시험용 서버를 쓸 때만 바꿔요 |
| `AI_EFFORT` (선택) | 모델이 생각하는 양(low, medium, high). 기본 low. 비우면 모델 기본값 |
| `AI_PREFETCH` (선택) | 리포트를 만든 뒤 서류 검증과 예상 질문을 미리 만들지. 기본 true |
| `AI_TIMEOUT_SECONDS` (선택) | AI 호출(스트림 전체) 시간 제한. 기본 180 |
| `CRAWL_ENABLED`, `CRAWL_CRON`, `CRAWL_ON_STARTUP`, `CRAWL_POLL_MS` (선택, 배치) | 모으기 켜기(기본 true), 시각(기본 `0 0 4 * * *`), 배치를 띄울 때 한 번 모으기(기본 true, 시험에서는 꺼요), 관리자 요청을 읽는 간격(기본 5000ms) |
| `WORK24_API_KEY` (선택) | 고용24 채용정보 Open API 인증키. 없으면 고용24 공고를 모으지 않아요 |
| `ALIO_API_KEY` (선택) | 청년 일자리 올인원(opendata.alio.go.kr)의 공공기관 채용정보 인증키. 없으면 공공기관 공고를 모으지 않아요 |
| `DATA_GO_KR_API_KEY` (선택) | 공공데이터포털의 공공기관 채용정보 조회서비스 키. 올인원과 같은 자료라 공고는 늘지 않고, 올인원이 실패하거나 키가 없을 때 대신 불러요 |
| `WORK24_KEYWORDS`, `WORK24_PAGES`, `WORK24_MAX_POSTINGS`, `WORK24_MAX_OPEN_DAYS` (선택) | 찾을 낱말(기본은 비워서 전체), 낱말마다 읽을 쪽(3), 한 번에 새로 읽을 공고 수(100), 마감일 없는 공고를 닫는 날(60) |
| `CRAWL_MAX_POSTINGS`, `CRAWL_MAX_POSTS`, `CRAWL_DELAY_MS` (선택) | 한 번에 새로 읽을 공고 수(20), 블로그 글 수(5), 요청 간격(500) |

## 실행

```
./gradlew :javadda-api:bootRun     # API. 로컬 프로필, MariaDB(localhost:3306/JAVADDA)와 Redis(localhost:6379)가 떠 있어야 해요
./gradlew :javadda-batch:bootRun   # 배치. 띄우자마자 모으지 않으려면 CRAWL_ON_STARTUP=false
./gradlew build                    # 모든 모듈 시험까지
./gradlew bootJar                  # javadda-api/build/libs/javadda-server.jar, javadda-batch/build/libs/javadda-batch.jar
```

Swagger UI는 `http://localhost:8080/swagger-ui.html`이에요.

## CI/CD

`.github/workflows/ci-cd.yml`이에요. PR은 시험만, main에 푸시하면 배포까지 해요.

- build: MariaDB와 Redis 서비스 컨테이너를 띄우고 모으기를 끈 채 `./gradlew build`로 모든 모듈을 시험하고 jar를 만들어요. 실패하면 시험 결과를 `test-reports`로 7일 올려 둬요. 이미지는 CI가 만든 jar 둘(app.jar, batch.jar)만 복사해서(Dockerfile에 RUN이 없어요) amd64와 arm64로 `ghcr.io/hiddenlightyouth/javadda-server:커밋`과 `latest`로 올려요.
- deploy: Secrets(`ORACLE_HOST`, `ORACLE_USER`, `ORACLE_SSH_KEY`)로 OCI 서버(arm64)에 붙어 `deploy/`의 세 파일을 보내고 `deploy.sh 이미지`를 돌려요. 실행할 때만 쓰는 GITHUB_TOKEN으로 ghcr에 로그인하고 끝나면 로그아웃해요.
- 서버: `/opt/javadda`에 `.env`(값은 `deploy/env.example` 참고), `docker-compose.yml`, 지금 이미지(`image.env`)가 있어요. compose는 같은 이미지로 app(app.jar, 메모리 4g)과 batch(batch.jar, 2g)를 띄우고 mariadb, redis를 함께 둬요. 두 앱 모두 `.env`를 읽어요.
- `deploy.sh`는 새 이미지로 바꾸고, `/api/v1/config`가 응답하고 배치가 시작 로그를 남기는지 180초 기다려요. 하나라도 안 되면 직전 이미지로 되돌려요. 직전 이미지에 batch.jar가 없으면(배치를 나누기 전 이미지) 배치는 멈춰 둬요.
- jar 경로나 이름을 바꾸면 `Dockerfile`과 `.dockerignore`를 같이 고쳐요. `.dockerignore`는 jar 둘만 열어 둬요.

## 텍스트 작성 규칙

- 리포트 해설, 갭 근거, 피드백, 질문처럼 화면에 나가는 글은 긴 대시, 가운데점, 화살표 기호 같은 특수문자를 쓰지 않아요. 쉼표나 마침표로 이어요.
- 말투는 친근한 존댓말(~해요, ~네요)이에요. 오류 메시지(`ErrorCode`)만 "~습니다"예요.
- 통계 용어는 쓰지 않고 "보통", "대체로"처럼 풀어 써요. 이모지는 쓰지 않아요.
- 조사는 `Josa`(eulReul, iGa, eunNeun, gwaWa, ieyo)로 붙여요. 영어는 읽는 소리로 어림해서 틀릴 수 있어요(Git을 "Git를"로).
- 코드 주석과 이 문서도 같은 말투로 써요.

## Git 작업 규칙

- 요청받은 작업이 끝나면 승인을 기다리지 않고 바로 커밋과 푸시를 함께 진행해요.
- 커밋 메시지는 "태그: 설명" 한 줄로, 40자 안팎의 명사형으로 끝내요(구현, 추가, 수정, 변경, 제거, 처리, 해결, 개선). 마침표는 붙이지 않아요. 예: `feat: 회원가입 기능 구현`, `fix: 공고 원문 주소 오류 수정`
- 큰 기능은 `~ 기능 구현`, 작은 덧붙임은 `~ 추가`, 조건은 `~ 시`, 항목이 둘이면 쉼표로 묶어요. 기술 용어(JWT, Redis, API 키)는 영어 그대로 써요.
- 사용할 수 있는 태그: `feat`, `fix`, `hotfix`, `refactor`, `chore`, `docs`, `settings`, `build`, `deploy`. `feat`는 한국어로, `docs`, `settings`, `build`, `deploy`는 짧은 영어로 써요(`build: add PDFBox dependency`).
- 이슈 번호를 알 때만 끝에 `(#번호)`를 붙이고, 본문은 변경 항목이 여럿일 때만 `- ` 목록으로 써요.
- 커밋 메시지에 파일명, 폴더명, 패키지명을 드러내지 않고 어떤 작업을 했는지만 적어요.
- 커밋 메시지에 Co-Authored-By 같은 협업자 표기를 절대 넣지 않아요. `.claude/settings.json`에 `"includeCoAuthoredBy": false`가 설정되어 있어요.
- 한 커밋에는 하나의 목적만 담고, 성격이 다른 작업은 커밋을 나눠요.

## API 키와 공개 API

외부 서비스가 우리 자료를 쓰도록 `/api/public/v1`을 열어요. 로그인 대신 요청 헤더 `X-API-Key`의 키로 막아요(`SecurityConfiguration`은 permitAll, 문지기는 `apikey/web/ApiKeyInterceptor`).

- 키(`ApiKey`, `api_key`)는 사용자가 이름, 사유, 서비스 주소, 권한을 적어 요청하면(POST /api-keys) 심사 중(PENDING)으로 만들어지고, 관리자가 승인(APPROVED)해야 써요. 거절(REJECTED)한 키는 다시 승인할 수 있고, 해지(REVOKED)한 키는 바꿀 수 없어요(C4095). 사용자는 심사 중과 사용 중을 합쳐 다섯 개까지예요(C4094).
- 요청할 때는 키를 만들지 않아요. 승인된 뒤 사용자가 발급(POST /api-keys/{id}/issue)하면 원문을 그 응답에서 한 번만 줘요. 다시 발급하면 새 키로 바꿔서 예전 키는 바로 C4015예요. 승인되지 않은 키는 발급할 수 없어요(C4099). 키 원문은 `jvd_`와 32바이트 무작위 값(base64url)이고, DB에는 SHA-256 값(`key_hash`)과 앞부분(`key_prefix`, jvd_와 여덟 글자), 발급한 때(`issued_at`)만 남겨요(`ApiKeys`). 발급 전에는 셋 다 null이에요.
- 운영 DB는 `ddl-auto: validate`라서 배포 전에 아래를 실행해요.
  `ALTER TABLE api_key MODIFY key_hash VARCHAR(64) NULL, MODIFY key_prefix VARCHAR(20) NULL, ADD COLUMN issued_at DATETIME(6) NULL;`
- 권한(`ApiScope`)은 `postings:read`, `companies:read`, `skills:read`, `stats:read`, `blogs:read`, `contests:read`예요. 요청한 권한(`requestedScopes`)과 관리자가 준 권한(`scopes`)을 따로 둬서 일부만 줄 수 있어요. 공개 API 메서드마다 `@RequireScope`를 붙여요. 새 공개 API를 더하거나 응답을 바꾸면 권한도 더하고 프론트의 문서(`src/lib/apiDocs.ts`)도 고쳐요.
- 한도는 키마다 1분(`perMinute`, 기본 60)과 하루(`perDay`, 한국 시각, 기본 1만)예요. Redis에 `api:rate:{키}:m:{분}`, `api:rate:{키}:d:{날짜}`로 세고(`ApiRateLimiter`), 넘으면 429(C429)와 `Retry-After`를 줘요. 응답에는 `X-RateLimit-Limit`, `X-RateLimit-Remaining`(오늘 남은 수)을 붙여요. Redis에 닿지 못하면 막지 않아요. 사용 기간(`expiresAt`)이 지나면 C4032예요.
- 키를 알 수 있는 호출은 막힌 것까지 모두 `api_request_log`에 남겨요(키, 권한, 메서드, 주소 모양, 응답 코드, 걸린 시간, IP). 응답 내용은 남기지 않아요. 1년이 지나면 매일 새벽 3시 40분에 지워요(`ApiRequestLogCleaner`). 마지막으로 쓴 때(`lastUsedAt`)는 1분에 한 번만 고쳐요.
- 오류: 키 없음 C4014(401), 없는 키나 재발급 전 키 C4015(401), 승인 전이나 해지 C4031(403), 기간 끝남 C4032(403), 권한 없음 C4033(403), 한도 넘음 C429(429).

| 메서드와 주소 | 기능 |
| --- | --- |
| `GET /api-keys/scopes` | 고를 수 있는 권한(value, label, description). API 문서가 쓰려고 로그인 없이 열어 둬요 |
| `GET /api-keys` | 내 키 목록(오늘 호출 수 포함) |
| `POST /api-keys` | `{name, purpose(10자 이상), site?, scopes}`. 키 하나(KeyView)를 돌려주고, 키 원문은 아직 없어요 |
| `POST /api-keys/{id}/issue` | 승인된 내 키 발급과 재발급. 응답 `{key, apiKey}`의 key는 이때 한 번만 줘요. 예전 키는 바로 막혀요 |
| `DELETE /api-keys/{id}` | 내 키 해지(심사 중이면 요청 거두기). 남의 키는 404 |
| `GET /api-keys/{id}/usage?days=` | 내 키의 호출량(1에서 365일) |
| `GET /admin/manage/api-keys` | `query`(키 이름, 요청자 이름과 이메일), `status`(all, pending, approved, rejected, revoked), 심사 중이 먼저 |
| `GET /admin/manage/api-keys/{id}`, `/{id}/usage` | 키 하나(요청자 포함)와 호출량 |
| `PUT /admin/manage/api-keys/{id}` | `{status?, scopes?, perMinute?, perDay?, expiresAt?, clearExpiry?, note?}`. 상태를 바꾸면 처리한 관리자와 때를 남겨요. 승인한 키는 권한이 하나 이상이어야 해요 |
| `GET /admin/manage/api-usage?days=` | 심사 중과 사용 중인 키 수, 모든 키의 호출량(키별 포함) |

호출량(`Usage`)은 합계(calls, errors는 4xx와 5xx, limited는 429, latencyMs 합), 날짜별(빈 날도 0), 권한별, 주소별, 키별(전체일 때만), 최근 30개예요.

공개 API(`openapi/PublicApiController`, 응답은 화면용과 따로 둔 `PublicDtos`). 공고 목록과 통계는 닫지 않았고 마감이 지나지 않은 공고만 봐요.

| 주소 | 권한 | 내용 |
| --- | --- | --- |
| `GET /api/public/v1/postings` | postings:read | `query`, `family`, `career`(고른 경력과 경력 무관), `company`, `sort`(recent, deadline), `page`, `size`(100까지). `{items, page, size, total, hasNext}` |
| `GET /api/public/v1/postings/{id}` | postings:read | 공고 하나(마감된 공고는 closedAt) |
| `GET /api/public/v1/companies`, `/{id}` | companies:read | `query`, `category`, 페이지. 로고는 사이트 주소(`public-api.site-url`, 기본 https://javadda.hidly.dev)를 붙인 전체 주소, 채용 중인 공고 수 |
| `GET /api/public/v1/skills`, `/{name}` | skills:read | `axis`로 걸러요. 별칭, 공고 비중(share), 6개월 변화(change), 하나면 추천 강의. 비중과 변화를 모르면 null이에요(화면 계산용 0.1 어림값을 내보내지 않아요, `knownShareOf`) |
| `GET /api/public/v1/stats/postings` | stats:read | 열린 공고 수, 이번 주 올라온 수와 마감 수, 상시 채용 수, 직군, 경력, 분류별 수, 공고 많은 기업 20곳, 많이 찾는 필수와 우대 역량 30개(비율) |
| `GET /api/public/v1/blogs`, `/blogs/outlook` | blogs:read | 화면의 /blogs와 같아요 |
| `GET /api/public/v1/contests` | contests:read | 마감하지 않은 공모전 전체(`PublicContestService`). `query`(제목과 주최), `category`(공모전 분야), `status`(all 기본, open 접수 중, upcoming 접수 예정), `sort`(deadline 기본, recent), 페이지. 항목은 `PublicDtos.Contest`로 화면용 칸에 `daysLeft`(오늘 마감이면 0, 모르면 null)와 `status`(open, upcoming, closed)를 더해요 |
| `GET /api/public/v1/contests/open`, `/upcoming` | contests:read | 지금 접수할 수 있는 것(시작일이 지났거나 모름), 접수 예정(시작이 가까운 순서) |
| `GET /api/public/v1/contests/closing?days=7` | contests:read | 오늘부터 days일 안에 마감(0은 오늘 마감, 90까지), 마감이 가까운 순서 |
| `GET /api/public/v1/contests/new?date=` | contests:read | 그날 처음 모은 공모전. `date`나 `from`과 `to`(31일까지, from만 주면 오늘까지), 없으면 오늘. 마감한 것도 나와요 |
| `GET /api/public/v1/contests/categories`, `/{id}` | contests:read | 분야 열두 가지마다 마감하지 않은 수(count)와 접수 중인 수(open), 공모전 하나 |

운영 DB는 `ddl-auto: validate`라 배포 전에 아래를 먼저 실행해요.

```sql
CREATE TABLE api_key (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name VARCHAR(100) NOT NULL,
  purpose VARCHAR(2000) NOT NULL,
  site VARCHAR(500) NULL,
  key_hash VARCHAR(64) NOT NULL,
  key_prefix VARCHAR(20) NOT NULL,
  requested_scopes VARCHAR(1000) NOT NULL,
  scopes VARCHAR(1000) NOT NULL,
  status ENUM('APPROVED','PENDING','REJECTED','REVOKED') NOT NULL,
  per_minute INT NOT NULL,
  per_day INT NOT NULL,
  expires_at DATETIME(6) NULL,
  note VARCHAR(1000) NULL,
  reviewed_by VARCHAR(255) NULL,
  reviewed_at DATETIME(6) NULL,
  created_at DATETIME(6) NOT NULL,
  last_used_at DATETIME(6) NULL,
  UNIQUE KEY uk_api_key_hash (key_hash),
  INDEX idx_api_key_status (status),
  CONSTRAINT fk_api_key_user FOREIGN KEY (user_id) REFERENCES user (id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE api_request_log (
  id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
  api_key_id BIGINT NOT NULL,
  scope VARCHAR(40) NULL,
  method VARCHAR(10) NOT NULL,
  path VARCHAR(200) NOT NULL,
  status INT NOT NULL,
  latency_ms BIGINT NOT NULL,
  ip_address VARCHAR(64) NULL,
  created_at DATETIME(6) NOT NULL,
  INDEX idx_api_request_log_key_created (api_key_id, created_at),
  INDEX idx_api_request_log_created (created_at)
) DEFAULT CHARSET=utf8mb4;
```

## 현재까지 구현된 기능

- 회원가입, 로그인, 토큰 재발급, 로그아웃, 내 정보
- 로그인한 기기(세션) 목록과 다른 기기 로그아웃, 로그인 기록
- 서버 기능 조회(/config)
- 기업 목록, 공고 목록과 검색과 정렬(적합도 포함), 공고 하나
- PDF, GitHub, 노션 서류 올리기와 역량, 문단 뽑기, 역량 고치기, 대표 이력서, 서류 지우기
- GitHub 계정 연결(비공개 레포 포함)과 고른 레포로 이력서와 포트폴리오를 함께 만들기와 만든 서류에 레포 더하기, 경험마다 AI로 고치기와 더하기, 직접 고치기, 프로젝트마다 포트폴리오 여덟 항목 쓰기와 항목마다 고치기
- 진단 리포트(202와 폴링), 재진단, 내 리포트 목록, 지우기
- 서류 검증(자기소개서, 이력서, 포트폴리오), 예상 면접 질문, 연습 답변 채점
- 보완 계획, 면접 노트, 역량 이름 추천, 기술 블로그 요약과 모든 블로그를 묶은 총정리
- 처음 띄울 때 시드 자료 넣기
- API 키 요청과 관리자 승인, 권한과 한도, 호출 기록, 공개 API(공고, 기업, 스킬, 통계, 기술 블로그, 공모전)
- AI(OpenAI, Claude)로 이력서 읽기, 리포트 글, 서류 검증, 예상 질문, 연습 채점. 요청마다 모델 고르기, AI를 못 쓰면 규칙 계산, 호출 기록
- AI 작업 진행률(단계와 퍼센트, 스트림으로 받은 글자 수 기준)
- 고용24 Open API(공채속보, 기업회원 키면 일반 채용정보)와 공공기관 채용정보 API로 공고 모으기
- 회사 채용 페이지 9곳의 공고와 기술 블로그 10곳의 글 모으기(매일, 관리자가 바로)
- 공모전 사이트 네 곳(링커리어, 캠퍼스픽, 위비티, 씽굿)의 공모전 모으기와 분야 나누기(매일, 관리자가 바로)

## 남은 작업

- 로그인하지 않은 진단: 이력서와 리포트 API는 로그인이 필요해서, 프론트엔드는 로그인하지 않았으면 서류를 올리거나 진단할 때 로그인 화면으로 보내요. 손님도 진단하게 하려면 브라우저 소유자 키(`X-Owner-Key`)로 손님 자료를 두고 로그인할 때 계정으로 옮기는 흐름이 필요해요.
- 공고의 직군에 개발이 아닌 직무(`other`)가 생겼어요. 프론트엔드 `gap.ts`의 JobFamily와 FAMILY_NAMES에 other를 더해야 직군 이름이 보여요. 예상 질문은 other면 직군 공통 기출을 붙이지 않아요.
- 프론트엔드는 이 서버의 API로 바뀌었어요(JAVADDA-frontend의 `src/lib/gap.ts`, `blogs.ts`). 사이드바는 공고 목록에 없는(닫힌) 공고의 리포트 제목을 못 그려서, `GET /reports`의 postingTitle과 companyName을 쓰게 바꿔야 해요.
- 프론트엔드가 부르는데 이 서버에 없는 API: 카카오 로그인, 앱에서 시작하는 소셜 계정 연결(`/auth/social/*/link/ticket`), 회원 탈퇴(`DELETE /users/me`), 사용량과 요금제(`/usage`), 평가와 버그 신고(`/feedback`), 예전 채팅 관리자 API와 `/ai-usage/*`, 예전 채팅 옮기기(`/users/me/chats/claim`)
- 실제 키로 AI 호출 확인: 개발할 때는 키가 없어서 OpenAI와 Claude 응답 모양을 흉내 낸 시험 서버로만 확인했어요. 운영 키로 한 번씩 불러 보고, 프롬프트의 결과 품질(숙련도 기준, 공고 걸러내기)을 표본으로 점검해요.
- 두나무, 원티드랩, 오늘의집 공고 모으기. 오늘의집 블로그는 피드가 없어 HTML 목록을 읽어야 해요.
- AI가 사전에 없는 스킬을 찾으면 레이더 축이 CS 기초로 잡혀요. 새 스킬을 `skill` 테이블에 축과 함께 더하는 흐름이 필요해요.
- 노션은 화면을 스크립트로 그리는 페이지가 많아 글자를 못 읽을 수 있어서 노션 API가 필요해요.
- 시장 비율과 12주 추세를 모은 공고의 주간 집계(`skill_trend_weekly`)로 바꾸기. 이제 공고가 쌓이기 시작해요.
- 기업별 면접 기출 코퍼스
- AI 사용량을 계정별로 묶고 요금제(`/usage`)와 잇기. 전체 호출 기록은 관리자 `/admin/manage/ai-calls`에서 조회해요
- 모으기 실패 알림(lastError가 이어지면)
- DB 마이그레이션(Flyway 같은 것). 운영 프로필은 `ddl-auto: validate`라 테이블을 따로 만들어야 해요
- 리포트 계산이 실패하거나 서버가 내려가 pending으로 남은 리포트를 다시 계산하기
- GitHub 연결은 실제 OAuth App으로 아직 확인하지 않았어요. 운영과 로컬의 OAuth App을 만들고 키를 넣은 뒤 연결, 레포 목록, 이력서 만들기를 한 번씩 확인해요.
- GitHub에서 재료를 모으는 부분(`GithubRepoMaterials.collect`)은 실제 OAuth 토큰으로 아직 확인하지 않았어요. 경험 고치기와 포트폴리오는 Redis에 넣은 재료로 실제 AI를 불러 확인했어요.
- 테스트 코드


## 관리자 페이지와 운영 API

프론트엔드는 관리자 계정의 계정 메뉴에서 관리자 페이지(`/admin`)를 열어요. 운영 현황, 회원, 채용공고, 기업, 데이터 수집, AI 호출 탭을 제공해요. 기존 Lofy 채팅 관리자 화면 대신 잡아따 데이터에 맞춘 API를 사용해요. `/config`의 `admin`은 true예요.

모든 운영 API는 Spring Security에서 ADMIN 권한을 검사해요. 요청마다 현재 DB의 권한을 사용하므로 강등 전 토큰의 관리자 클레임으로 접근할 수 없어요. 회원 상세는 전용 DTO로 반환하고 비밀번호와 Refresh Token은 반환하지 않아요. 회원 줄에는 GitHub로만 가입했는지(`socialOnly`)를 붙여요. 권한 변경과 로그인 해제, 비밀번호 초기화, 공고와 기업 수정, 수집처 변경은 실행한 계정과 대상 ID를 서버 로그에 남겨요.

| 메서드와 주소 | 기능 |
| --- | --- |
| `GET /admin/manage/overview` | 회원, 관리자, 공고, 기업, 이력서, 리포트, 공모전, 블로그 글, AI 호출과 실패 누적 수 |
| `GET /admin/manage/users` | 이름과 이메일 검색(`query`), 권한(`role=ALL/USER/ADMIN`), 상태(`status=ALL/ACTIVE/SUSPENDED`), 페이지 조회. 항목에 `passwordChangeRequired`, `suspendedAt`, `suspendReason`이 있어요 |
| `GET /admin/manage/users/{id}` | 회원 정보, 현재 기기 목록, 최근 로그인 20건 |
| `PATCH /admin/manage/users/{id}/role` | `{role: "USER" 또는 "ADMIN"}`. 내 계정 변경은 403. 변경 시 모든 세션과 예전 Refresh Token을 삭제해요 |
| `POST /admin/manage/users/{id}/password` | 비밀번호 초기화. 헷갈리는 글자(0, O, 1, l, I)를 뺀 12자 임시 비밀번호를 만들어 `{password}`로 이 응답에서 한 번만 돌려주고, 모든 세션과 예전 Refresh Token을 삭제해요. `passwordChangeRequired`를 켜서 회원은 다음 로그인 때 새 비밀번호를 정해야 해요(화면이 막아요). 내 계정은 403, GitHub로만 가입한 계정은 400(C4007) |
| `PATCH /admin/manage/users/{id}/suspension` | `{suspended, reason?}`. 정지하면 `suspendedAt`과 사유(200자까지)를 남기고 모든 세션을 삭제해요. 정지된 계정은 로그인(이메일, GitHub, 앱 코드)과 토큰 재발급이 403(C4034)이에요. 비밀번호를 확인한 뒤에 막아서 정지 여부로 비밀번호를 알아낼 수 없어요. 해제하면 둘 다 지워요. 내 계정은 403 |
| `DELETE /admin/manage/users/{id}/sessions` | 해당 회원의 모든 기기 로그인 해제. 내 계정에는 할 수 없어요 |
| `DELETE /admin/manage/users/{id}/sessions/{sid}` | 해당 회원 소유의 기기 하나만 해제. 다른 회원 소유의 세션이면 404 |
| `GET /admin/manage/postings` | 제목과 기업 검색(`query`), 상태(`status=ALL/OPEN/CLOSED`), 페이지 조회. OPEN은 closedAt이 없는 공고예요 |
| `PUT /admin/manage/postings/{id}` | 제목, 직군, 경력, 지역, 마감일, 필수 및 우대 역량, 요약, 원문 주소, 내림 상태(`closed`) 수정 |
| `GET /admin/manage/companies` | 기업명 검색(`query`), 노출 순서대로 페이지 조회 |
| `PUT /admin/manage/companies/{id}` | 이름, 대체 글자, 산업, 홈페이지, 기술 블로그, 분류, 노출 순서 수정 |
| `GET /admin/manage/ai-calls` | 최신 AI 호출부터 페이지 조회. `failed=true`면 실패만 조회. 줄마다 provider와 어림 비용(`cost`, 달러, 단가를 모르면 null) |
| `GET /admin/manage/ai-calls/{id}` | 호출 하나(`call`), 그때 보낸 입력(`input`)과 받은 답(`output`), 지금의 시스템 프롬프트 파일(`system`), 보관 일수(`retentionDays`). 입력과 답은 보관 기간이 지났거나 남기기 전 호출이면 null |
| `GET /admin/manage/ai-usage` | `days`(1에서 365, 0이면 전체, 기본 30) 동안의 AI 사용량. 합계(`total`: calls, failures, inputTokens, outputTokens, cost, unpricedCalls, latencyMs 합), 직전 같은 길이 기간(`previous`, 전체면 null), 날짜별(`daily`, 빈 날도 0으로), 모델별과 용도별(`models`, `purposes`, 비용 큰 순서, 모델은 label, provider, 100만 토큰당 단가), 원 환율(`krwPerUsd`) |
| `PATCH /admin/manage/sources/{id}` | `{enabled: true 또는 false}`로 수집처 활성화 변경. 다음 수집부터 적용 |
| `GET /admin/crawl/status` | `{running: boolean}` 수집 실행 여부 |

목록 응답은 `{items, page, size, hasNext}`예요. page는 0부터 100000까지, size는 1부터 100까지이고 기본은 20이에요. 검색어는 최대 200자이고 SQL 와일드카드를 일반 글자로 검색해요. 주소는 HTTP와 HTTPS만 허용해요. 입력값 길이와 enum을 검증해 잘못된 값은 400으로 반환해요.

공고를 내리면 closedAt만 설정하므로 기존 리포트를 삭제하지 않아요. 내린 공고를 다시 공개할 수도 있어요. 수집 공고의 편집 내용은 다음 수집에서 원문으로 갱신될 수 있어요. 기업 노출 순서는 0부터 999까지면 추천 기업, 1000 이상이면 추천 기업에서 숨김이에요. 일반 기업 데이터는 유지해요.

AI 비용은 `AiPricing`이 `application.yml`의 모델 단가(`ai.openai.models[]`와 `ai.claude.models[]`의 `input-price`, `output-price`, 토큰 100만 개당 달러)로 어림해요. 키가 없는 공급자의 모델도 지난 기록을 계산하려고 찾아요. 원 환율은 `ai.krw-per-usd`(`AI_KRW_PER_USD`, 기본 1400)예요. 단가가 바뀌면 이 설정을 고쳐요. 지금 값은 OpenAI GPT-6.1 Sol $2와 $10, GPT-6 Luna $0.10과 $0.50, GPT-6 Astra $10과 $50, Claude Sonnet 5.5 $2와 $10, Haiku 5.5 $0.10과 $0.50, Opus 5.5 $4와 $20(입력, 출력)이에요.

AI에 보낸 입력(사용자 메시지 JSON, 서류 원문 포함)과 받은 답(읽지 못한 답도)은 `ai_call_content`에 호출 아이디로 따로 남겨요(글자마다 20만 자까지). 시스템 프롬프트는 파일이라 남기지 않고 관리자 화면에는 지금 파일을 보여줘요. 보관 일수는 `ai.log-retention-days`(`AI_LOG_RETENTION_DAYS`, 기본 30)이고, 매일 새벽 3시 30분에 지난 것을 지워요. 0이면 남기지 않아요. 호출 기록(`ai_call`)은 지우지 않아요. 운영 DB는 `ddl-auto: validate`라 배포 전에 아래를 먼저 실행해요.

```sql
CREATE TABLE ai_call_content (
  call_id BIGINT NOT NULL PRIMARY KEY,
  input LONGTEXT NULL,
  output LONGTEXT NULL,
  created_at DATETIME(6) NOT NULL,
  INDEX idx_ai_call_content_created_at (created_at)
) DEFAULT CHARSET=utf8mb4;
```

관리자 도메인의 AdminRepository는 운영 화면용으로 여러 도메인을 조회하는 전용 저장소예요. 목록은 DB에서 페이징하고, 수정은 짧은 트랜잭션에서 수행해요. 새 테이블은 위의 `ai_call_content`와 API 키 절의 `api_key`, `api_request_log`예요. 최초 관리자 지정은 운영자가 기존 user 테이블의 role을 ADMIN으로 설정한 계정으로 로그인해요. 관리자 계정을 자동 생성하지 않아요.

수집 실행 요청은 접수할 때 실행 자리를 예약해 중복 요청에 409를 반환해요. 수집 결과 저장은 결과 필드만 갱신하므로 실행 중 변경한 enabled 값을 덮어쓰지 않아요. 공모전과 공공 채용 API의 전체 설정은 기존 서버 환경 변수로 관리해요.
