# AGENTS.md — Local-First Hybrid AI Coding Agent 저장소

이 지침은 **새 범용 코딩 에이전트 프로그램을 개발하는 저장소 자체**에 적용된다. 프로그램이 나중에 개발할 다른 프로젝트의 `AGENTS.md`와 혼동하지 않는다.

## 개발 기준과 문서 사용

- **제품 목표·확정 결정:** `PROJECT_BASELINE.md`
- **Codex 개발 행동 규칙·안전·검증:** `DEVELOPMENT_HARNESS_GUIDE.md`
- **현재 구현 단계·완료 조건:** `IMPLEMENTATION_SPEC.md`
- **최초 사용자 요약본:** `sources/USER_ORIGINAL_PROJECT_BRIEF.md` (변경 금지)
- 새 세션 첫 작업에선 세 문서의 관련 부분을 확인한다. 이후 매 작업마다 전부 다시 읽지 말고 현재 작업과 직접 연관된 부분만 조회한다.

## 반드시 지킬 제품 계약

1. Java 21 중심 Local-First Hybrid: Qwen은 짧은 구조화된 LOCAL/CODEX/INSPECT 추천, **Java Controller가 실행/권한/예산/검증 최종 제어**.
2. 초기 LOCAL Coding Harness = Codex CLI + Ollama/Qwen. CODEX = **기존 Codex CLI + OpenAI**. 모델/공급자/세션은 분리하고 원치 않는 클라우드 fallback은 금지.
3. Codex 연동 C전략: **C1=`codex exec` MVP**, C2=필요 시 App Server. 제품 실행 형태는 **R1=요청마다 실행**, 이후 필요 시 R2=상시 프로세스. 두 구분은 독립적.
4. **R1에서도 작업 간 영속 메모리/후속 개발 이어가기**를 구현한다. 원본 프로젝트의 적용 가능한 AGENTS.md 등 지침은 Worker가 원문 확인.
5. 큰 자체 코딩 Harness·Vector DB·웹 UI·멀티에이전트 플랫폼 선도입 금지. 테스트·변경 범위·독립 검증 필수.
6. Git은 **읽기 전용 조회만 자동 실행 가능**하다. 파일·인덱스·브랜치·이력·원격 상태 등을 변경하는 Git 명령(commit·checkout/switch·worktree 생성/삭제·fetch/pull/push 등)은 사람이 직접 실행한다. 이 저장소를 개발하는 Codex와 제품의 Java Controller·LOCAL/CODEX Worker 모두에 적용하며 스크립트 등으로 우회하지 않는다.
7. 기존 Codex 전역 설정/MCP/인증, 타 프로젝트 원본, 비밀정보를 허가 없이 변경·전송하지 않는다.
8. Spring Boot Non-Web은 **강한 권고지만 아직 명시 확정 아님**. 스캐폴딩 전 승인 필요. LOCAL의 Qwen 27K(`27648`) Codex CLI 실전 적합성도 미검증.
9. 미확정 선택은 공식 근거, 옵션의 장단점·구현 비용을 간결하게 설명한 뒤 사용자 인터뷰. 이미 확정한 선택을 다시 묻지 않는다.
10. 모든 대상 프로젝트에서 CODEX 사용은 허용된다. Qwen Planner 추천과 Java 정책으로 작업별 LOCAL/CODEX를 선택하고 승격하며, 클라우드 선택 자체는 재승인받지 않는다. 기존 허용 범위 밖 파일의 읽기·수정은 추가 확인 후 진행한다. 비밀정보 보호와 다른 실행 권한 제한은 유지한다.

## 작업 방식

- `IMPLEMENTATION_SPEC.md`에서 현재 **승인된 Milestone만** 구현한다. 변경 예정 파일·명령·테스트를 제시한다.
- 테스트 실패/토큰 누락/권한 위험은 실제 근거와 함께 보고한다. 검증 성공과 에이전트 종료는 별개.
- 작업 종료 시 diff, 실행한 검증, 미검증 사항, 사용자 승인 필요 사항을 출력한다.
- 단계 완료 시 다음 단계 승인을 확인한다. 모든 Phase를 한 번에 개발하지 않는다.
