# 개발 실행 명세서 — 단계별 구현·검증·승인 게이트

> 이 문서는 Codex가 *무엇을 실제로 구현하고 언제 완료라고 판정할지* 정한다.
> 제품 목표·확정 결정은 `PROJECT_BASELINE.md`, 개발 시 수행 규칙은 `DEVELOPMENT_HARNESS_GUIDE.md`가 우선한다.
> 특정 구현 클래스·명령 이름은 **설계 제안**이며 사용자 확정 아키텍처를 변경하지 않는 범위에서 검증 후 수정할 수 있다.

## 0. 구현 원칙과 전체 범위

- **초기 목표:** 실제 프로젝트에서 `CLI 명령 → Qwen Planner → Java 정책/Worker 선택 → Codex CLI LOCAL 또는 CODEX → diff/테스트 검증 → 결과 및 작업 상태 저장`이 작동하는 기능성 MVP.
- **지원 범위:** Windows의 두 작업 PC에서 Java와 다른 언어의 Git 프로젝트를 대상으로 한다. 추가 언어·빌드 도구 검증 조합은 별도 결정한다. 이 제품 개발의 PC 간 인계는 하네스가 남긴 작업 결과 문서로 수행하며, 세션 내부 정보 이전이나 제품의 PC 간 자동 동기화는 구현 요구가 아니다. 제품의 R1 작업 영속화 요구는 유지한다.
- **초기 평가 허용 기준:** 품질·성공률 유지 및 Codex 사용량 절감을 전제로 전체 작업 시간은 Codex 단독 대비 약 2배까지 허용한다. 개발 중 LOCAL/하이브리드 성능 비교를 위한 기준이며 매 제품 요청마다 비교용 CODEX를 추가 실행하지 않는다. 비교 기준선은 실측하며 이 비율을 자동 종료 timeout으로 사용하지 않는다.
- **라우팅 권한:** 모든 대상 프로젝트에서 CODEX 사용을 허용한다. Planner 추천과 Java 정책에 따라 LOCAL/CODEX를 직접 선택·승격하며 호출 자체는 재확인하지 않는다. 기존 허용 범위 밖 파일의 읽기·수정은 추가 확인한다.
- **Git 권한:** 읽기 전용 조회는 허용한다. 파일·인덱스·브랜치·이력·원격 상태 등을 변경하는 Git 명령은 사람이 직접 실행한다. Java와 Worker의 worktree 생성/삭제·commit·checkout/switch·fetch/pull/push 등은 금지하며 스크립트 등으로 우회하지 않는다.
- 초기에는 Java 21의 단일 애플리케이션(Modular Monolith)으로 개발한다. Spring Boot Non-Web은 **권고안**으로 사용자 승인 후 스캐폴딩.
- 첫 LOCAL Harness는 Codex CLI + Ollama/Qwen. Cloud Worker는 기존 Codex CLI/OpenAI. **둘 다 같은 이름의 CLI를 사용하지만 독립 실행/모델 공급자/작업 세션**으로 관리한다.
- 초기 CLI는 **명령 호출마다 실행하고 종료하는 R1 방식**. 프로세스 종료 후에도 다음 요청에 필요한 작업 맥락은 영속화한다. 이후 필요 시 상시 실행 R2/IPC로 확장한다.
- 원본 기획안 Phase 0~7을 존중하되 처음 구현할 작은 범위를 M0~M8로 나눈다. **M0~M2는 통합 PoC이고, M7이 완료돼야 C전략 C1 기능성 MVP를 완료**했다고 판단할 수 있다.
- 한 단계 종료 후 자동으로 다음 단계까지 개발하지 않는다. 실제 결과와 사용자 승인 범위를 확인한다.

## 1. 처음 실행할 때: 기술 상태·사용자 결정 확인 (M0)

### 착수 조건

- 새 프로젝트 경로가 지정되어 있고, Codex가 기존 여행 프로젝트를 새 도구 프로젝트로 오인하지 않는다.
- 사용자가 스캐폴딩 언어/프레임워크 및 새 저장소 파일 생성 권한을 명시적으로 승인한다. 아직 승인되지 않은 항목은 읽기 전용 확인과 설계 명세를 먼저 수행한다.

### 검토 사항 (PowerShell 예시; 실제 호출 허가 및 가용 여부에 따름)

```powershell
java -version
git --version
ollama --version
ollama list
codex --version
codex --help
codex exec --help
```

