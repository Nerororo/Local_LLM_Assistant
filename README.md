# Codex 개발 시작 안내 — Local-First Hybrid AI Coding Agent

이 폴더는 **실제 개발 착수용**이다. 단순한 계획/하네스 시안이 아니며, 승인된 범위에서 Codex가 Java 구현과 테스트까지 수행하도록 구성했다.

## 처음 시작하는 순서 (권장)

1. GitHub 원격 저장소는 사용자가 직접 만든다. **아직 URL이 없다면 로컬 빈 프로젝트부터 시작해도 된다.** 원격 생성 권한을 Codex에 위임하지 않는다.
2. 원격 저장소를 **빈 프로젝트 폴더**로 clone하거나, 이미 clone한 프로젝트 루트를 준비한다. 아직 Gradle/Spring Boot를 자동 생성하지 않아도 된다.
3. 이 패키지의 **모든 파일과 `sources/`, `evidence/` 디렉터리**를 해당 **저장소 루트**에 복사한다. `AGENTS.md`는 루트에 둔다. 이미 파일이 있다면 무조건 덮어쓰지 말고 병합 여부를 검토한다.
4. IntelliJ에서 **그 저장소 루트**를 열고 Codex IDE 확장 또는 Codex CLI를 해당 작업 디렉터리에서 실행한다.
5. 첫 Codex 요청에 `IMPLEMENTATION_SPEC.md`의 **10. 첫 Codex 세션에 내릴 작업 명령**을 전달한다. 최초 세션은 M0 기술 확인/필요 승인부터 하고 승인된 범위는 실제 M1 구현으로 이동한다.
6. 첫 구현 후에는 `IMPLEMENTATION_SPEC.md`의 **해당 Milestone만** 명시하고 Codex가 diff/테스트 증거와 함께 보고하도록 한다.

**질문에서 제안한 '프로젝트 기준 문서만 먼저 주고, 나중에 하네스/실행 명세서를 전달'하는 방식보다는 세 문서를 처음부터 저장소에 두는 편이 좋다.** Codex는 `AGENTS.md`를 자동 발견할 수 있지만, 나머지 문서는 `AGENTS.md`의 안내에 따라 필요할 때 읽도록 한다.

## 3개의 핵심 문서

| 파일 | 무엇을 담는가 | 어느 시점에 보는가 |
|---|---|---|
| `PROJECT_BASELINE.md` | 왜 만드는지, 제품 아키텍처/확정·미확정 결정, 시험 근거, 비목표 | 처음 설계 확인, 구조 변경 검토 |
| `DEVELOPMENT_HARNESS_GUIDE.md` | Codex가 이 저장소에서 지킬 범위/검증/권한/문서 읽기 원칙 | 프로젝트의 개발 하네스 기준, 위험 작업·리뷰 |
| `IMPLEMENTATION_SPEC.md` | M0~M8의 구현 단위, 인터페이스·단계별 수용 기준, 첫 실행 프롬프트 | 실제 단계별 코딩·테스트 |

`AGENTS.md`는 이 문서를 연결하는 **짧은 자동 안내서**. 817줄 원본 요약은 `sources/`에 변경 없이 보존했다. `evidence/`의 JSON은 테스트 수치 출처이지 제품 코드가 아니다.

## Codex 첫 세션 프롬프트 (복사하여 사용)

> 저장소 루트의 `AGENTS.md`, `PROJECT_BASELINE.md`, `DEVELOPMENT_HARNESS_GUIDE.md`, `IMPLEMENTATION_SPEC.md`를 기준으로 이 제품의 **실제 개발**을 시작해. 이전 채팅 내용은 알 필요 없어. 확정 결정을 존중하고 미확정 기술 선택을 임의로 확정하지 마. 먼저 M0을 읽기 전용으로 확인하고, 이미 승인된 작업 범위가 있다면 M1의 최소 스캐폴딩과 테스트부터 수행해. Spring Boot Non-Web 최종 선택과 실행 권한 등 승인 대기 사항은 공식 문서·비용·대안과 함께 질문해. LOCAL/CODEX는 초기 Codex CLI를 사용하되 LOCAL=Ollama/Qwen, CODEX=OpenAI로 분리하고, 기존 Codex 설정/MCP를 건드리지 마. GitHub 원격은 내가 생성해 URL을 줄 것이므로 직접 만들거나 push하지 마. 변경 파일·실행한 테스트·남은 리스크·다음 승인 사항을 보고해. M0~M7을 한 번에 구현하지 마.

## 이후 매 세션의 사용 예

> 이번에는 `IMPLEMENTATION_SPEC.md`의 M2만 구현해. `AGENTS.md`와 현재 범위에 필요한 지침을 따르고, `PROJECT_BASELINE.md`의 라우팅·비목표를 준수해. 수정 파일, 실제 테스트, 미해결 항목을 보고해. 다른 Milestone으로 자동 이동하지 마.

## 2개의 서로 다른 확장 축

- **코딩 Harness 통합:** C1=`codex exec` → 필요 시 C2=App Server.
- **우리 프로그램의 실행 방식:** R1=CLI 호출마다 Java 실행·종료 → 필요 시 R2=백그라운드 상시 프로세스.
- R1에서도 작업 상태/세션 참조를 **파일/DB에 지속 저장**해 다른 CLI 실행에서 후속 개발 가능해야 한다.

## 공식 문서 검토 기준

`PROJECT_BASELINE.md` 하단의 링크들을 참조. 특히 CLI 버전별 플래그, Ollama/Codex의 64K 권고와 32K 실측 성능, `codex exec`의 로컬 공급자 설정 및 권한은 실제 환경에서 검증한 뒤 사용한다.

## 주의 사항

- 문서 패키지 복사만으로 Java 애플리케이션이 만들어지지는 않는다. **개발 구현 지시를 실제로 실행**해야 한다.
- 임의로 `AGENTS.md`나 기존 프로젝트 파일을 덮어쓰지 않는다.
- 사용자가 생성한 GitHub 원격 URL이 없으면 로컬 파일 준비·읽기 전용 확인은 가능하나 원격 연결/push는 기다린다.
- `evidence/`의 실험 원시 JSON/ZIP은 사용자 PC의 절대 경로·평가 소스 등이 포함될 수 있어 `.gitignore`가 기본적으로 GitHub 추적에서 제외한다. 공개 저장소에 포함하려면 직접 검토·익명화한다.
- Java/Spring/Gradle 및 Codex/Ollama 버전이 달라질 수 있으므로 사용 PC에서 재확인한다.
