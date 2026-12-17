# 현재 작업 지시서 (CURRENT_TASK)

작업 순서: **작업 지시(이 문서) → 구현(까바, 브랜치+PR) → 검수·병합(까비) → 빌드·전달(까비)**. 결과는 각 Task 아래 `Test Result` / `Final Result`에 기록한다.

---

## Task (2026-12-17, 1단계) — **Android 골격 · WebView+Media3 · 가로/전체화면 · 채널 목록** (구현 완료 · 검수 대기)
담당 **까바(@narcion-spec)** · 기준 `main`(0단계 커밋) · 브랜치 `feat/stage1-android-skeleton` · `main` 직접 푸시 없이 PR 제출

### Goal
`channels/channels.json`의 8개 공식 채널을 목록으로 보여 주고, 국회방송은 **Media3(HLS)** 로, 나머지는 **WebView**로 재생하는 안드로이드 앱 골격을 만든다. 재생 화면은 **가로·전체화면**을 지원하고, 채널을 바꿔도 이전 플레이어/WebView가 확실히 해제되어 **메모리 누수 0**이어야 한다.

### Scope
- Gradle/Kotlin 프로젝트: `namespace`·`applicationId` `com.kkabi.korealivetv`, `minSdk 26`, `compileSdk 35`, `targetSdk 35`
- 권한은 `INTERNET`만
- `assets/channels.json` = `channels/channels.json` 사본, 앱 시작 시 파싱
- 채널 목록: 분류별 그룹, 이름, `status` 표시(`check` 흐리게, `login_required` 잠금)
- 재생: `mode: "hls"` → Media3 `ExoPlayer`(`PlayerView`), `mode: "webview"` → WebView(JS·DOM storage·미디어 자동 재생·쿠키 허용)
- HLS 오류(`onPlayerError`)·10초 내 `STATE_READY` 미도달 → `fallbackUrl`을 WebView로 자동 오픈 + 토스트 안내
- 재생 화면 가로 고정 + 전체화면 토글, WebView 전체화면(`WebChromeClient.onShowCustomView`) 처리
- 뒤로가기: WebView `canGoBack` 우선 → 없으면 목록
- 화면 나갈 때 `release()`/`destroy()` 호출

### Acceptance Criteria
- [x] `assembleDebug` 성공 — APK `app/build/outputs/apk/debug/app-debug.apk` (앱 실행 시 8개 목록 표시는 에뮬레이터 확인 대기)
- [ ] 국회방송 선택 → `STATE_READY` 도달 → 영상 재생 — **구현 완료, 기기 확인 대기(까비 E2E)**
- [ ] KBS1/KBS2/MBC/EBS/YTN/연합뉴스TV 선택 → WebView 페이지 로드, 재생 가능 — **구현 완료, 기기 확인 대기(까비 E2E)**
- [ ] HLS 주소를 일부러 틀리게 했을 때 `fallbackUrl`(webcast.go.kr)로 자동 전환 — **로직 단위테스트 통과(`FallbackGuardTest`), 기기 확인 대기**
- [ ] 재생 화면 가로 고정·전체화면 토글 동작, 목록 복귀 시 플레이어 해제 — **구현 완료(매니페스트+코드), 기기 확인 대기**
- [ ] 채널 10회 연속 전환 후 메모리 증가 이상 없음(점검 결과 기재) — **미측정(에뮬레이터 없음). 해제 경로는 코드로 확인, 측정은 까비 E2E**
- [x] `AI/CURRENT_TASK.md`·`AI/CHANGELOG.md` 갱신, 커밋 완료 — **푸시/PR은 403 대기**(아래 Final Result)

### 구현 요약 (까바, 2026-12-17)

| 항목 | 결정 |
| --- | --- |
| 목록 화면 | Jetpack Compose (`ChannelListScreen`) — 분류 헤더 + 채널 행, `check` 흐리게(alpha 0.45), `login_required`·`requiresLoginHint` 자물쇠 + "로그인 후 재생" |
| 재생 화면 | `PlayerActivity` (View 기반) — `PlayerView`(HLS) / `WebView`를 같은 `playerContent`에 넣는다. 가로 고정은 매니페스트 `sensorLandscape` + 코드 `requestedOrientation` |
| 폴백 판단 | `FallbackGuard`(순수 상태 기계) — `onPlayerError` 1회, 10초 내 `STATE_READY` 미도달 1회. 중복 폴백 금지. JVM 단위테스트 대상 |
| 폴백 실행 | `HlsPlayerController`가 `onPlayerError`에서 **다음 메인 루프**에 콜백(Media3 콜백 안에서 `release()` 금지) → `PlayerActivity`가 토스트 + `fallbackUrl` WebView 로드 |
| 채널 전환 | 채널 1개 = `PlayerActivity` 1개. 목록 복귀·다른 채널 선택 모두 `onDestroy`를 거쳐 `ExoPlayer.release()`·`WebView.destroy()` 호출 |
| 뒤로가기 | `web.hideCustomView()`(웹 영상 전체화면) → `web.canGoBack()` → `finish()` 순서 (`OnBackPressedDispatcher`) |
| 권한 | `INTERNET`만. Media3가 선언하는 `ACCESS_NETWORK_STATE`는 `tools:node="remove"`로 제거 |
| 서명·버전 | 기존 앱 규칙(고정 키스토어는 `-PkkabiSigning*`/환경변수, `versionCode`=CI 실행번호) 이식 — 키가 없으면 debug 서명으로 빌드 |