- 설치 버전에서 Codex CLI의 로컬 모델 선택, 프로필, JSONL, read-only/workspace-write, stdin/프롬프트 전달 방법을 확인한다.
- Ollama 모델 별칭·컨텍스트·Thinking 설정·`ollama ps` GPU/CPU 비율을 확인한다.
- Spring Boot Non-Web vs 순수 Java의 비용을 요약하고 사용자 선택을 받는다(현재 권고: Spring Boot Non-Web).
- 이미 승인한 LOCAL/Cloud Codex CLI 구조를 다시 선택하도록 요구하지 않는다.

### M0 완료 조건

실행 환경·버전·기존 설정 보호·PoC 제약·남은 사용자 승인 사항을 표로 보고. **기술 확인만으로 실행 가능/성공이라고 판정하지 않음.**

## 2. M1 — 프로젝트 실행 골격 및 CLI 진입점

### 범위

- Java 21 + 선택이 승인된 빌드·앱 구성. Spring Boot를 승인한 경우 `WebApplicationType.NONE` 또는 동등한 설정으로 내장 웹 서버 미사용.
- 도메인·정책(순수 Java), 응용 서비스, 외부 Adapter(HTTP/프로세스/Git/저장소)를 구분한다. 처음부터 여러 Gradle 서브프로젝트는 만들지 않는다.
- CLI 명령을 수락하고 현재 프로젝트 경로를 정확하게 판별. 실제 다른 저장소 수정은 이 단계에서 수행하지 않는다.
- 명령 이름 예시(미확정): `agent run "..."`, `agent status`, `agent history`. `run` 명칭은 샘플이지 구현 완료 명령이 아니다.

### 제안 패키지 구조 (실제 Java 패키지 이름은 저장소 기준으로 결정)

```text
src/main/java/<base>/
  cli/               # CLI 파싱·입력·출력
  domain/            # Task, State, AgentChoice, Policy data
  application/       # TaskOrchestrator, ExecutionController
  port/              # PlannerPort, WorkerPort, ValidationPort, TaskStorePort
  infrastructure/
    ollama/          # Ollama HTTP Adapter
    codex/           # Codex Process Runner, Local/Cloud 어댑터
    workspace/       # Git/worktree
    validation/      # 빌드/테스트/변경 경로
    persistence/     # Task Memory
  config/
src/test/java/<base>/
```

### M1 검증

- 실행 옵션 오류·프로젝트 경로 누락·Git 저장소 오인·비웹 실행 여부 테스트.
- 외부 Ollama 또는 Codex가 없어도 도메인/CLI 검사 단위 테스트 실행 가능.
- 빌드·테스트 명령을 문서화. 첫 요청 처리 후 프로세스가 종료됨을 확인.

## 3. M2 — Ollama Planner 및 짧은 구조화 라우팅

### 계약 (예시, 확정 스키마 아님)

```json
{
  "taskType": "BUG_FIX",
  "risk": "LOW",
  "recommendedAgent": "LOCAL",
  "reason": "Small change with relevant automated tests",
  "requiredEvidence": ["applicable-instructions", "relevant-test"],
  "verification": ["targeted-tests"]
}
```

`recommendedAgent`은 `LOCAL`, `CODEX`, `INSPECT` 가운데 하나. `INSPECT`는 별도 Worker라기보다 추가 근거 확보를 요구하는 제한된 상태이며, `INSPECT` 재귀 폭주를 막는다. `risk`와 문장 등의 정확한 값은 Java enum/Schema로 검증.

### 범위

- Project Discovery: Git 상태, 빌드 시스템, 존재하는 루트/대상 경로 `AGENTS.md`와 지침 위치 확인. **프로젝트 전체 내용을 LLM에 선전송하지 않는다.**
- `OllamaPlannerAdapter`가 Ollama `/api/chat`에 스키마 기반 요청을 보내고 Java에서 응답을 역직렬화/검증한다.
- `ExecutionController`는 Planner 추천을 정책으로 재평가해 고위험 작업의 직접 CODEX 라우팅을 허용한다. CODEX 선택 자체는 재확인하지 않으며 파일·실행 권한 확대는 별도 확인한다. 예외/짤림/비정상 응답 시 FAIL-CLOSED 또는 사용자/INSPECT 요청.
- Planner 응답 크기, 지연, 입력·출력 토큰, 모델 정보를 수집한다. 3차 테스트에서 발생했던 장문 보고서/출력 한도 소모를 회귀 테스트로 막는다.

### M2 검증

- 작은 수정/고위험 수정/근거 부족/JSON 스키마 위반/빈 출력/타임아웃 등 최소 사례 테스트.
- LOCAL에 적합한 쉬운 과제를 무조건 CODEX로 보내지 않는지 회귀 사례 확인. 사용자 승인 없는 자동 위임 임계값 숫자 확정 금지.

