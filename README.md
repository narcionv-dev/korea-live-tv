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
│  └─ channels.json          # 앱이 읽는 채널 목록(원본). app/src/main/assets/channels.json이 사본
├─ app/                      # 안드로이드 앱 (Compose 목록 + Media3/WebView 재생)
│  └─ src/main/{java/com/kkabi/korealivetv, res, assets/channels.json}
├─ gradle/ · gradlew         # Gradle wrapper 8.9
├─ build.gradle.kts · settings.gradle.kts · gradle.properties
├─ scripts/
│  └─ check_channels.py      # 채널 헬스체크 (hls: HTTP 200 + #EXTM3U / webview: HTTP 200~399)
└─ .github/workflows/
   └─ channel-health.yml     # 채널 헬스체크 CI (push·PR·매일 08:00 KST)
```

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
- **1단계 완료·병합(까바 구현 → 까비 검수, PR #1 / `89c9f66`)** — Gradle/Kotlin 골격(`com.kkabi.korealivetv`, `minSdk 26`·`compileSdk 35`), Compose 채널 목록(분류·상태 표시), Media3 HLS(국회방송) + WebView 재생, HLS 실패 시 `fallbackUrl` 자동 폴백, 가로 고정·전체화면 토글, 뒤로가기·해제 처리. debug APK `0.1.1` 전달.
- **2단계 완료·병합(까바 구현 → 까비 검수, PR #2 / `17251b8`)** — 원격 `channels.json`(3초 타임아웃, 실패 시 내장 사본 폴백) + 백그라운드 로딩·새로고침·기준 표시, HLS 자동 재개, WebView 파일 접근 차단, 상태 뱃지(`점검`·`🔒 로그인 후 재생`). 단위 테스트 49개 통과, lint 0 errors, debug APK `0.2.1`.
- **3단계 완료·병합(까바 구현 → 까비 검수, PR #3 / `b353480`)** — release R8 축소·리소스 축소(9.21MB → 2.47MB)·Proguard keep 규칙, 서명 우선순위(고정 키 → `-PkkabiReleaseDebugSign=true`일 때 debug 키 → 없으면 unsigned), 응답 256K자 상한·`다시 시도`·WebView 메인 프레임 오류 안내. 단위 테스트 54개·lint 0 errors·`Missing class` 0건, 권한 `INTERNET` 단독.
- **CI summary 반영** — `.github/workflows/channel-health.yml`에 요약표·`::warning::`·`health.txt/json` 아티팩트(까비 커밋 `944e5e8`).
- 남은 일: 실기기 E2E(`STATE_READY`·전체화면·10회 전환 RAM), korea-live-tv 전용 고정 서명 키 생성 여부 결정(현재 debug 키 서명 릴리스 APK만 전달 가능).

### 빌드

```bash
./gradlew testDebugUnitTest assembleDebug   # 단위 테스트 + 디버그 APK
# 산출물: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease                    # R8 축소 릴리스(키 없으면 unsigned)
./gradlew assembleRelease -PkkabiReleaseDebugSign=true   # 기기 확인용(Android Debug 키 서명)
```

고정 서명으로 빌드하려면 `ANDROID_KEYSTORE_PATH`·`ANDROID_KEYSTORE_PASSWORD`·`ANDROID_KEY_ALIAS`(·`ANDROID_KEY_PASSWORD`) 환경변수나 `-PkkabiSigning*` 프로퍼티를 준다. debug 빌드는 항상 debug 키로 서명되고, **release는 키가 없으면 unsigned**다(`-PkkabiReleaseDebugSign=true`일 때만 debug 키 — 키스토어는 커밋하지 않는다).
