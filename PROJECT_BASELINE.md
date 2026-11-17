# 프로젝트 기준 문서 — Local-First Hybrid AI Coding Agent

> 문서 버전: 2026-11-17 / 상태: 제품 목표·상위 구조의 기준(Source of Truth)
> 대상: 새로 개발하는 **범용 로컬 우선 AI 코딩 에이전트**. 기존 여행 서비스에 기능을 추가하는 프로젝트가 아니다.
> 원문: `sources/USER_ORIGINAL_PROJECT_BRIEF.md` (사용자가 제공한 원본 기획안; 보존본). 후속 명시 결정은 이 문서의 [결정 현황]에서 확인한다.

## 1. 목적과 성공의 정의

Ollama의 로컬 LLM과 OpenAI Codex가 협업하도록 하되, Java 실행 제어 계층을 통해 **품질·작업 성공률을 유지하고 허용 가능한 작업 시간 안에서 Codex 사용량과 불필요한 호출을 줄이는 범용 코딩 도구**를 만든다.

- LOCAL에서 해결 가능한 저위험 작업은 Qwen 기반 로컬 코딩 에이전트가 직접 수행한다.
- 복잡하거나 위험한 작업은 처음부터 CODEX로 보낼 수 있다. `Local-First`는 모든 작업에 LOCAL을 먼저 시도한다는 의미가 **아니다**.
- **모든 대상 프로젝트에서 CODEX 사용을 허용**한다(2026-11-17 사용자 결정). Qwen Planner가 작업을 분석·추천하고 Java Controller가 LOCAL/CODEX 선택과 승격을 최종 결정한다. 프로젝트별 클라우드 사용 승인이나 호출마다의 재확인은 요구하지 않는다. 기존 허용 범위 밖 파일의 읽기·수정은 추가 확인하며, 비밀정보 보호·명령·네트워크 등 다른 권한 제한은 유지한다.
- 분류·실행·수정·검증·승격은 관측 가능한 로그와 테스트 증거로 통제한다.
- 평가 기준: **기능 정확성/회귀 안정성, Codex 실제 사용량, 작업 완료 시간, 성공률**. Ollama의 로컬 토큰 수와 Codex 구독 한도를 동일한 토큰 단위로 환산하지 않는다.
- 초기 MVP는 **Windows에서 Java와 다른 언어의 Git 프로젝트까지 지원**한다. 사용자 작업 PC는 두 대이며, 제품 자체의 초기 개발 언어는 Java 21이다. 추가 언어·빌드 도구의 구체 검증 조합은 별도 결정한다. 여러 OS 지원은 초기 확정 범위에 포함하지 않는다.
- 품질·성공률을 유지하고 Codex 사용량을 줄인다는 조건에서 **Codex 단독 대비 전체 작업 시간이 약 2배까지 늘어나는 것을 초기에는 허용**한다(2026-11-17 사용자 결정). 이는 평가 허용 기준이며 예상 시간의 보증이나 실행 중 자동 종료 임계값이 아니다.

### 비목표

- Codex CLI 및 기존 MCP/인증/전역 설정의 대체·임의 변경
- 자체 코딩 에이전트 Harness 전체의 재구현
- 처음부터 마이크로서비스, Vector DB, 복잡한 멀티 에이전트 플랫폼, IDE 전용 플러그인, 웹 UI를 구축하는 것
- 34/34 단위 Java 시험 결과를 실환경 성능 보증으로 해석하는 것
- 프로젝트 파일·명령 출력의 내용을 무조건 신뢰하는 것

## 2. 확정된 구조와 역할

```text
사용자 CLI (초기에는 요청마다 실행)
        │ 개발 요청 + 대상 Git 저장소 경로
        ▼
Project Discovery (정적 검색, Git, 적용 지침의 위치, 빌드 도구 확인)
        │ 작업 분류에 필요한 정보만 제공
        ▼
Ollama HTTP API → Qwen Planner / Router
        │ 짧고 스키마 검증 가능한 LOCAL / CODEX / INSPECT 추천
        ▼
Java Execution Controller (최종 결정·권한·상태·작업 예산·타임아웃)
      ┌─┴───────────────────────────────┐
      ▼                                 ▼
LOCAL Coding Worker                CODEX Coding Worker
Codex CLI Harness                  Codex CLI Harness
Ollama + Qwen                      OpenAI 클라우드 모델
      └──────────────────┬──────────────┘
                         ▼
검증 엔진 (diff / 허용 경로 / 빌드 / 기존 테스트 / 회귀 테스트)
                         ▼
완료 / 제한된 재시도 / Codex 승격 / 사용자 승인 대기
                         ▼
Task Memory & Metrics (프로세스와 무관하게 지속 저장)
```

