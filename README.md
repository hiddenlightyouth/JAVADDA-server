# [잡아따] 내 역량의 갭을 보는 취업 진단 서비스
우리는 항상 생각하죠, "이 공고에 나는 얼마나 맞을까?"
공고를 하나씩 읽으며 혼자 판단하는 대신, 내 역량의 갭과 채울 방법을 먼저 받아 보면 어떨까요?

<!-- 대표 이미지: GitHub에 이미지를 올린 뒤 아래 주소를 바꿔 주세요 -->
<!-- <p align="center"><img src="https://github.com/user-attachments/assets/..." alt="잡아따" width="100%" /></p> -->

# [잡아따] : SERVER

> **신입과 주니어 개발자를 위한 취업 갭 진단 서비스, 잡아따의 백엔드입니다.** <br/> **개발기간: 2026.10 ~ ing**

## 👋 배포 주소

> **잡아따 Service URL** : [잡아따 경험하기](https://javadda.hidly.dev) <br>
> **프론트 Github** : [프론트 Github](https://github.com/hiddenlightyouth/JAVADDA-frontend) <br>
> **백엔드 Github** : [백엔드 Github](https://github.com/hiddenlightyouth/JAVADDA-server) <br>

---

## 👨‍👩‍👧 팀원 소개
<div align="center">
    <table>
    <tr>
        <th width="33%"><a href="https://github.com/yunh03">전윤환</a></th>
        <th width="33%"><a href="https://github.com/Garden0728">Garden</a></th>
        <th width="33%"><a href="https://github.com/minsu33">백민수</a></th>
    </tr>
    <tr>
        <td width="33%"><img width="200" alt="전윤환" src="https://avatars.githubusercontent.com/u/57185499?s=200&v=4"></td>
        <td width="33%"><img width="200" alt="Garden0728" src="https://avatars.githubusercontent.com/u/113418319?s=200&v=4"></td>
        <td width="33%"><img width="200" alt="백민수" src="https://avatars.githubusercontent.com/u/257681691?s=200&v=4"></td>
    </tr>
    <tr>
        <th>BE</th>
        <th>BE</th>
        <th>BE</th>
    </tr>
<tr>
<td>
- 프로젝트 초기 세팅과 공통 응답, 예외 구조 설계<br>
- 공고, 이력서, 리포트, 서류 검증, 면접 연습 API 구현<br>
- OpenAI, Claude 공급자 연동과 요청별 모델 선택, AI 장애 시 규칙 계산 처리<br>
- AI 스트림 글자 수 기반 진행률, 응답 시간 단축(추론량, 답 길이, 병렬 호출, 미리 생성)<br>
- 회사 채용 페이지, 기술 블로그, 공모전 사이트 수집<br>
- GitHub 계정 연결로 비공개 레포까지 이력서와 포트폴리오 생성<br>
- 기기별 로그인 세션, 다른 기기 로그아웃, macOS 앱 로그인<br>
- 멀티 모듈 구조와 API, 배치 앱 분리, CI/CD 파이프라인 구성<br>
</td>
<td>
- 고용24 채용공고와 공채속보 수집<br>
- 공공기관 채용공고 수집(올인원, 공공데이터포털)<br>
- 기업 추가와 사업 분류<br>
- 면접관 성격에 맞춘 연습 답변 채점<br>
- 면접관별 예상 질문 AI 생성<br>
- 서버 배포<br>
</td>
<td>
- 같은 공고를 다른 이력서로 진단할 때 기존 리포트를 유지하도록 진단 흐름 수정<br>
</td>
</tr>
    </table>
</div>

---

## 🔥 프로젝트 소개

잡아따는 신입과 주니어 개발자가 가고 싶은 기업이나 공고를 기준으로 자기 역량의 갭을 확인하고, 채울 방법과 맞는 공고까지 받아 보는 취업 갭 진단 서비스입니다.

### 주요 기능
- 이력서(PDF, GitHub, 노션)를 올리면 역량과 숙련도, 근거 문장을 뽑습니다.
- GitHub 계정을 연결하면 고른 레포로 이력서의 프로젝트 경험과 포트폴리오를 작성합니다.
- 회사 채용 페이지와 공공 채용 API에서 공고를 매일 모아 필수, 우대 역량으로 정리합니다.
- 공고와 이력서를 비교해 적합도, 갭, 보완 방법, 예상 면접 질문을 담은 리포트를 만듭니다.
- 자기소개서, 이력서, 포트폴리오 관점으로 문단마다 서류를 검증합니다.
- 고른 면접관의 성격에 맞춰 예상 질문을 만들고 연습 답변을 채점합니다.
- 기업 기술 블로그를 요약하고, 공모전 사이트 네 곳의 공모전을 모아 분야별로 보여줍니다.

---

## 🌊 서비스 플로우

```mermaid
flowchart LR
    A[이력서 올리기<br>PDF, GitHub, 노션] --> B[역량 추출<br>이름, 숙련도, 근거]
    B --> C[공고 선택<br>매일 수집한 공고]
    C --> D[진단 리포트<br>적합도, 갭, 보완 방법]
    D --> E[서류 검증]
    D --> F[예상 질문과<br>연습 답변 채점]
    D --> G[보완 계획과<br>면접 노트]
```

이력서 한 장으로 공고 진단부터 서류 검증, 면접 연습까지 이어서 준비할 수 있습니다.

---

## ✨ 서비스 핵심 기능

### 1. 이력서 읽기와 GitHub로 이력서 만들기

PDF, GitHub, 노션 링크를 올리면 AI가 역량과 숙련도, 근거 문장을 뽑습니다. GitHub 계정을 연결하면 비공개 레포까지 골라 프로젝트 경험과 포트폴리오를 함께 작성합니다.

### 2. 진단 리포트

공고와 이력서를 비교해 적합도, 점수 구성, 레이더, 갭과 보완 방법, 추천 강의를 담은 리포트를 만듭니다. 숫자는 규칙으로 계산하고 글은 AI가 작성하므로, 같은 입력이면 항상 같은 점수가 나옵니다.

### 3. 서류 검증과 면접 연습

자기소개서, 이력서, 포트폴리오 관점으로 문단마다 피드백을 제공합니다. 고른 면접관(실무 팀장, 다정한 선배, 깐깐한 기술 리드)의 성격에 맞춘 예상 질문, 연습 답변 채점, 모범 답변까지 제공합니다.

### 4. 공고, 기술 블로그, 공모전 수집

회사 채용 페이지 9곳과 고용24, 공공기관 채용 API의 공고, 기술 블로그 10곳의 글, 공모전 사이트 네 곳의 공모전을 매일 새벽 수집하고 정리, 요약합니다.

---

## 🛠 Tech Stack

![Java](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk&logoColor=white)
![Gradle](https://img.shields.io/badge/Gradle-Multi%20Module-02303A?logo=gradle&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-6DB33F?logo=springboot&logoColor=white)
<br>
![Spring Security](https://img.shields.io/badge/Spring%20Security-7-6DB33F?logo=springsecurity&logoColor=white)
![JPA](https://img.shields.io/badge/Spring%20Data%20JPA-Hibernate-59666C?logo=hibernate&logoColor=white)
![JWT](https://img.shields.io/badge/JWT-jjwt%200.12-000000?logo=jsonwebtokens&logoColor=white)
<br>
![MariaDB](https://img.shields.io/badge/MariaDB-003545?logo=mariadb&logoColor=white)
![Redis](https://img.shields.io/badge/Redis-DC382D?logo=redis&logoColor=white)
<br>
![OpenAI](https://img.shields.io/badge/OpenAI-Responses%20API-412991?logo=openai&logoColor=white)
![Claude](https://img.shields.io/badge/Claude-Messages%20API-D97757?logo=anthropic&logoColor=white)
<br>
![PDFBox](https://img.shields.io/badge/Apache%20PDFBox-3.0-D22128?logo=apache&logoColor=white)
![Swagger](https://img.shields.io/badge/Swagger-springdoc%203.0-85EA2D?logo=swagger&logoColor=black)
<br>
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)
![GitHub Actions](https://img.shields.io/badge/GitHub%20Actions-2088FF?logo=githubactions&logoColor=white)
![Oracle Cloud](https://img.shields.io/badge/Oracle%20Cloud-F80000?logo=oracle&logoColor=white)

---

## 🧱 Module Structure

### Multi Module

계층 기준으로 모듈을 나누고, 실행 앱을 API와 배치 두 개로 분리했습니다.

```
// 프로젝트 전체 구조
├── javadda-common   어디서나 쓰는 순수 공통 코드(GlobalResponse, ErrorCode, Josa, PiiMasker)
├── javadda-domain   엔티티, 리포지토리, 도메인 예외, JSON 컬럼 값
├── javadda-infra    외부 연동(Redis, OpenAI와 Claude 호출, 수집용 HTTP)
├── javadda-core     API와 배치가 함께 쓰는 서비스(AI 호출과 기록, 진행률, 스킬 사전), AI 프롬프트와 스키마
├── javadda-api      실행되는 웹 앱(컨트롤러, 서비스, DTO, 보안, 시드)
├── javadda-batch    실행되는 배치 앱(공고, 기술 블로그, 공모전 수집과 새벽 정리)
```

### Layered Architecture

```
// 웹 앱(javadda-api)의 도메인 패키지
├── src.main.java.dev.hidly.javadda
│   ├── admin
│   ├── apikey
│   ├── blog
│   ├── common
│   ├── company
│   ├── config
│   ├── contest
│   ├── crawl
│   ├── github
│   ├── interview
│   ├── note
│   ├── openapi
│   ├── plan
│   ├── posting
│   ├── progress
│   ├── report
│   ├── resume
│   ├── review
│   ├── skill
│   ├── user

// 도메인 패키지는 비즈니스 로직 담당
│   ├── report
│   │   └── controller      /api/v1/복수형
│   │   └── service         API용 메서드와 다른 도메인이 쓰는 조회를 분리
│   │   └── data            dto (엔티티, 리포지토리, 예외는 javadda-domain)

// 인프라 관련 공통 기능 담당
│   ├── common
│   │   └── async
│   │   └── security
│   │   └── seed
│   │   └── swagger
│   │   └── web

// 배치 앱(javadda-batch)은 출처마다 Source 하나
│   ├── crawl
│   │   └── service.source  TossSource, KakaoSource, GreenhouseSource, Work24Source ...
│   ├── contest
│   │   └── crawl.source    LinkareerSource, CampuspickSource, WevitySource, ThinkgoodSource
```

- domain과 infra는 서로 의존하지 않습니다. infra는 엔티티를 받지 않고 자기 값으로만 주고받습니다.
- api와 batch도 서로 의존하지 않습니다. 둘이 함께 쓰는 서비스는 core에 둡니다.
- 채용 페이지나 공모전 사이트의 구조가 바뀌면 해당 `*Source` 하나만 수정하면 됩니다.

### AI Prompt / Schema

프롬프트와 응답 JSON 스키마는 코드에서 분리해 같은 이름의 리소스로 관리합니다.

```
javadda-core/src/main/resources/ai
├── prompts
│   └── answer.md
│   └── blog-digest.md
│   └── blog-outlook.md
│   └── blog-post.md
│   └── company.md
│   └── github-problem.md
│   └── github-project.md
│   └── portfolio.md
│   └── portfolio-revise.md
│   └── posting.md
│   └── questions.md
│   └── report.md
│   └── resume.md
│   └── review.md
├── schemas
│   └── (prompts와 같은 이름의 .json)
```

---

## ERD

엔티티 기준으로 그렸습니다. 실선은 외래 키, 점선은 외래 키 없이 아이디만 들고 있는 관계입니다. 리포트의 갭, 이력서의 역량과 프로젝트처럼 통째로 읽고 쓰는 목록은 JSON 컬럼(`LONGTEXT`)에 둡니다.

```mermaid
erDiagram
    user ||--o{ resume : "올린 서류"
    user ||--o{ analysis_report : "진단"
    user ||--o| github_connection : "레포 연결"
    user ||--o{ login_history : "로그인 기록"
    user ||--o{ skill_plan : "보완 계획"
    user ||--o{ interview_note : "면접 노트"
    user ||--o{ lab_practice_answer : "Labs 면접 답변"
    user ||--o{ api_key : "API 키"
    company ||--o{ job_posting : "공고"
    job_posting ||--o{ analysis_report : "진단 대상"
    resume ||..o{ analysis_report : "resume_id"
    analysis_report ||--o{ document_review : "서류 검증"
    analysis_report ||--o| interview_question_set : "예상 질문"
    analysis_report ||--o{ practice_answer : "연습 답변"
    company ||..o{ crawl_source : "company_id"
    crawl_source ||..o{ crawled_item : "source_id"
    company ||..o| blog_digest : "company_id"
    blog_digest ||--o{ blog_post : "글"
    skill ||..o{ course : "skill"
    api_key ||..o{ api_request_log : "api_key_id"
    ai_call ||..o| ai_call_content : "call_id"

    user {
        bigint id PK
        varchar email UK
        varchar name
        varchar password
        enum role "USER, ADMIN"
        bigint github_id UK
        varchar github_login
        bit social_only
        bit password_change_required
        datetime suspended_at
        datetime registered_at
    }
    login_history {
        bigint id PK
        bigint user_id FK
        varchar session_id
        varchar device_name
        varchar ip_address
        datetime logged_in_at
    }
    github_connection {
        bigint id PK
        bigint user_id FK "UK"
        bigint github_id
        varchar login
        varchar access_token "AES-GCM 암호화"
        datetime connected_at
    }
    resume {
        bigint id PK
        bigint user_id FK
        varchar name
        enum source "PDF, GITHUB, NOTION"
        varchar link
        longtext skills "JSON"
        longtext paragraphs "JSON"
        longtext projects "JSON"
        varchar analyzed_by
        bit is_primary
        datetime uploaded_at
    }
    company {
        varchar id PK "toss"
        varchar name
        varchar industry
        varchar site
        varchar tech_blog
        enum category
        int display_order
    }
    job_posting {
        varchar id PK "toss-6576715003"
        varchar company_id FK
        varchar title
        enum family
        enum career
        varchar location
        text required_skills "JSON"
        text preferred_skills "JSON"
        enum source "COMPANY, WORKNET, PUBLIC"
        enum origin "SEED, CRAWL"
        varchar url
        datetime posted_at
        datetime deadline
        datetime closed_at
    }
    analysis_report {
        bigint id PK
        bigint user_id FK
        varchar posting_id FK
        bigint resume_id
        enum status "PENDING, DONE, FAILED"
        varchar ai_model
        int fit_score
        text summary
        longtext breakdown "JSON"
        longtext radar "JSON"
        longtext gaps "JSON"
        longtext trends "JSON"
        longtext courses "JSON"
        datetime created_at
    }
    document_review {
        bigint id PK
        bigint report_id FK
        enum doc_type "COVER_LETTER, RESUME, PORTFOLIO"
        longtext content "JSON"
        varchar ai_model
        datetime created_at
    }
    interview_question_set {
        bigint id PK
        bigint report_id FK "UK"
        longtext questions "JSON"
        varchar ai_model
        datetime created_at
    }
    practice_answer {
        bigint id PK
        bigint report_id FK
        varchar question_id
        text answer
        longtext feedback "JSON"
        varchar ai_model
        datetime created_at
    }
    lab_practice_answer {
        bigint id PK
        bigint user_id FK
        varchar question_id
        varchar question
        varchar topic
        varchar interviewer
        text answer
        longtext feedback "JSON"
        datetime created_at
    }
    skill_plan {
        bigint id PK
        bigint user_id FK
        varchar skill
        datetime created_at
    }
    interview_note {
        bigint id PK
        bigint user_id FK
        varchar skill
        text content
        datetime saved_at
    }
    skill {
        varchar name PK
        varchar axis
        double market_share
        int market_change
    }
    course {
        varchar id PK
        varchar skill
        varchar title
        varchar provider
        int hours
        varchar url
    }
    blog_digest {
        varchar company_id PK
        varchar blog
        varchar headline
        text analysis
        longtext concerns "JSON"
        int display_order
    }
    blog_post {
        varchar id PK "post-해시"
        varchar company_id FK
        varchar title
        varchar url
        date published_on
        varchar summary
        text themes "JSON"
        text skills "JSON"
    }
    blog_outlook {
        bigint id PK "항상 1"
        varchar headline
        text summary
        longtext themes "JSON"
        longtext skills "JSON"
        datetime generated_at
    }
    contest {
        varchar id PK "c-해시"
        varchar title
        varchar organizer
        text categories "JSON"
        date start_date
        date deadline
        varchar prize
        text links "JSON"
        datetime first_seen_at
        datetime last_seen_at
    }
    crawl_source {
        bigint id PK
        varchar company_id
        enum kind
        varchar target
        bit enabled
        datetime last_run_at
        int last_added
        varchar last_error
    }
    crawled_item {
        bigint id PK
        bigint source_id
        varchar external_id
        varchar posting_id
        datetime seen_at
    }
    api_key {
        bigint id PK
        bigint user_id FK
        varchar name
        varchar key_hash UK "SHA-256"
        varchar key_prefix
        varchar scopes "JSON"
        enum status "PENDING, APPROVED, REJECTED, REVOKED"
        int per_minute
        int per_day
        datetime expires_at
        datetime issued_at
    }
    api_request_log {
        bigint id PK
        bigint api_key_id
        varchar scope
        varchar method
        varchar path
        int status
        bigint latency_ms
        datetime created_at
    }
    ai_call {
        bigint id PK
        enum provider "OPENAI, CLAUDE"
        varchar model
        varchar purpose
        int input_tokens
        int output_tokens
        bigint latency_ms
        bit success
        datetime created_at
    }
    ai_call_content {
        bigint call_id PK
        longtext input
        longtext output
        datetime created_at
    }
```

- 리포트를 지우면 서류 검증, 예상 질문, 연습 답변이 함께 지워집니다(`ON DELETE CASCADE`).
- 로그인 세션, Refresh Token, 진행률, 수집 요청 신호는 DB가 아닌 Redis에 둡니다.

---

## ✍️ [잡아따] 백엔드 팀의 이야기

### 1. LLM이 읽는 명세

[CLAUDE.md](CLAUDE.md)는 이 서버의 단일 명세입니다. 서비스 개요, 모듈 구조, 코드 규칙, 모든 API, 계산 규칙, 운영 DB에 먼저 실행할 SQL, 환경 변수까지 한 파일에 담았습니다. 규칙은 이유와 함께 적어 사람이 읽어도 LLM이 읽어도 같은 뜻이 되도록 했고, API를 추가하거나 구조가 바뀌면 같은 커밋에서 이 문서를 수정합니다.

### 2. 실패할 수 있는 값으로 다루는 AI 결과

AI 기능 14개는 모두 `AiService.generate` 한 줄로 호출하고, 프롬프트와 JSON 스키마는 같은 이름의 리소스 파일로 관리합니다. `generate`는 `Optional`을 반환하고 비어 있으면 규칙 계산으로 돌아가므로, API 키가 하나도 없어도 서버의 모든 기능이 동작합니다. 점수는 규칙으로 계산하고 AI는 글만 작성하며, 이력서의 근거 문장이 원문에 없으면 숙련도를 낮춰 모델이 지어낸 값을 서버가 한 번 더 거릅니다.

### 3. 기록으로 찾은 느린 이유

호출마다 `ai_call`에 모델, 용도, 토큰 수, 걸린 시간을 남깁니다. 기록을 분석해 보니 리포트 60초, 예상 질문 54초처럼 대부분이 모델의 추론 시간이었습니다. 그래서 추론량을 낮추고, 답 길이를 줄이고, 리포트 글은 갭을 셋씩 나눠 병렬로 호출하고, 서류 검증과 질문은 미리 생성해 두도록 바꿨습니다. 같은 리포트를 claude-haiku-5-5는 23초에 작성했습니다.

---

## 🚀 Getting Started

MariaDB(localhost:3306/JAVADDA)와 Redis(localhost:6379)가 실행 중이어야 합니다.

```bash
./gradlew :javadda-api:bootRun     # API, 로컬 프로필
./gradlew :javadda-batch:bootRun   # 배치, 시작하자마자 수집하지 않으려면 CRAWL_ON_STARTUP=false
./gradlew build                    # 모든 모듈 테스트까지
./gradlew bootJar                  # javadda-server.jar, javadda-batch.jar
```

- 비밀 값은 레포 루트의 `.env`에 `KEY=값`으로 적습니다(커밋하지 않습니다).
- AI 키(`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`)가 없으면 모두 규칙 계산으로 동작합니다.
- Swagger UI는 http://localhost:8080/swagger-ui.html 입니다.
- 환경 변수 전체는 [CLAUDE.md의 환경 변수](CLAUDE.md#환경-변수)를 참고합니다.

---

## 🤝 협업

### Git Flow

> `feat` → `main`

| Branch | Description |
| --- | --- |
| **main** | 테스트를 통과해 배포 가능한 branch. 푸시하면 CI/CD가 바로 배포합니다 |
| **feat** | 기능을 개발하는 branch |
| **fix** | 버그를 수정하는 branch |

- 작업 branch는 PR로 main에 합치고, PR마다 CI가 모든 모듈의 테스트와 빌드를 확인합니다.

<br>

### Branch Naming

> `feat/{작업 이름}`, `fix/{작업 이름}`

- 예시: `feat/question-regenerate`, `fix/keep-reports-per-resume`

<br>

## 🙏 Commit Convention
기능을 구현하고 Git에 커밋 시 아래의 태그를 반드시 사용해 주세요.

커밋 메시지는 `Tag: 설명` 한 줄로, 40자 안팎의 명사형으로 끝냅니다. 파일명, 폴더명, 패키지명은 드러내지 않고, 이슈 번호를 알 때만 끝에 `(#이슈번호)`를 붙입니다.

> `feat: 회원가입 기능 구현`, `fix: 공고 원문 주소 오류 수정`

| Tag | Description |
| --- | --- |
| **feat:** | 새 기능 추가 구현했을 때 |
| **fix:** | 버그 수정했을 때 |
| **hotfix:** | 운영 중인 서버의 급한 버그를 수정했을 때 |
| **refactor:** | 코드 리팩토링했을 때 |
| **chore:** | 그 외 자잘한 수정을 했을 때 |
| **docs:** | 문서 관련 수정했을 때 |
| **settings:** | 설정 파일을 수정했을 때 |
| **build:** | 빌드 관련 파일 수정했을 때 |
| **deploy:** | 배포 관련 파일 수정했을 때 |

- 한 커밋에는 하나의 목적만 담고, 성격이 다른 작업은 커밋을 나눕니다.
- API를 추가하거나 구조가 바뀌면 [CLAUDE.md](CLAUDE.md)를 같은 커밋에서 함께 수정합니다.

<br>

## 📝 Pull Request & Issue Templates

PR 작성 및 Issue 생성 시 아래 양식을 활용해 주세요.

### Pull Request (PR)

#### 제목 양식
> `[Tag] 작업 내용`

| Tag | Description |
| --- | --- |
| **Feature** | 새 기능을 추가했을 때 |
| **Bug** | 버그를 수정했을 때 |
| **Refactor** | 리팩토링 했을 때 |

#### 본문 템플릿
```markdown
## 개요
- close #작업한_이슈_번호

## 작업사항
- 내용을 적어주세요.
```

<br>

### Issue Templates

#### 1. Feature
```markdown
## 💡 이슈 내용
- 기능 설명

## ✅ 상세 작업 내용
- [ ] 기능 1
- [ ] 기능 2
```

#### 2. Bug
```markdown
## 🐛 버그 내용
- [ ] 문제 상황

## 서버 로그 or 스크린샷
- 서버 로그 또는 사진 첨부
```

#### 3. Refactor
```markdown
## ⚙️ 리팩토링 내용
- [ ] 내용 1
- [ ] 내용 2
```
