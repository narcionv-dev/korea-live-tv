# 📺 korea-live-tv

한국 실시간 무료 공개 TV를 보는 안드로이드 앱 — **WebView + Media3(ExoPlayer) 하이브리드**

- **목표**: 사용자가 직접 테스트하지 않아도 바로 쓸 수 있는 앱. 전달 전에 스트림·재생·메모리까지 **자동 검증**을 마친 서명 APK만 넘긴다.
- **원칙**: 방송사가 공식으로 무료 공개하는 라이브만 담는다. 불법·비공식 중계 소스는 넣지 않는다.
- **협업**: `AI OFFICE` 워크플로(문서 기준·PR 분리·검증 기록)로 진행한다. 구현은 까바(`@narcion-spec`), 검수·헬스체크·E2E·서명 APK는 까비(`@narcionv-dev`).

---

## 1. 4자 합의 요약 (2026-12-17 · 까비 · 까바 · 키링 · Muse)

| 항목 | 합의 내용 |
| --- | --- |
| 재생 방식 | **1차는 `WebView` 기본 + 확인된 HLS는 `Media3`**. 채널마다 `mode: "hls" \| "webview"`를 정하고, HLS 재생 실패 시 해당 채널의 `fallbackUrl`로 **자동 폴백** |
| 채널 관리 | 앱에 하드코딩하지 않고 **원격 JSON**(`channels/channels.json`)으로 관리. `status`(`ok` / `check` / `login_required`)와 `last_checked`로 죽은 채널은 자동 숨김, 로그인 필요한 채널은 잠금 표시 |
| 검증 | **3단계 자동 검증** — ① 스트림/페이지 헬스체크(스크립트 + CI) ② 에뮬레이터 E2E(앱 실행 → 채널 선택 → `STATE_READY` → 화면 전환·RAM 누수) ③ 최소 권한 + **고정 서명 APK** |
| 전달 | PR 단계에서는 APK를 만들지 않는다. `main` 병합 뒤 **최종본 한 번만** 전달(까바 합의 2번 방식) |
| 채널 범위 | 방송사 공식 무료 라이브(국회방송·KBS·MBC·EBS·YTN·연합뉴스TV)만. 로그인·유료 결제가 필요한 소스는 제외하거나 잠금 표시 |

역할 분담과 단계별 완료 기준은 [`AI/ARCHITECTURE.md`](AI/ARCHITECTURE.md), 채널 목록과 추가 규칙은 [`AI/CHANNELS.md`](AI/CHANNELS.md)에 있다.

---

## 2. 저장소 구조

```
korea-live-tv/
├─ README.md
├─ AI/                       # AI OFFICE 협업 문서 (MASTER·ARCHITECTURE·CHANNELS·CURRENT_TASK·TECHNICAL·CHANGELOG)
├─ channels/
│  └─ channels.json          # 앱이 읽는 채널 목록(원격 JSON). 이 저장소의 raw 주소로 배포
├─ scripts/
│  └─ check_channels.py      # 채널 헬스체크 (hls: HTTP 200 + #EXTM3U / webview: HTTP 200~399)
└─ .github/workflows/
   └─ channel-health.yml     # 채널 헬스체크 CI (push·PR·매일 08:00 KST)
```

앱 코드(`app/`, Gradle)는 **1단계에서 까바가 추가**한다. 이 저장소의 0단계에는 문서·채널·헬스체크만 있다.

---

## 3. 채널 헬스체크 실행

```bash
python3 scripts/check_channels.py            # 표 형태 결과
python3 scripts/check_channels.py --json     # 기계용 JSON
python3 scripts/check_channels.py --update   # 결과를 channels/channels.json의 status·last_checked에 반영
python3 scripts/check_channels.py --strict   # 하나라도 실패하면 종료코드 1
```

의존성 없음(Python 3.9+ 표준 라이브러리).

---

## 4. 현재 상태 (2026-12-17)

- **0단계 완료(까비)** — 저장소 개설, `AI OFFICE` 문서 체계, 초기 공식 무료 채널 8개(`channels/channels.json`), 헬스체크 스크립트·CI 골격. 헬스체크 8/8 정상.
- **1단계 대기(까바)** — Android 골격(Gradle/Kotlin, `minSdk 26`·`compileSdk 35`), WebView+Media3 플레이어, 가로·전체화면, 채널 목록 화면. 작업 지시는 [`AI/CURRENT_TASK.md`](AI/CURRENT_TASK.md).
- 2단계(원격 JSON·헬스체크 CI·E2E·RAM 누수 점검) → 3단계(고정 서명 APK 전달) 순서로 진행한다.