**권한 분리:** Qwen은 추천·분석 역할, Java는 결정적 실행 정책과 작업 생명주기 관리, Codex CLI는 실제 코드 탐색·수정·테스트의 Inner Loop를 맡는다. LOCAL과 CODEX가 같은 종류의 Codex CLI Harness를 사용해도 모델·공급자·세션이 자동 공유되지는 않는다.

**Outer / Inner Loop:** 상위 Orchestrator가 파일 수정 한 번마다 재결정하지 않는다. Worker가 자신의 코딩 루프를 수행하고 정규화한 종료 결과를 Java에 반환한다.

**Git 권한:** 읽기 전용 조회(status·diff·log 등)는 자동 실행할 수 있다. 파일・인덱스・브랜치・이력・원격 상태 등을 변경하는 Git 명령은 사람이 직접 실행한다. commit·checkout/switch·worktree 생성/삭제·fetch/pull/push 등은 Java나 Worker가 실행하지 않으며, 스크립트나 다른 도구로 우회하지 않는다. 사용자 원본과 격리 작업 공간의 보호 원칙은 유지한다.

### 컴포넌트 책임

| 컴포넌트 | 책임 | 구현 원칙 |
|---|---|---|
| Project Discovery | 지침 위치, 저장소 경로, Git 상태, 프로젝트 유형 및 검사 수단 발견 | 전체 소스 선독·LLM 대량 요약 금지 |
| Ollama Planner | 위험·복잡도·검증 가능성·LOCAL/CODEX/INSPECT 추천 | 간결한 구조화 출력 + Java 스키마 검증 |
| Java Execution Controller | 상태 머신, 라우팅 정책, 권한, 시간/재시도/예산, 승인, 복구 | LLM의 결정 무조건 수용 금지 |
| Local Coding Worker | 로컬 Qwen 기반 코드 작업 | 첫 후보 **Codex CLI + Ollama**, 실제 27K(`27648`) 호환성 확인 |
| Cloud Coding Worker | 복잡하거나 고위험인 코드 작업/검토 | 기존 Codex CLI + OpenAI 모델; 인증·MCP 보존 |
| Validation Engine | 코드 변경과 독립된 성공 판정 | 실행 완료 ≠ 테스트 통과 ≠ 기능적 정확성 |
| Task Memory/Metrics | 작업 간 세션 참조, 이전 결정·diff·검증·모델 사용량 | 프로세스 종료 이후에도 조회 가능; 전체 대화 무조건 재주입 금지 |
| Context Engine | 필요 시 검색·변경 이력·중복 제거 지원 | 처음부터 거대한 필수 시스템으로 만들지 않음 |
| Hardware Profiler | GPU/VRAM/RAM, offload, 모델 설정 탐색 | 후기 구현, 하드웨어 종속 금지 |

## 3. Harness 용어 구분

- **도구 개발 저장소의 개발 Harness**: 이 저장소의 `AGENTS.md`, `DEVELOPMENT_HARNESS_GUIDE.md`, 테스트·리뷰·실행 절차. *Codex가 이 제품을 만드는 동안 지키는 규칙*.
- **사용자가 나중에 개발시킬 대상 프로젝트의 Harness**: 대상 Git 저장소에 존재하는 `AGENTS.md`, `SKILL.md`, 빌드·테스트 스크립트 및 개발 규칙. *제품이 해당 프로젝트를 수정할 때 존중할 원본 지침*.
- **코딩 에이전트 Harness**: 파일 읽기/수정/명령 실행/도구 호출을 수행하는 **Codex CLI 자체의 실행 환경**. LOCAL과 CODEX가 첫 단계에서 이를 공유하지만 작업 세션은 분리된다.

Project Discovery는 작업 분류를 위한 규칙 위치·메타데이터만 전달할 수 있다. 실제 Worker는 적용 가능한 원본 지침을 자체 확인하고 따라야 한다. Orchestrator 요약이 원본을 대체하지 않는다. 토큰 절감은 **Codex 불필요 호출을 제거**하는 데서 우선 발생하며, Codex가 원본을 다시 확인하는 비용은 사라지지 않는다.