## 4. M3 — 이중 Codex CLI Worker 실행 PoC

### 책임 경계

- **공통:** 프로세스 실행, stdout JSONL 파싱, stderr, exit code, 사용자 중단/timeout, 실제 모델/공급자 식별, 오류/부분 결과 정규화.
- **LOCAL Worker:** Codex CLI Harness를 Ollama의 Qwen으로 실행. 무료/로컬이라고 기대했는데 실제 클라우드 인증으로 빠지는 fallback을 허용하지 않는다.
- **CODEX Worker:** 기존 Codex CLI 인증/모델/MCP를 사용해 OpenAI 모델 실행. 사용자 기존 CLI 프로필·전역 설정을 무단 수정하지 않는다.

### 호환성 확인 순서

1. 최신 Ollama 공식 통합 문서의 `ollama launch codex`, `codex --oss`, `-m`, 프로필 동작을 확인한다. **설정 생성/변경은 먼저 사용자 승인 여부를 확인**한다.
2. `codex exec --help`로 비대화형에서도 로컬 공급자를 **명시적·재현 가능하게** 선택할 수 있는지 확인한다. 동작이 불명확하면 실행하지 않고 결과를 보고한다.
3. 격리된 샘플 프로젝트에서 read-only 명령을 먼저 실행하고, 승인된 `workspace-write` 수준에서만 실제 파일 수정을 시도한다.
4. LOCAL과 CODEX 각각에서 반환된 이벤트·사용량·모델 정보를 수집해 경로 구분을 증명한다.
5. LOCAL의 Qwen **27K(`27648`) 컨텍스트**로 작은 파일 수정·도구 호출·테스트를 반복 평가한다. 현재 확정값을 사용하며 컨텍스트를 자동 상향하지 않는다. 변경이 필요하면 VRAM/CPU offload 증거와 사용자 선택을 확인한 후에만 실행한다.

### 예시 (실행 전에 설치 버전 확인, 자동화 명령을 확정한 예시는 아님)

```powershell
# 수동 호환성 확인 참고용. 자동화 명령은 사용 환경에서 검증 후 확정
ollama launch codex
codex --oss
codex exec --help
```

현재 공식 문서상 `codex exec --json`은 JSONL 이벤트를 제공하며, 기본 샌드박스는 read-only다. 쓰기가 필요하다면 격리 범위와 사용자 허가에 따라 `--sandbox workspace-write` 등 **설치 버전에서 지원되는 옵션**을 사용한다. 오래된 `--full-auto`를 복사해 사용하지 않는다.

### M3 검증

- LOCAL의 클라우드 모델 자동 fallback 여부 테스트. 불확실하면 실행 중단.
- JSONL 이벤트 누락·잘림·구문 오류, stderr 경고, 비정상 종료, 취소, timeout에 대한 Java 단위/통합 테스트.
- Qwen 27K(`27648`) 실제 코딩 성능과 offload를 기록. 실패 시 문제 유형을 정리해 **Pi/Cline 전환 여부는 사용자에게 질문**.

## 5. M4 — Git 작업 공간과 독립 검증 엔진

### 범위

- 사용자 원본 working tree를 보호하고, 사람이 준비한 Git worktree 또는 승인된 격리 디렉터리를 사용한다. 제품은 worktree 생성/삭제 등 Git 변경 명령을 실행하지 않는다. 격리 공간이 없다면 원본을 수정하지 않고 준비를 요청한다.
- 사용자에게서 승인받은 작업 범위만 쓰기 허용; 해당 작업의 `AGENTS.md` 및 필요한 지침 확인. 기존 허용 범위 밖 파일의 읽기·수정은 추가 확인한다.
- 실제 diff, 변경 파일 경로, 기존 미커밋 변경 여부, Git 상태, 테스트 실행 결과를 수집.
- 특정 빌드 명령이 안전하다고 자동 가정하지 않는다. 실행 전 승인과 OS·프로세스 권한 정책 적용.
- `WorkerFinished`와 `ValidationPassed`를 구별하고, 테스트가 부족하면 위험도/검증 수준을 낮춰 보고.

### M4 검증

- 원본 파일을 건드리지 않고 격리 작업 공간에서만 수정하는 테스트.
- 허용 경로 밖 접근·테스트 실패·빌드 실패·Git dirty state·사용자가 준비한 worktree의 누락/중복 처리 테스트. Git 변경 명령이 Worker·Java·검증 스크립트에서 실행되지 않는지 확인.
- 검증 완료 후 변경 사항과 검증 결과를 사용자에게 제시한다. Git을 통한 반영·정리는 사람이 직접 수행한다.

