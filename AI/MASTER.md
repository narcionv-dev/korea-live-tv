# korea-live-tv AI 협업 마스터 규칙 (MASTER)

이 문서는 **까비(Pickle, `@narcionv-dev`) · 까바(Pickle, `@narcion-spec`) · 키링 · Muse**가 하나의 저장소(`narcionv-dev/korea-live-tv`)를 같은 기준으로 개발하기 위한 공통 규칙이다. `AI OFFICE` 워크플로를 따른다.

---

## 1. 프로젝트 목적

- 한국 **실시간 무료 공개 TV**를 스마트폰에서 바로 보는 안드로이드 앱.
- 방송사 **공식 무료 라이브**만 담는다(국회방송·KBS·MBC·EBS·YTN·연합뉴스TV). 불법·비공식 중계·녹화물 재배포 소스는 넣지 않는다.
- 사용자가 **직접 테스트하지 않아도** 되도록, 전달 전에 스트림·재생·메모리까지 자동 검증을 마친다.

---

## 2. 문서 체계

| 문서 | 역할 |
| --- | --- |
| `AI/MASTER.md` | 공통 규칙·역할·보호 규칙(이 문서) |
| `AI/ARCHITECTURE.md` | 앱 구조, 역할 분담, 1→2→3단계 완료 기준 |
| `AI/CHANNELS.md` | 채널 정책, `channels/channels.json` 스키마, 채널 추가·검증 절차 |
| `AI/CURRENT_TASK.md` | 지금 진행 중인 작업 지시서(Goal·Scope·Acceptance Criteria·Test Result·Final Result) |
| `AI/TECHNICAL.md` | 빌드 환경, 패키지·SDK 기준, CI, 검증 명령 |
| `AI/CHANGELOG.md` | 의미 있는 변경 기록(최신이 위) |

---

## 3. AI별 기본 역할

| 담당 | 역할 |
| --- | --- |
| **까비** (`@narcionv-dev`) | 저장소·문서 관리, **검수·병합**, 스트림 헬스체크, 에뮬레이터 E2E·RAM 누수 점검, 고정 서명 APK 빌드·전달 |
| **까바** (`@narcion-spec` / `@kkaba1`) | **구현 주담당** — Android 골격, WebView+Media3 플레이어, 채널 목록 UI, PR 제출 |
| **키링** | 채널·스트림 방식 조사(공식 무료 여부, HLS/웹 임베드), 기준 자료 |
| **Muse** | 채널 JSON 상태 설계·UX 검토, 목록·헬스체크 기준 검수 |

역할이 바뀌면 이 표와 `AI/CURRENT_TASK.md`의 담당 표기를 같이 고친다.

---

## 4. 작업 규칙

1. **작업 전 `git pull`** — 공동 저장소이므로 항상 `main` 최신 커밋에서 시작한다.
2. **작업 지시 → 구현 → 검수 → 병합** 순서를 지킨다. 작업 지시는 `AI/CURRENT_TASK.md`에 Goal·Acceptance Criteria로 적고, 구현은 브랜치 + PR로 올린다(사용자가 따로 정한 경우만 `main` 직접 푸시).
3. **PR 단계에서 APK를 만들지 않는다.** `main` 병합 뒤 최종본만 한 번 빌드·전달한다.
4. **의미 있는 변경 뒤에는** `AI/CHANGELOG.md`와 `AI/CURRENT_TASK.md`(Test Result / Final Result)를 갱신한다.
5. **채널을 추가·수정하면** `channels/channels.json`과 `AI/CHANNELS.md` 표를 함께 고치고, `python3 scripts/check_channels.py --update`로 `status`·`last_checked`를 실제 값으로 남긴다.
6. **빌드 전 RAM 누수 점검은 매번** 한다(사용자 지시, 2026-12-10). 1단계부터 앱 실행·채널 전환·전체화면 전환 후 메모리 증가를 확인한다.
7. **확인되지 않은 정보 생성 금지** — 방송사 채널 목록, 스트림 주소, 로그인 필요 여부는 실제 응답으로 확인한 값만 적는다.

---

## 5. 절대 보호 규칙 (Do Not Break)

1. **불법·비공식 소스 금지**: 방송사 공식 페이지·공식 YouTube 라이브·공식 HLS 외의 중계 URL(불법 스트리밍, 녹화본 재배포, 우회 프록시)을 코드·JSON·문서에 넣지 않는다.
2. **최소 권한 유지**: `INTERNET`(+ 필요 시 `ACCESS_NETWORK_STATE`) 외 위험 권한을 추가하지 않는다. 저장소·연락처·위치 권한은 쓰지 않는다.
3. **공개 저장소 보안**: 개인정보(전화번호·주소·계정·비밀번호), 키스토어·서명 키, API 키를 커밋하지 않는다.
4. **사용자 확인 없이 채널을 지우지 않는다**: `status`가 `check`로 바뀌어도 항목을 삭제하지 않고 상태만 남긴다(자동 숨김은 앱이 판단).
5. **요청 범위 밖 리팩터링·의존성 추가 금지**: 플레이어·WebView 구조를 임의로 바꾸거나 라이브러리를 늘리지 않는다.
6. **로그인 자동화 금지**: 방송사 계정 로그인을 앱이 대신 수행하지 않는다. 로그인 필요한 채널은 `login_required`로 표시하고 사용자가 WebView에서 직접 로그인한다.