## 4. 개발 기반 기술: 확정 / 권고 / 검증 필요

| 구분 | 기술 또는 선택 | 상태 |
|---|---|---|
| 주 개발 언어 | Java 21 | **확정** |
| 구조 | Modular Monolith + Hexagonal/Port-Adapter 방향 | **설계 기준** |
| 로컬 모델 | Qwen3.8-27B `UD-Q3_K_XL` (설치된 실제 태그 확인) | **초기 채택** |
| 로컬 추론 | Ollama HTTP API + Codex CLI의 Ollama 연동 | **초기 방식 확정; 동작 PoC 필요** |
| 클라우드 코딩 | 기존 Codex CLI + OpenAI 모델 | **확정** |
| 애플리케이션 프레임워크 | Spring Boot **Non-Web** (`WebApplicationType.NONE`) | **권고/최종 승인 대기**. 일반 Java도 가능 |
| 빌드·테스트 | Gradle / JUnit | **원본 기획의 초기 권고**, 버전·도입은 확인 |
| 작업 영속화 | SQLite 등 로컬 지속 저장 | **요구사항은 확정**, 구체 저장 방식은 구현 전 검토 |
| 첫 CLI 실행 수명주기 | 요청 시 Java 애플리케이션 시작 → 처리 → 종료 | **초기 구현 방향** |
| 후속 실행 | 필요 시 상시 프로세스·IPC/로컬 API | **후기 확장, 현재 구현 대상 아님** |
| Pi / Cline | Codex CLI의 로컬 호환성 실패 시 검토 | **예비 대안** |

Spring Boot가 채택된다면 웹 페이지·REST Controller·Tomcat은 MVP에 필요하지 않다. Spring은 DI·설정·실행 구성을 담당하고, 순수 Java 도메인 및 상태 머신을 유지한다. Spring Boot는 Ollama 추론을 자체 JVM에 로드하지 않고 HTTP로 요청한다.

### 서로 다른 두 개의 단계 구분 — 혼동 금지

1. **Codex 통합 C전략:** C1 = `codex exec` 기반 작업 단위 완성형 MVP → C2 = 실제 필요가 확인된 뒤 Codex App Server로 확장. **C전략은 사용자 확정**.
2. **제품 실행 형태:** R1 = CLI 호출 때마다 Spring/Java 프로세스 시작·종료 → R2 = 상시 프로세스를 켜고 CLI가 요청 전송. **초기는 R1**, R2는 필요 시.

**R1에서 종료하는 것은 RAM에 있던 Java 객체만 소멸한다는 의미다. 작업 내역·세션 참조·이전 결정·테스트를 파일/DB에 저장하면 다음 CLI 요청에서도 이어서 개발할 수 있다.** Codex 세션의 자동 공유/재개는 별도 검증 대상이며 영속 Task Memory의 대체 수단이 아니다. 최소 A-MVP에는 요청 간 맥락 복원 기능이 포함되어야 한다.

**이 제품을 개발하는 두 PC 사이의 인계 방식(2026-11-17 확정):** 개발 하네스에 따라 작업 결과를 저장소 문서에 남기고 다음 PC·세션에서 해당 문서를 읽어 개발을 이어간다. 세션 내부 정보·전체 대화·세션 ID·로컬 DB의 PC 간 이전은 요구하지 않는다. 문서의 이동과 Git 반영은 사람이 수행한다. 이는 제품 개발 워크플로이며, 제품 자체의 PC 간 자동 동기화 기능을 요구하는 것이 아니다. 제품의 R1 작업 영속화 요구는 유지한다. 실제 개발 진행 기록 체계는 Spring 시작 후 정리한다.

### 프로젝트 로컬 Ollama/Qwen 설정 (2026-11-17 확정)