파일: `settings.gradle.kts`·`build.gradle.kts`·`gradle.properties`·`gradlew`(wrapper 8.9) / `app/build.gradle.kts`·`app/proguard-rules.pro` / `app/src/main/AndroidManifest.xml` / `app/src/main/assets/channels.json` / `app/src/main/res/{values,themes+strings,layout/activity_player,drawable/ic_launcher_tv}` / `app/src/main/java/com/kkabi/korealivetv/{MainActivity,data/Channel,data/ChannelCatalog,data/ChannelGrouping,player/PlayerActivity,player/HlsPlayerController,player/WebPlayerHost,player/FallbackGuard,ui/ChannelListScreen,ui/Theme}.kt` / `app/src/test/java/com/kkabi/korealivetv/{ChannelDataTest,ChannelParsingTest,ChannelGroupingTest,ChannelStatusTest,FallbackGuardTest}.kt`

### Test Result (2026-12-17 19:51 KST · 로컬 빌드)

환경: Temurin JDK 17.0.21 · Gradle 8.9(wrapper) · AGP 8.7.3 · Kotlin 2.0.21 · Android SDK 35 / build-tools 35.0.0 · 램 4GB(데몬 `-Xmx2g`)

- `./gradlew testDebugUnitTest assembleDebug` → **BUILD SUCCESSFUL** (약 37~55초), Kotlin 경고 0
- 단위 테스트 **29개 전부 통과**
  - `ChannelParsingTest` 6 (필수 필드, id/주소 누락 항목 건너뛰기, 알 수 없는 `mode`·`status`, 빈 배열)
  - `ChannelDataTest` 6 (실제 assets 8채널·분류 순서, 국회방송 HLS·폴백, HLS fallback 필수, https만, EBS 로그인 표시, **assets ↔ channels 사본 일치**)
  - `ChannelStatusTest` 5 (`check` 흐리게 / `login_required` 잠금 / 힌트만 있어도 잠금 / 빈 fallbackUrl)
  - `ChannelGroupingTest` 4 (JSON 순서 유지, 떨어진 같은 분류 합치기, 빈 분류 → 기타)
  - `FallbackGuardTest` 8 (오류·10초 타임아웃 폴백, READY 후 타임아웃 무시, 재생 중 오류 폴백, 폴백 1회)
- `./gradlew lintDebug` → **0 errors, 12 warnings** (의존성 업데이트 제안 7, 가로 고정 의도된 경고 2+1, overdraw 1, allowBackup deprecation 1)
- APK 확인: `app/build/outputs/apk/debug/app-debug.apk` 13MB · `com.kkabi.korealivetv` · versionName `0.1.1` · `minSdk 26` / `targetSdk 35` · 권한 **`INTERNET`만**(+ androidx 자동 생성 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) · `assets/channels.json` 8채널 내장 확인
- 스트림 사전 확인(참고): `python3 scripts/check_channels.py` → 8개 · 정상 6 · 점검 0 · 로그인필요 2, 국회방송 `200 · M3U8 · variant 200`
- 국회방송 HLS 체인 직접 확인: master `200` → variant `media.m3u8?sid=…` `200` → segment `v_553518.m4s` `200`(241KB · `video/mp4`) → init `init.mp4` `200`. User-Agent(없음/ExoPlayer/브라우저)와 관계없이 `200`이라 ExoPlayer 기본 UA로도 재생 가능(`STATE_READY` 진입)할 것으로 판단
- **미실시(환경 한계)**: 에뮬레이터·시스템 이미지가 없어 앱 실행 화면, 국회방송 `STATE_READY`, WebView 페이지 로드, 전체화면 토글, 채널 10회 전환 `dumpsys meminfo` 측정은 하지 못했다. → 까비 E2E(2단계)에서 확인 필요
- 메모리 누수 코드 점검: ExoPlayer는 `onDestroy`에서 `release()`(+핸들러 콜백 제거, PlayerView 분리), WebView는 `destroy()`(커스텀 뷰 해제 → 부모 분리 → `about:blank` → `destroy()`), 정적 참조 없음, 채널 전환은 액티비티 재생성이므로 이전 인스턴스가 모두 정리된다.

