# [Javadda] 내 역량의 갭을 보는 취업 진단 서비스

<div align="center">

<!-- 대표 이미지: GitHub 이슈나 PR에 이미지를 올린 뒤 아래 주소를 바꿔 주세요 -->
<!-- <img width="100%" alt="Javadda" src="https://github.com/user-attachments/assets/..."> -->

[![Hits](https://hits.seeyoufarm.com/api/count/incr/badge.svg?url=https%3A%2F%2Fgithub.com%2Fhiddenlightyouth%2FJAVADDA-server&count_bg=%23000000&title_bg=%230F0F0F&icon=spring.svg&icon_color=%236DB33F&title=hits&edge_flat=false)](https://hits.seeyoufarm.com)

</div>

# [Javadda] : SERVER

> **우리는 항상 생각하죠, "이 공고에 나는 얼마나 맞을까?"** <br/> **개발기간: 2026.10 ~ ing**

## 👋 배포 주소

> **Javadda Service URL** : [Javadda 경험하기](https://javadda.hidly.dev) <br>
> **프론트 Github** : [프론트 Github](https://github.com/hiddenlightyouth/JAVADDA-frontend) <br>
> **백엔드 Github** : [백엔드 Github](https://github.com/hiddenlightyouth/JAVADDA-server) <br>

## 🎉 BACKEND 팀 소개

|                                       전윤환                                       |                                       Garden                                        |                                       백민수                                        |
| :--------------------------------------------------------------------------------: | :---------------------------------------------------------------------------------: | :---------------------------------------------------------------------------------: |
| <img width="160px" src="https://avatars.githubusercontent.com/u/57185499?v=4" /> | <img width="160px" src="https://avatars.githubusercontent.com/u/113418319?v=4" /> | <img width="160px" src="https://avatars.githubusercontent.com/u/257681691?v=4" /> |
|                     [@yunh03](https://github.com/yunh03)                     |                     [@Garden0728](https://github.com/Garden0728)                      |                       [@minsu33](https://github.com/minsu33)                        |
|                                         BE                                         |                                         BE                                          |                                         BE                                          |

<details>
<summary>맡은 일</summary>

**전윤환**

- 프로젝트 초기 세팅과 공통 응답, 예외 구조 설계
- 공고, 이력서, 리포트, 서류 검증, 면접 연습 API 구현
- OpenAI, Claude 공급자 연동과 요청마다 모델 고르기, AI를 못 쓸 때 규칙 계산
- AI 스트림 글자 수 기반 진행률, 응답 시간 줄이기(추론량, 답 길이, 병렬 호출, 미리 만들기)
- 회사 채용 페이지와 기술 블로그, 공모전 사이트 모으기
- GitHub 계정 연결로 비공개 레포까지 이력서와 포트폴리오 만들기
- 기기별 로그인 세션, 다른 기기 로그아웃, macOS 앱 로그인
- 멀티 모듈 구조와 API, 배치 앱 나누기, CI/CD 파이프라인 구성

**Garden**

- 고용24 채용공고와 공채속보 모으기
- 공공기관 채용공고 모으기(올인원, 공공데이터포털)
- 기업 추가와 사업 분류로 나누기
- 고른 면접관의 성격에 맞춘 연습 답변 채점과 면접관마다 예상 질문 만들기
- 서버 배포

**백민수**

- 같은 공고를 다른 이력서로 진단할 때 예전 리포트를 지키도록 진단 흐름 수정

</details>

## 🔥 프로젝트 소개

<mark>공고를 하나씩 읽으며 혼자 판단하는 대신, 내 역량의 갭과 채울 방법을 먼저 받아 보면 어떨까요? Javadda는 신입과 주니어 개발자가 가고 싶은 기업이나 공고를 기준으로 자기 역량의 갭을 보고, 채울 방법과 맞는 공고까지 받는 취업 갭 진단 서비스예요.</mark>

<br>

## 🌊 서비스 플로우

```mermaid
flowchart LR
    A[이력서 올리기<br>PDF, GitHub, 노션] --> B[역량 뽑기<br>이름, 숙련도, 근거]
    B --> C[공고 고르기<br>매일 모은 공고]
    C --> D[진단 리포트<br>적합도, 갭, 보완 방법]
    D --> E[서류 검증]
    D --> F[예상 질문과<br>연습 답변 채점]
    D --> G[보완 계획과<br>면접 노트]
```

<mark>이력서 한 장으로 공고 진단부터 서류 검증, 면접 연습까지 이어서 준비할 수 있어요!</mark>

<br>

## ✨ 서비스 핵심 기능

### 1. 이력서 읽기와 GitHub로 이력서 만들기

<mark>PDF, GitHub, 노션 링크를 올리면 AI가 역량과 숙련도, 근거 문장을 뽑아요. GitHub 계정을 연결하면 비공개 레포까지 골라 프로젝트 경험과 포트폴리오를 함께 써 줘요.</mark>

### 2. 진단 리포트

<mark>공고와 이력서를 맞대어 적합도, 점수 구성, 레이더, 갭과 보완 방법, 추천 강의를 담은 리포트를 만들어요. 숫자는 규칙으로 계산하고 글은 AI가 써서, 같은 입력이면 늘 같은 점수가 나와요.</mark>

### 3. 서류 검증과 면접 연습

<mark>자기소개서, 이력서, 포트폴리오 관점으로 문단마다 피드백을 받고, 고른 면접관(실무 팀장, 다정한 선배, 깐깐한 기술 리드)의 성격에 맞춘 예상 질문과 연습 답변 채점, 모범 답변까지 받아요.</mark>

### 4. 공고, 기술 블로그, 공모전 모으기

<mark>회사 채용 페이지 9곳과 고용24, 공공기관 채용 API에서 공고를, 기술 블로그 10곳의 글을, 공모전 사이트 네 곳의 공모전을 매일 새벽 모아 정리하고 요약해요.</mark>

---

## 💻 Stacks

| 구분               | 기술                                                                                                                                                                                                                                                                                                                       |
| ------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Core**           | ![Java](https://img.shields.io/badge/Java_21-ED8B00?style=flat-square&logo=openjdk&logoColor=white) ![Spring Boot](https://img.shields.io/badge/Spring_Boot_4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white)                                                                                                  |
| **Build Tool**     | ![Gradle](https://img.shields.io/badge/Gradle_Multi_Module-02303A?style=flat-square&logo=gradle&logoColor=white)                                                                                                                                                                                                           |
| **Security**       | ![Spring Security](https://img.shields.io/badge/Spring_Security-6DB33F?style=flat-square&logo=springsecurity&logoColor=white) ![JWT](https://img.shields.io/badge/JWT_jjwt_0.12-000000?style=flat-square&logo=jsonwebtokens&logoColor=white)                                                                               |
| **Database**       | ![MariaDB](https://img.shields.io/badge/MariaDB-003545?style=flat-square&logo=mariadb&logoColor=white) ![Spring Data JPA](https://img.shields.io/badge/Spring_Data_JPA-59666C?style=flat-square&logo=hibernate&logoColor=white) ![Redis](https://img.shields.io/badge/Redis-DC382D?style=flat-square&logo=redis&logoColor=white) |
| **AI**             | ![OpenAI](https://img.shields.io/badge/OpenAI_Responses_API-412991?style=flat-square&logo=openai&logoColor=white) ![Claude](https://img.shields.io/badge/Claude_Messages_API-D97757?style=flat-square&logo=anthropic&logoColor=white)                                                                                      |
| **Infra / CI·CD**  | ![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white) ![GitHub Actions](https://img.shields.io/badge/GitHub_Actions-2088FF?style=flat-square&logo=githubactions&logoColor=white) ![Oracle Cloud](https://img.shields.io/badge/Oracle_Cloud-F80000?style=flat-square&logo=oracle&logoColor=white) |
| **Etc**            | ![PDFBox](https://img.shields.io/badge/Apache_PDFBox_3-D22128?style=flat-square&logo=apache&logoColor=white) ![Swagger](https://img.shields.io/badge/springdoc_Swagger-85EA2D?style=flat-square&logo=swagger&logoColor=black)                                                                                              |

---

## 🧱 모듈 구조

계층 기준으로 모듈을 나누고, 실행 앱을 API와 배치 둘로 나눴어요.

```
JAVADDA-server
├── javadda-common   어디서나 쓰는 순수 공통 코드(GlobalResponse, ErrorCode, Josa, PiiMasker)
├── javadda-domain   엔티티, 리포지토리, 도메인 예외, JSON 컬럼 값
├── javadda-infra    외부 연동(Redis, OpenAI와 Claude 호출, 모으기용 HTTP)
├── javadda-core     API와 배치가 함께 쓰는 서비스(AI 호출과 기록, 진행률, 스킬 사전), AI 프롬프트와 스키마
├── javadda-api      실행되는 웹 앱(컨트롤러, 서비스, DTO, 보안, 시드)
└── javadda-batch    실행되는 배치 앱(공고, 기술 블로그, 공모전 모으기와 새벽 정리)
```

- domain과 infra는 서로 몰라요. infra는 엔티티를 받지 않고 자기 값으로만 주고받아요.
- api와 batch도 서로 몰라요. 둘이 함께 쓰는 서비스는 core에 둬요.
- 채용 페이지나 공모전 사이트의 모양이 바뀌면 그 곳의 `*Source` 하나만 고치면 돼요.

---

## ✍️ [Javadda] 백엔드 팀의 이야기

### 1. LLM이 읽는 명세

[CLAUDE.md](CLAUDE.md)는 이 서버의 단일 명세예요. 서비스 개요, 모듈 구조, 코드 규칙, 모든 API, 계산 규칙, 운영 DB에 먼저 실행할 SQL, 환경 변수까지 한 파일에 있어요. 규칙은 "이렇게 해요" 모양으로 이유와 함께 적어서 사람이 읽어도 LLM이 읽어도 같은 뜻이 되게 했고, API를 더하거나 구조가 바뀌면 같은 커밋에서 이 문서를 고쳐요.

### 2. 실패할 수 있는 값으로 다루는 AI 결과

AI 기능 14개는 모두 `AiService.generate` 한 줄로 부르고, 프롬프트와 JSON 스키마는 같은 이름의 리소스 파일로 둬요. `generate`는 `Optional`을 돌려주고 비면 규칙 계산으로 돌아가서, API 키가 하나도 없어도 서버의 모든 기능이 돌아가요. 점수는 규칙으로 계산하고 AI는 글만 쓰며, 이력서의 근거 문장이 원문에 없으면 숙련도를 낮춰 모델이 지어낸 값을 서버가 한 번 더 걸러요.

### 3. 기록으로 찾은 느린 이유

호출마다 `ai_call`에 모델, 용도, 토큰 수, 걸린 시간을 남겨요. 기록을 보니 리포트 60초, 예상 질문 54초처럼 대부분이 모델이 생각하는 시간이었어요. 그래서 생각하는 양을 낮추고, 답을 줄이고, 리포트 글은 갭을 셋씩 나눠 나란히 부르고, 서류 검증과 질문은 미리 만들어 두게 바꿨어요. 같은 리포트를 claude-haiku-5-5는 23초에 썼어요.

---

## 🚀 Getting Started

MariaDB(localhost:3306/JAVADDA)와 Redis(localhost:6379)가 떠 있어야 해요.

```bash
./gradlew :javadda-api:bootRun     # API, 로컬 프로필
./gradlew :javadda-batch:bootRun   # 배치, 띄우자마자 모으지 않으려면 CRAWL_ON_STARTUP=false
./gradlew build                    # 모든 모듈 시험까지
./gradlew bootJar                  # javadda-server.jar, javadda-batch.jar
```

- 비밀 값은 레포 루트의 `.env`에 `KEY=값`으로 적어요(커밋하지 않아요).
- AI 키(`OPENAI_API_KEY`, `ANTHROPIC_API_KEY`)가 없으면 모두 규칙 계산으로 돌아요.
- Swagger UI는 http://localhost:8080/swagger-ui.html 이에요.
- 환경 변수 전체는 [CLAUDE.md의 환경 변수](CLAUDE.md#환경-변수)를 봐요.

---

## 🤝 협업

### Commit Convention

커밋 메시지는 `태그: 설명` 한 줄로, 40자 안팎의 명사형으로 끝내요. 파일명, 폴더명, 패키지명은 드러내지 않아요.

> `feat: 회원가입 기능 구현`, `fix: 공고 원문 주소 오류 수정`

| Tag             | Description                       |
| --------------- | --------------------------------- |
| **feat:**       | 새 기능을 구현했을 때             |
| **fix:**        | 버그를 고쳤을 때                  |
| **hotfix:**     | 운영 중인 서버의 급한 버그를 고쳤을 때 |
| **refactor:**   | 동작은 그대로 두고 코드를 고쳤을 때 |
| **chore:**      | 그 밖의 자잘한 수정을 했을 때     |
| **docs:**       | 문서를 고쳤을 때                  |
| **settings:**   | 설정 파일을 고쳤을 때             |
| **build:**      | 빌드 관련 파일을 고쳤을 때        |
| **deploy:**     | 배포 관련 파일을 고쳤을 때        |

- 한 커밋에는 하나의 목적만 담고, 성격이 다른 작업은 커밋을 나눠요.
- main에 푸시하면 CI/CD가 시험부터 배포까지 바로 해요.