- 설정 원본은 이 어시스턴트 저장소 루트의 `.env.local`이다. 최초 구성 시 `Copy-Item .env.local.example .env.local`로 생성한다. 기존 파일이 있으면 필요한 항목을 직접 병합한다.
- `.env.local`은 Git 추적에서 제외하고, 설명과 확정 기본값이 들어 있는 `.env.local.example`을 버전 관리한다.
- 현재 확정값은 Qwen3.8-27B `UD-Q3_K_XL`, context **27K(`27648`)**, KV cache `q8_0`, Thinking `true`, Flash Attention `true`, temperature `1.0`, top_p `0.95`, top_k `20`, min_p `0.0`, presence_penalty `0.0`, repeat_penalty `1.0`, parallel `1`, max loaded models `1`이다. 현재·향후 개발 및 PoC는 이 컨텍스트 기준을 사용하며 앞선 32K 실험 기록은 당시 조건의 증거로 유지한다.
- 실제 설치 태그는 `.env.local.example`의 `OLLAMA_MODEL`에 기록한다. 설정값을 Java 코드에 기본값으로 중복 선언하지 않는다. 누락된 필수 키와 잘못된 타입은 키 이름을 포함한 오류로 보고한다.
- 모든 후속 Java Planner·LOCAL Worker·Ollama 어댑터는 `com.localfirst.assistant.config.OllamaConfigLoader`를 사용한다. 시작 시 한 번 읽은 불변 `OllamaConfig`를 주입해서 공유한다. 대상 개발 프로젝트의 cwd와 어시스턴트의 설정 루트를 구분하고 `load(assistantRoot)`에 어시스턴트 루트를 명시한다.
- 우선순위는 **프로세스 환경변수 → `.env.local`**이다. 이 우선순위는 실행 환경에서 명시한 값을 반영하기 위한 구현 선택이다. 파일 없이 실행할 때는 모든 필수 값을 프로세스 환경변수로 제공한다. 로더는 UTF-8, BOM, 빈 줄, `#` 주석, `KEY=value`, 단일·이중 따옴표를 지원하며 값은 리터럴로 읽는다. 변수 확장, 셸 실행, `export` 문법은 지원 범위에 포함하지 않는다.

| 설정 구분 | 로더의 반환값과 적용 위치 |
|---|---|
| Ollama 서버 | `config.server().environment()`를 `ollama serve`용 `ProcessBuilder.environment()`에 전달. `OLLAMA_HOST`, `OLLAMA_CONTEXT_LENGTH`, `OLLAMA_KV_CACHE_TYPE`, `OLLAMA_FLASH_ATTENTION`, `OLLAMA_NUM_PARALLEL`, `OLLAMA_MAX_LOADED_MODELS` 포함 |
| API 요청 | `config.request().apiParameters()`의 `model`, `think`, `options`를 요청에 사용. `options`에는 `num_ctx`와 샘플링 값 포함. messages/prompt·스키마·stream·작업별 출력 예산은 호출 어댑터에서 추가 |

`OLLAMA_FLASH_ATTENTION=true`는 서버 환경에 `1`로 전달된다. `OLLAMA_CONTEXT_LENGTH` 하나에서 서버 기본 컨텍스트와 API `options.num_ctx`를 함께 구성한다. KV cache·Flash Attention·parallel·max loaded models는 서버 시작 시 반영되므로 이미 실행 중인 Ollama에는 환경변수 전달 후 재시작이 필요하다. `.env.local`을 만드는 것만으로 실행 중인 서버 설정이 바뀌지는 않는다. 서버 환경은 해당 서버에 접속하는 모델에 적용된다. 현재 로더 구현은 설정을 반환하며 서버 프로세스 시작·재시작은 후속 실행 어댑터에서 담당한다.

```java
OllamaConfig config = new OllamaConfigLoader().load(assistantRoot);
ProcessBuilder server = new ProcessBuilder("ollama", "serve");
server.environment().putAll(config.server().environment());
Map<String, Object> requestParameters = config.request().apiParameters();
// Planner와 LOCAL Worker에 같은 config를 주입한다.
```

현재는 빌드 골격 이전의 설정 로더만 구현했다. 외부 의존성 없는 테스트를 Java 21 이상 도구로 실행할 수 있다. `build/config-tests`를 만든 뒤 컴파일·실행한다.

```powershell
New-Item -ItemType Directory -Force build/config-tests
javac --release 21 -encoding UTF-8 -d build/config-tests src/main/java/com/localfirst/assistant/config/*.java src/test/java/com/localfirst/assistant/config/*.java
java -cp build/config-tests com.localfirst.assistant.config.OllamaConfigLoaderTest
```