### Final Result
- 구현·자체 검증 완료. 브랜치 `feat/stage1-android-skeleton`에 커밋 완료(36 files, +2496/−28).
- **푸시 차단(예상된 상태)**: `git push -u origin feat/stage1-android-skeleton` → `403` / `remote: Permission to narcionv-dev/korea-live-tv.git denied to narcion-spec`. 연결 계정 권한: `pull: true, push: false`(읽기 전용). 즉 `@narcion-spec` 초대가 아직 수락되지 않았거나 수락됐어도 `read` 역할이다.
- 필요: 까비가 `@narcion-spec`의 저장소 Access를 **Write**로 승격(초대 수락 선행). 그 뒤 같은 명령으로 푸시하고 `main` 대상 PR을 올리면 된다.
- 전달용 백업: `handoffs/📺-korea-live-tv-1단계-android-골격-구현/stage1-android-skeleton.bundle`(커밋 전체)·`0001-1-Android-WebView-Media3.patch`(binary 포함).

---

## Task (2026-12-17, 0단계) — **저장소 개설·AI OFFICE 문서·채널 목록·헬스체크** (완료)
담당 **까비(@narcionv-dev)** · `main`

### Goal
`AI OFFICE` 워크플로로 1단계 개발을 바로 시작할 수 있는 바닥을 만든다 — 저장소, 협업 문서, 초기 공식 무료 채널 JSON, 헬스체크 스크립트·CI.

### Data / Change
- 저장소 `narcionv-dev/korea-live-tv` 공개 개설, 설명 "한국 실시간 무료 공개 TV 안드로이드 앱 (WebView + Media3 하이브리드)"
- `@narcion-spec`(까바) 협업자 초대
- `README.md`, `AI/MASTER.md`·`ARCHITECTURE.md`·`CHANNELS.md`·`CURRENT_TASK.md`·`TECHNICAL.md`·`CHANGELOG.md`
- `channels/channels.json` — 공식 무료 채널 **8개**(국회방송 HLS + KBS1·KBS2·MBC·EBS1·EBS2·YTN·연합뉴스TV WebView)
- `scripts/check_channels.py` — hls: HTTP 200 + `#EXTM3U`(+variant 2차), webview: HTTP 200~399, `--json`/`--update`/`--strict`
- `.github/workflows/channel-health.yml` — push/PR + 매일 08:00 KST 헬스체크

### Acceptance Criteria
- [x] 저장소·문서·채널 JSON·헬스체크 스크립트 커밋(`main`)
- [x] 채널 JSON 스키마 필수 필드(`id`·`name`·`category`·`mode`·`streamUrl`·`fallbackUrl`·`status`·`last_checked`) 충족
- [x] 불법·비공식 소스 0건, 방송사 공식 주소만
- [x] `python3 scripts/check_channels.py` 1회 실행 결과 기록
- [x] `@narcion-spec` 초대 발송

### Test Result (2026-12-17 19:24 KST, 로컬 Python 3.12.16)
- `python3 scripts/check_channels.py` → **채널 8개 · 정상 6 · 점검 0 · 로그인필요 2**
  - ✅ 국회방송 `hls` — 200 · M3U8 · variant 200
  - ✅ KBS 1TV / KBS 2TV / MBC 온에어 / YTN / 연합뉴스TV — 200 · 페이지 응답
  - 🔒 EBS 1TV / EBS 2TV — 200 · 페이지 응답(로그인·서명 주의 채널)
- `--json` 출력 형식 확인, `--update`로 `channels.json`의 `status`·`last_checked` 반영 확인
- 새 클론(`git clone --depth 1`)에서 스크립트 재실행 → 동일 결과. 원격 JSON 주소 `https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json` → `200`
- CI 첫 실행 성공: Actions run `50031440483`(`channel-health`, 23초) — 러너에서 `8개 · 정상 6 · 점검 0 · 로그인필요 2` 동일

### Final Result
- 0단계 완료. `main` `ccc494a`(문서·채널·스크립트) + `959f3c5`(워크플로). 1단계는 까바 착수 대기.

### 미해결 (까비 확인 필요)
- `@narcion-spec` 초대가 GitHub 기본값인 **`read`** 로 발송됐다. 까바가 **수락한 뒤** 저장소 `Settings → Access`에서 역할을 **Write**로 올려야 `main` 직접 푸시·브랜치 푸시가 가능하다(까비가 처리).