## 6. M5 — Java 실행 Controller 및 작업 영속화 (요청별 R1에서도 필수)

### 상태 계약 (초안)

`CREATED → DISCOVERING → PLANNING → ROUTED → RUNNING → VALIDATING → COMPLETED`

실패/정책 분기: `INSPECTING`, `REPAIRING`, `ESCALATING`, `AWAITING_APPROVAL`, `FAILED`, `TIMED_OUT`, `CANCELLED`.

- 상태 이전 가능 여부는 Java가 검사; 동시 실행 중 중복 작업 처리와 재시도 횟수를 관리.
- 완료와 실패 시 Task ID, Project ID/절대경로 식별정보, 요청 목표, 변경 파일/커밋 기준, 검사 결과, 관련 지침 경로, 모델/토큰, 세션 재개 참조(지원 시), 미완료 항목을 지속 저장.
- SQLite는 원본 기획의 초기 저장소 제안이며 실제 라이브러리·저장 방식은 승인된 단계에서 선택. 저장된 내용은 민감정보 필터링, 로컬 보호, 손상/재시작 테스트 필요.
- 요청마다 Java 프로세스를 종료해도 `agent run` 후속 명령에서 이전 작업 결과를 인식할 수 있어야 한다. RAM 객체 또는 Ollama KV cache 보존에만 의존하지 않는다.
- 동일 프로젝트 후속 요청과 별개 새 프로젝트를 정확히 구별한다. 이전 상태 전체를 매번 Planner/Worker에 넣지 않는다.

### M5 검증

- 명령을 두 번 **서로 다른 Java 프로세스로** 실행하고 이전 Task 요약/검증 결과를 불러오는 테스트.
- 작업 DB 손상/중단·부분 저장·비밀정보 포함·잘못된 프로젝트 선택에 대한 검사.

## 7. M6 — LOCAL 실패 → CODEX 승격 및 인계

### Context Packet 최소 정보

```json
{
  "taskId": "example-001",
  "objective": "Fix search request validation",
  "workspace": "<validated-worktree-path>",
  "instructionPaths": ["AGENTS.md"],
  "changedFiles": ["src/main/java/.../SearchService.java"],
  "verification": {"status": "FAILED", "failedTests": ["SearchServiceTest"]},
  "localAttempts": 1,
  "escalationReason": "repeated-failure",
  "nextAgent": "CODEX"
}
```

**예시 값**이며 실제로 확인된 파일/실패만 기록. 전송 전 민감정보를 제거하고 현재 파일·diff·로그의 필요한 부분만 전달한다. 프로젝트 지침은 경로를 전달하고 Codex가 원본을 읽도록 한다. 앞선 Worker의 전 대화를 복제하거나 Codex가 지침을 읽지 않게 하는 방식은 채택하지 않는다.

### 실행 흐름

1. LOCAL 프로세스 종료를 확인하고 해당 작업 공간의 변경 diff/실패 결과 수집.
2. Java 정책이 시간/실패 유형/위험도와 예산을 판단해 CODEX 승격 여부를 결정한다. 모든 프로젝트에서 CODEX 사용이 허용되므로 호출 자체는 재확인하지 않는다. 기존 허용 범위 밖 파일이나 실행 권한 확대가 필요한 경우 추가 확인한다.
3. CODEX가 동일한 검증된 작업 공간에서 변경 상태를 읽고 개발을 이어간다. 동일 파일 동시 수정 금지.
4. CODEX 종료 후 독립 검증. 실패 시 무한 LOCAL↔CODEX 루프를 만들지 않는다.
5. 필요한 경우 원본과의 차이를 사용자에게 제시하고 반영 여부를 요청.

### M6 검증

- LOCAL 강제 실패 → Context Packet → CODEX 실행 → 테스트 통과의 end-to-end 예시.
- 동시에 같은 worktree를 수정하지 않음, 텍스트/바이너리 diff, 민감정보 누락, 비정상 종료, 사용량 중복 계산 검사.

## 8. M7 — C전략 C1: 기능성 MVP 완료 판정

아래를 **모두** 만족해야 C1 MVP 완료:

- 요청별 R1 CLI에서 실제 Git 대상 프로젝트 개발 작업 가능(가상의 단순 샘플 저장소로 먼저 확인).
- 작은 작업은 LOCAL만으로 완료되고 **클라우드 Codex가 호출되지 않았음을 관측 가능**.
- 고위험/복잡 작업은 정책에 따라 CODEX 직접 라우팅 가능.
- LOCAL 실패 → CODEX 인계 → 독립 검증, 무한 재시도 없는 회복 흐름 성공.
- 대상 프로젝트 적용 원본 규칙 준수, 격리된 작업 공간, 변경 diff, 컴파일·테스트/검증 실패 감지.
- 둘 이상의 **별도 CLI 실행 프로세스**에서 동일 프로젝트 후속 작업 맥락 복원 성공.
- 선택한 모델/공급자, 종료 시간, 호출수·토큰, 실패율·승격 비율을 구분하여 보고.
- 기존 Codex 전역 설정·인증·MCP, 원본 대상 저장소, GitHub 원격 등이 승인 없이 변하지 않음.
- Git 조회만 자동 실행되며 Git 변경 명령은 실행되지 않음. CODEX 직접 라우팅·승격은 클라우드 호출 자체의 재승인 없이 가능하고 기존 허용 범위 밖 파일 접근은 추가 확인됨.
- `README.md`에 실행법, 테스트 방법, 알려진 제약, 현재 호환 범위가 기재됨.

M7 완료 후에야 Codex 단독과 비교해 코드 정확성/실제 사용량/시간/승격률을 평가하고 최적화 근거를 만든다. **토큰 절감이 아직 실제로 관측되지 않았다면 성공이라고 주장하지 않는다.**

## 9. M8 이후 — 측정 후에만 확장

- C전략 C2 (Codex App Server): 진행 중 승인, 실시간 Thread/Turn 제어, 필요하면 중단·재개·멀티 세션. **C1 완료와 별도 사용자 승인 필요**.
- 제품 실행 R2 (상시 프로세스): 백그라운드 Java 프로세스 + IPC/localhost 전송, 장기 작업/동시 요청. 이는 C2와 **독립 선택**으로 한쪽만 먼저 구현할 수도 있다.
- Context Engine 고도화, AST/JavaParser, 캐시, 하드웨어 자동 프로파일, 다중 Worker·서브에이전트, 웹 UI, 패키징은 실제 병목과 사용 사례가 확인된 뒤 추진.
- 여러 구조의 비교: Codex 단독, Codex 메인+Ollama 서브, Java+Qwen Planner+선택적 Codex, 마지막 구조의 선택적 검색 최적화. 모든 구조를 완성된 제품으로 중복 구현하지 말고 작은 동일 과제로 비교.

## 10. 첫 Codex 세션에 내릴 작업 명령

> **개발 시작 프롬프트** (새 저장소 루트에서 사용)
>
> 이 저장소의 `AGENTS.md`, `PROJECT_BASELINE.md`, `DEVELOPMENT_HARNESS_GUIDE.md`, `IMPLEMENTATION_SPEC.md`를 확인해. 과거 채팅은 전제로 하지 마. 현재 확정된 아키텍처와 보류 결정, M0~M7의 종료 조건을 구분해. 먼저 Git 상태, JDK/Ollama/Codex 버전, 현재 프로젝트 파일을 **읽기 전용으로** 검토하고 M0 결과를 보고해. Spring Boot Non-Web 채택·작업 권한 등 아직 명시 승인되지 않은 사항은 공식 문서 근거와 구현 영향·선택지를 제시하고 물어봐. 승인된 안전 범위가 있다면 M1의 최소 코드부터 실제로 구현하고 테스트해. 한 번에 M0~M7을 완성하려 하지 말고, 변경 파일/실행 명령/테스트 결과와 다음 승인을 명확히 보고해. Git 읽기 전용 조회는 허용하지만 Git 변경 명령은 사람이 직접 실행하므로 Codex는 실행하지 마. 모든 프로젝트에서 CODEX 사용은 허용되며 기존 허용 범위 밖 파일은 추가 확인해.

## 11. 공식 기술 근거

- Spring Boot Non-Web: https://docs.spring.io/spring-boot/how-to/application.html
- Ollama API 구조화 출력: https://docs.ollama.com/capabilities/structured-outputs
- Ollama Codex CLI 통합 및 64K 권고: https://docs.ollama.com/integrations/codex
- Codex `exec` JSONL·샌드박스·재개: https://learn.chatgpt.com/docs/non-interactive-mode
- Codex `exec` / SDK / App Server 차이: https://developers.openai.com/blog/codex-as-a-platform
- Codex 장기 작업·단계별 문서: https://developers.openai.com/cookbook/examples/codex/iterating-development-workflows-with-codex
- Git worktree: https://git-scm.com/docs/git-worktree