공식 설정의 적용 위치는 [Ollama 서버 설정](https://docs.ollama.com/faq)과 [Chat API](https://docs.ollama.com/api/chat)를 따른다.

## 5. 사용자 경험 (초기 목표)

IntelliJ에서 개발 중인 **다른** Git 프로젝트 루트의 터미널에서 CLI를 실행한다. 예시 명령어(아직 구현되지 않았으며 이름 미확정):

```powershell
agent run "검색 API의 입력 검증 오류를 수정해줘"
agent run "방금 수정한 검색 API 테스트를 추가해줘"  # 작업 기록을 이용한 후속 요청
```

- CLI는 `cwd`(프로젝트 경로)를 입력으로 전달하거나 명시적 `--project`를 지원한다. 경로 오인 시 작업을 중단한다.
- 프로젝트의 원본 파일은 보호하고, 사람이 준비한 별도 Git worktree 또는 승인된 격리 경로에서 수정한 후 검증·사용자 반영 절차를 거친다. 제품은 worktree 생성·삭제를 포함한 Git 변경 명령을 실행하지 않는다.
- 작업 종료 후 실행 결과, 변경 사항, 검증, 선택된 모델과 근거, 사용량·시간, 미완료 사항을 출력한다.
- 프로젝트마다 연속된 개발 맥락을 유지하되 불필요하게 전체 채팅을 매번 모델로 보내지 않는다.

## 6. 검증된 증거와 한계

### 3차 — Qwen의 작업 분석/라우팅

- Qwen Planner가 실제 프로젝트 관련 분석/계획 테스트에서 기계적 PASS를 달성한 기록이 존재한다. 그러나 일부 작업은 불필요하게 CODEX에 위임하는 경향을 보였고, 장문 구조화 출력으로 수백 초/출력 한도를 소모하는 문제가 있었다.
- **필수 개선 1:** Planner는 짧은 스키마 출력으로, 근거 수집은 별도 제한된 INSPECT로 분리.
- **필수 개선 2:** 쉬운 작업의 CODEX 자동 위임을 줄이고, 위험도·변경 범위·검증 가능성·실패 비용으로 판단. 무조건 LOCAL 재시도나 무조건 CODEX 위임 모두 금지.

### 4차 — Qwen의 실제 Java 코드 수정

- Java 21 합성 과제 **2종**, 공개+숨김 테스트 **34/34 PASS**(입력 검증 20/20, 중복 요청 14/14), 코드 1회 수정씩, 전체 tool 호출 22회 / 모델 API 11회 / 누적 로컬 입력 토큰 32,061 / 출력 8,382 / 전체 358.05초.
- 당시 로컬 모델은 별도 평가용 도구 환경에서 실행됐으며, **Codex CLI + Qwen의 32K 컨텍스트 적합성, 여러 파일 변경, 실제 Spring/JPA/DB 통합, 실패 디버깅은 검증되지 않았다.** 작은 샘플 성능을 일반화하지 않는다.
- 원시 결과는 `evidence/` 아래에 보관했다. 기록이 없는 결과는 성공·실패로 임의 보완하지 않는다.

### 성능 기준

Codex 단독 기준선과 로컬 우선 구조를 **같은 Git 커밋·같은 작업·동일한 성공 기준**으로 비교한다. 종료시간, LOCAL 호출수/성공률, CODEX 승격률, 코드 품질, 테스트 회귀, 캐시된/실측 가능한 토큰, 구독 사용량 가용 여부, 27K(`27648`) 실제 VRAM/CPU offload 등을 기록한다. 절감 목표 퍼센트·timeout 숫자·승격 임계치는 실측·사용자 합의 전에 확정하지 않는다.

전체 작업 시간은 요청 수락부터 최종 검증·결과 저장까지로 측정하고 Planner·LOCAL·CODEX·검증 시간을 함께 구분한다. 초기 시간 허용 기준은 Codex 단독 실측 대비 약 2배다. 이 비교는 개발 중 LOCAL 및 하이브리드 성능 평가용이며, 제품이 매 요청마다 비교용 CODEX를 추가 실행한다는 의미가 아니다. 실행 전 예상치는 실측 기준선과 구별하며, 기준선이 없는 작업의 예상 시간을 확정값으로 보고하지 않는다. 두 PC의 하드웨어·모델·빌드 환경을 구분하여 기록한다.

## 7. 결정 기록 및 사용자 승인 게이트

### 이미 결정 — 재질문 불필요

- Local-First Hybrid 구조, Qwen Planner + Java 결정적 Controller, Harness 재사용, 프로젝트 지침 우선, Outer/Inner Loop, 검증 게이트
- LOCAL Coding Worker = 첫 선택 **Codex CLI + Ollama/Qwen**; CODEX Worker = 기존 Codex CLI + OpenAI
- Codex 통합 C전략의 C1→C2, 첫 제품 실행 R1→필요 시 R2
- 작업 기록을 지속 저장하여 요청 사이 연속 개발 가능하게 할 것
- 초기 MVP 범위는 Windows의 Java 및 다른 언어 프로젝트, 사용자 작업 PC 두 대. 추가 언어·검증 도구 조합은 별도 결정
- 두 PC에서 이 제품 개발을 이어갈 때 하네스가 문서에 남긴 작업 결과를 사용. 세션 내부 정보 이전이나 제품의 PC 간 자동 동기화는 요구하지 않음
- 품질·성공률 유지 및 Codex 사용량 절감을 전제로 Codex 단독 대비 전체 시간 약 2배까지 초기 허용
- 기존 전역 Codex 인증/MCP 및 타 프로젝트 원본 손대지 않기
- 모든 프로젝트에서 CODEX 사용 허용. Planner 추천과 Java 정책에 따른 직접 라우팅·승격은 클라우드 호출 자체의 재승인 없이 수행하며 기존 허용 범위 밖 파일은 추가 확인
- Git 조회 자동 실행은 허용하되 Git 변경 명령은 사람이 직접 실행

### 아직 결정 또는 검증 필요

| 항목 | 추천/검증 | 누구에게 언제 묻나 |
|---|---|---|
| Spring Boot Non-Web 채택 | 컴포넌트 수와 DI의 편의를 고려해 권고 | 초기 스캐폴딩 전 사용자 승인 |
| 추가 지원 언어·빌드 도구 | MVP에서 실제 사용할 검증 조합 구체화 | 제품 범위 인터뷰 |
| 초기 실행 쓰기·명령·네트워크 권한 | 최소 권한, 격리 디렉터리, 푸시 금지 | 첫 코드 수정/테스트 전 승인 |
| Codex LOCAL 프로필·`codex exec` 옵션 | 설치 버전 `--help` 및 공식 문서 대조, 전역 설정 무변경 | 기술 검증 후 선택 제시 |
| 27K 컨텍스트의 LOCAL Harness 적합성 | 확정된 27K(`27648`)로 Codex CLI 개발 PoC. 컨텍스트 자동 상향 금지 | 성능/VRAM 증거 확보 후 변경 필요 시 |
| 작업 메모리 저장 엔진 | SQLite를 기본 후보로 제시, 로컬 정보 보호 | 영속화 구현 전 |
| 로그·diff·실패 정보의 보존 및 민감정보 보호 | CODEX 사용은 모든 프로젝트에서 허용. 비밀정보 제외·필요한 정보 전달·보존 정책 구체화 | CODEX 승격 실장 전 |
| 재시도/감사/승격 기준 숫자 | 벤치마크 후 정책으로 확정 | 기준선 확보 후 |

**질문 원칙:** 필요한 결정이 생기면 공식 자료와 대안·구현 비용·품질/보안 영향을 짧게 비교하고 인터뷰한다. 명시적인 결정이 없는 것을 확정으로 쓰지 않는다. 승인 없이 위험한 변경을 실행하지 않는다. 진행 가능한 읽기 전용 작업이나 별도 허가된 범위의 구현은 계속 가능하다.

## 8. 공식 참고 자료

- Spring Boot 비웹 앱: https://docs.spring.io/spring-boot/how-to/application.html
- Ollama 구조화 출력: https://docs.ollama.com/capabilities/structured-outputs
- Ollama + Codex CLI: https://docs.ollama.com/integrations/codex (현재 64K 컨텍스트 권고)
- Codex 비대화형 실행: https://learn.chatgpt.com/docs/non-interactive-mode
- Codex 플랫폼 통합 계층: https://developers.openai.com/blog/codex-as-a-platform
- Codex AGENTS.md: https://learn.chatgpt.com/docs/agent-configuration/agents-md
- Git worktree: https://git-scm.com/docs/git-worktree
- Codex 장기 작업과 저장소 문서화: https://developers.openai.com/cookbook/examples/codex/iterating-development-workflows-with-codex

작성 시점 이후 CLI 옵션·API 제약이 바뀔 수 있다. 실제 개발 시 설치 버전과 최신 공식 문서를 다시 확인한다.
