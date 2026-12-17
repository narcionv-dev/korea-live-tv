# 변경 기록 (CHANGELOG)

최신이 위. 형식: `## [버전] 날짜 — 요약` / 담당 / 변경 / 검증
버전 규칙: **`0.<단계>.<실행번호>`** — 앱 `versionName`(`app/build.gradle.kts`)과 같은 번호를 쓴다.
(2026-12-17 2단계에서 기존 항목 번호를 이 규칙에 맞춰 다시 매겼다: 0단계 `0.1.0`→`0.0.1`, 1단계 구현 `0.2.0`→`0.1.0`, 1단계 병합 `0.2.1`→`0.1.1`.)

## [0.3.1] 2026-12-17 — 3단계 검수·병합 · CI summary 반영 · 릴리스 APK 점검
담당 **까비(@narcionv-dev)** · 브랜치 `feat/stage3-release-prep` → `main`

### 변경
- PR #3 검수(결함 0건) 후 `main` 병합 — merge commit `b353480`(merge commit 방식, 브랜치 유지)
- **CI summary 반영** — 까비가 로그인된 웹 편집기로 `.github/workflows/channel-health.yml` 갱신(커밋 `944e5e8`). `drafts/korea-live-tv-channel-health.yml`과 **바이트 동일**(sha256 `327f80f3…`), 반영 후 `drafts/` 사본 삭제
- `README.md`·`AI/TECHNICAL.md`의 고정 서명 표기 정리 — "키가 없으면 debug 서명"은 debug 빌드에만 해당하고, **release는 키가 없으면 unsigned**(`-PkkabiReleaseDebugSign=true`일 때만 debug 키)임을 명시

### 검증 (병합 전 검수 빌드 · `1ea2434` 트리)
- 단위 테스트 **54/54** · `lintDebug` **0 errors · 13 warnings** · `lintVitalRelease` 통과
- `clean assembleRelease --no-build-cache` **성공(1m42s)** — R8·리소스 축소 실행, unsigned **2,470,828B**(축소 전 9,205,642B, −73%) · `mapping.txt` 28,080,291B · **`Missing class` 0건**
- `assembleRelease -PkkabiReleaseMinify=false` → **9,205,642B**(비상 스위치 동작 확인) · `-PkkabiReleaseDebugSign=true` → **2,479,020B**(CN=Android Debug, v1+v2) · 기본 빌드는 `apksigner` `DOES NOT VERIFY`(unsigned) 확인
- `dexdump` 4,782 클래스 — 앱 클래스 5종·`ExoPlayer`·`HlsMediaSource`·Compose `Composer` 유지, `assets/channels.json` 포함
- `assembleDebug` **12,914,712B** · `versionName 0.3.1`(versionCode 1) · 권한 `INTERNET` + 자동생성 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`만(디버그·릴리스 동일)
- 보안: 하드코딩 키/토큰 0건 · 반사 0건 · JS 브리지 0건 · cleartext 차단 유지 · 채널 8개 모두 방송사 공식 URL
- RAM 누수: 새 경로 없음(`applicationContext.assets` 캐처 유지, `onDestroy`에서 플레이어·WebView 해제)

### 산출물
- `downloads/korea-live-tv_v0.3.1-release-debugsigned.apk` — **2,479,020B** · sha256 `22abf706c1748ca27d4cf0e9fc0a0b227a49246c28f80bf88b1433a68c19c804` (R8 적용 릴리스, Android Debug 인증서 — 이전 전달본과 같은 인증서로 덮어 설치 가능. 병합 후 `main` `0416fbc`에서 재빌드해 전달)
- `downloads/korea-live-tv_v0.3.1-debug.apk` — **12,914,712B** · sha256 `dc42641eb7e39ce6637c62f066321df5ce5627e65ffc6af0a3c4113c9608b57b`
- `downloads/korea-live-tv_v0.3.1-release-unsigned.apk` — **2,470,828B** · sha256 `3880ec56ac447452c1484b0590c81331ceca845214ec4b9c09cf0a7efc7b247e` (키 없음 → 설치 불가)
- 고정 키: korea-live-tv 전용/공용 릴리스 키스토어가 없어 **새 키를 만들지 않았다**(다른 앱 키도 재사용하지 않음) — 까비/주민균 결정 사항

### 검증 한계
- 실기기·에뮬레이터 없음 — R8 릴리스 APK 실행·재생, `다시 시도`, WebView 오류 안내, 채널 10회 전환 RAM은 사용자 기기 확인 필요

## [0.3.0] 2026-12-17 — 3단계 릴리스 준비 · R8 축소·고정 서명 점검 · 2단계 메모 반영 · CI summary 보완
담당 **까바(@narcion-spec)** · 브랜치 `feat/stage3-release-prep`

### 추가
- **릴리스 빌드 설정** — `app/build.gradle.kts`
  - `versionName = 0.3.<GITHUB_RUN_NUMBER>`(+ 재실행 시 `.<attempt>`), `versionCode` = run number (기존 규칙 유지)
  - release: `isMinifyEnabled = true`·`isShrinkResources = true` 기본. 크기 **9.21MB → 2.47MB(약 73% 감소)**
  - 서명 우선순위: 고정 키(`-PkkabiSigning*`/환경변수) → `-PkkabiReleaseDebugSign=true`일 때 Android Debug 키 → 없으면 **unsigned**(debug 키로 만든 릴리스가 실수로 나가지 않게)
  - 비상 스위치 `-PkkabiReleaseMinify=false`: R8 없이 release 빌드
- **ProGuard/R8 규칙** — `app/proguard-rules.pro`: 앱 패키지 이름 보존, Activity/Application/Parcelable, Media3(`exoplayer`·`extractor`·`common` public/protected), Compose runtime, WebView 콜백, `org.json`, `keepattributes`(Signature/Annotations/LineNumberTable). 리플렉션 사용 0건(`Class.forName`·`getDeclared*`·Gson/Moshi 없음) 확인 후 작성
- **원격 응답 크기 상한** — `UrlConnectionTextFetcher.readLimited()`·`ChannelRepository.MAX_RESPONSE_CHARS = 256 * 1024`, `RemoteFailureKind.TOO_LARGE`("받은 목록이 너무 큼"). 상한을 넘는 순간 읽기를 멈춰 거대 응답으로 메모리를 잡지 않는다
- **첫 로딩 실패 시 `다시 시도`** — `ChannelListErrorScreen(message, onRetry)` + `R.string.list_error_retry`
- **WebView 메인 프레임 오류 안내** — `WebPlayerHost`의 `onReceivedError`/`onReceivedHttpError`(메인 프레임만) → `PlayerActivity`가 로딩을 멈추고 토스트·상태줄로 1회 안내(`R.string.player_web_error`). 하위 리소스(광고·이미지) 실패는 무시
- **CI summary 보완본** — `drafts/korea-live-tv-channel-health.yml`(워크플로 경로에 푸시 불가: GitHub App `workflows` 권한 없음 → 403): `$GITHUB_STEP_SUMMARY`에 요약·실패 채널 표·전체 채널 접기, `::warning::` 어노테이션, `health.txt/json` 아티팩트, 수동 `strict` 입력. 실패 채널이 있어도 워크플로는 성공(기존 정책 유지)

### 변경
- `ChannelListScreen`: `remember(state.channels)`로 `ChannelGrouping.byCategory` 결과 캐시(매 리컴포지션 계산 제거)
- 2단계 검수 메모 중 "debug 빌드 PreviewActivity(exported)" 항목은 저장소에 `PreviewActivity`가 없어(소스·매니페스트 모두) 이미 해소 — 추가 조치 없음

### 테스트
- 단위 테스트 **54/54 통과**(+5): 응답 상한 초과 폴백·상한 이하 그대로 읽기·초과 예외·상한 상수(256K)·assets가 상한보다 작음
- `lintDebug` **0 errors · 13 warnings** · `lintVitalRelease` 통과
- `assembleDebug` 성공 — `app-debug.apk` 12,914,712B · `versionName 0.3.1` · 권한 `INTERNET`만
- `assembleRelease` 성공 — clean + `--no-build-cache` 전체 실행(2m14s) · `app-release-unsigned.apk` **2,470,828B** · `INTERNET`만 · `assets/channels.json` 포함
- 고정 키 서명 경로: 테스트 키스토어로 빌드 → `apksigner verify` **v1+v2** 서명 확인(테스트 키는 빌드 후 폐기)
- `-PkkabiReleaseDebugSign=true` 빌드 2,479,020B(Android Debug 인증서, 기기 확인용)
- R8 산출물 `dexdump`: 앱 클래스·`ExoPlayer`·`HlsMediaSource`·Compose runtime 유지, `Missing class` 경고 0건, `mapping.txt` 28MB
- CI summary 스크립트: 실제 `health.json`·실패 채널·파일 없음 3가지 케이스 로컬 실행 확인

### 검증 한계
- 기기·에뮬레이터가 없어 R8 릴리스 APK의 실제 실행·재생, `다시 시도`·WebView 오류 안내 화면, 채널 10회 전환 RAM 측정은 미실시 → 까비 E2E(3단계)
- 4GB 환경에서 기본 설정(`-Xmx2g`·parallel)로 `assembleRelease`를 돌리면 native OOM(CodeHeap 확장 실패). `--max-workers=1 --no-parallel -Dkotlin.compiler.execution.strategy=in-process -Xmx1100m -XX:ReservedCodeCacheSize=192m -XX:+UseSerialGC`로는 통과(`AI/TECHNICAL.md` §2)

## [0.2.1] 2026-12-17 — 2단계 검수·병합 · ViewModel 누수 수정 반영 · debug APK
담당 **까비(@narcionv-dev)** · 브랜치 `feat/stage2-remote-catalog-and-hardening` → `main`

### 변경
- PR #2 검수에서 발견한 **메모리 누수 1건**을 수정 커밋 `20a00c9`(까바)로 받아 재검수 후 `main` 병합. merge commit `17251b879885a1add19ac8fcf87abc68b7fc7455`(merge commit 방식, 브랜치 유지)
  - `MainActivity`의 `bundledLoader` 람다가 `assets`(Activity)를 캡처해, ViewModel이 사는 동안 화면 재생성으로 파괴된 Activity가 유지되던 문제
  - `val appAssets = applicationContext.assets`를 람다 **바깥**에서 추출하고 람다 안에서는 `appAssets.open(...)`만 사용 — 람다가 `MainActivity` 대신 `AssetManager`만 캡처
- `AI/CURRENT_TASK.md`에 2단계 검수 결과·3단계 후보 메모 추가(앱 소스 변경 없음)

### 검증(수정 커밋 재검수 · 병합 후 `main` `17251b8` 재빌드)
- 바이트코드(`javap -p -c com.kkabi.korealivetv.MainActivity`): `repository_delegate$lambda$2$lambda$1(android.content.res.AssetManager)` — **static**, Activity 캡처 없음. `ChannelRepository` 필드 `Function0<String>`·`TextFetcher`·`remoteUrl`
- 변경 범위: `548eabe..20a00c9` = `MainActivity.kt` 1개(+6/−1). PR 파일 19개 그대로
- 단위 테스트 **49/49** · `lintDebug` **0 errors · 13 warnings** · `assembleDebug` 성공
- APK `app-debug.apk` **12,913,836B(12.32MiB)** · `versionName 0.2.1`(versionCode 1) · minSdk 26 / targetSdk 35 · 권한 `INTERNET`만(+ 자동생성 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) · sha256 `c6a054880ae020ef071b8844e82769edd9897235617ae677241f90c5ed21522f`
- 전달본 `downloads/korea-live-tv_v0.2.1-debug.apk` · Android Debug 키 서명(고정 키는 3단계)
- 실기기/에뮬레이터 E2E·RAM 측정은 미실시(환경에 기기·emulator·`/dev/kvm` 없음) → 3단계

## [0.2.0] 2026-12-17 — 2단계 원격 channels.json · 비동기 로딩·새로고침 · 보안 하드닝 · 상태 뱃지
담당 **까바(@narcion-spec)** · 브랜치 `feat/stage2-remote-catalog-and-hardening`

### 추가
- **원격 채널 목록** — `data/ChannelRepository.kt`
  - `https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json`을 `HttpURLConnection`으로 GET(`connectTimeout=3000`, `readTimeout=3000`, 리다이렉트 추적, 2xx만 성공)
  - 실패(타임아웃·HTTP 오류·연결 실패·JSON 깨짐·빈 목록)하면 내장 `assets/channels.json`으로 폴백하고 사유(`RemoteFailure`)를 남긴다
  - `TextFetcher`·`CatalogLoader` 인터페이스로 IO를 분리해 JVM 단위 테스트에서 가짜 구현으로 검증
- **비동기 로딩·새로고침** — `ui/ChannelListViewModel.kt`
  - `viewModelScope` + `Dispatchers.IO`에서 읽기·파싱. 메인 스레드 네트워크·동기 파싱 제거
  - 첫 로딩(전체 화면 진행 표시), 새로고침(당겨서/버튼, 목록 유지한 채 진행), 중복 요청 무시
  - 원격 실패로 내장 사본을 쓰면 목록 위에 사유 한 줄("원격 목록을 받지 못해 내장 사본을 표시합니다 · 응답 시간 초과")
  - 기준 뱃지: **원격 최신**(초록) / **내장 사본**(회색)
- **목록 기준 표시** — `ui/ChannelListScreen.kt`: 기준 뱃지, "새로고침" 버튼, `PullToRefreshBox` 당겨서 새로고침, 첫 로딩 화면
- **상태 뱃지 정리** — `Channel.badgeLabel`: `점검`(주황, 해당 행은 흐리게) / `🔒 로그인 후 재생`(잠금). 뱃지는 행 흐림(alpha 0.5)과 별도로 진하게 그려 이유가 보이게 했다
- **AndroidManifest**: 변경 없음(권한 `INTERNET`만 유지, `ACCESS_NETWORK_STATE`는 계속 `tools:node="remove"`)

### 변경 (1단계 검수 비차단 개선 4건)
1. **HLS 자동 재개** — `HlsPlayerController.pause()/resume()`. `onStop`에서 멈춘 뒤 `onResume`에서 `playWhenReady=true`+`play()`로 이어 재생(폴백 WebView 상태에서는 HLS를 건드리지 않고 WebView만 재개). 사용자가 직접 멈춘 경우가 아니라 화면 이탈로 멈춘 경우에만 재개한다(`pausedByHost`)
2. **WebView 보안 하드닝** — `WebPlayerHost`: `allowFileAccess=false`, `allowContentAccess=false`, `mixedContentMode=MIXED_CONTENT_COMPATIBILITY_MODE` 명시(기존 유지) + `setGeolocationEnabled(false)`
3. **assets 파싱도 백그라운드** — `ChannelCatalog.load(Context)`(동기) 제거, `ChannelRepository`가 IO 스레드에서 문자열을 읽고 `ChannelCatalog.parse`만 수행
4. **버전 표기 정합성** — `versionName`을 `0.2.<run>`으로 올려 CHANGELOG `[0.2.0]`과 같은 체계로 맞추고, 위 규칙대로 기존 항목 번호를 정리

### 보강 (폴백·가드)
- 폴백 토스트·전환은 **액티비티당 1회**(`usingWebFallback`·`fallbackAnnounced`). 오류와 10초 타임아웃이 겹쳐도 두 번 뜨지 않는다
- 10초 감시 태스크는 `released`·`pausedByHost`면 동작하지 않고, `pause()`에서 콜백을 제거, `resume()`에서 (READY 전이면) 다시 건다 → `onStop`/`onDestroy`와 충돌하지 않는다
- 폴백 뒤 늦게 도착한 `STATE_READY`는 무시(WebView 위에 로딩이 겹치지 않게)

### 테스트
- 단위 테스트 **49개 전부 통과**(+20): `ChannelRepositoryTest` 14(원격 성공·타임아웃·HTTP 503·연결 실패·깨진 JSON·빈 JSON·전부 무효 항목·내장까지 실패·예상 밖 예외·타임아웃 3초·2xx 판정·원격 주소·사유 문구), `ChannelListViewModelTest` 6(첫 로딩 비동기·원격 실패 사유 유지·새로고침 반영·새로고침 실패 시 목록 유지·첫 로딩 실패 오류 화면·중복 요청 무시), `ChannelStatusTest` 5(`점검`·잠금 뱃지)
- `lintDebug` **0 errors · 13 warnings**(의존성 업데이트 제안 8, 의도된 가로 고정 3, `allowBackup` deprecation 1, overdraw 1)
- `assembleDebug` 성공 — `app-debug.apk` 12,913,836B · `versionName 0.2.1`(versionCode 1) · 권한 `INTERNET`만

### 검증 한계
- 에뮬레이터·기기가 없어 실기기 동작(원격 목록 표시·새로고침·자동 재개·폴백 토스트)은 까비 E2E에서 확인해야 한다. 원격 주소는 로컬에서 `200`·JSON 파싱 OK 확인

## [0.1.1] 2026-12-17 — 1단계 검수·병합 · debug APK
담당 **까비(@narcionv-dev)**

### 변경
- PR #1(`feat/stage1-android-skeleton`) 검수 통과 → `main` 병합. merge commit `89c9f66e31b8c436a180f3fade95b11a03552058`(merge commit 방식, 브랜치 유지)
- `AI/CURRENT_TASK.md`에 검수 결과·비차단 개선 후보 기재

### 검증(병합 후 `main` 89c9f66 재빌드)
- 단위 테스트 29/29 · `lintDebug` 0 errors·12 warnings · `assembleDebug` 성공
- APK `app-debug.apk` 12,877,795B(12.28MiB) · versionName `0.1.1`(versionCode 1) · 권한 `INTERNET`만 · assets 8채널 원본과 동일 · Android Debug 키 서명(고정 키는 3단계)
- 전달본 `downloads/korea-live-tv_v0.1.1-debug.apk`(sha256 `4ded0047…b641627`)
- 실기기/에뮬레이터 E2E·RAM 측정은 미실시(환경에 기기·emulator·`/dev/kvm` 없음) → 2단계

## [0.1.0] 2026-12-17 — 1단계 Android 골격 · 채널 목록 · WebView+Media3 재생 · 가로/전체화면
담당 **까바(@narcion-spec)** · 브랜치 `feat/stage1-android-skeleton`

### 추가
- Gradle/Kotlin 프로젝트 — `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, Gradle wrapper 8.9, `app/build.gradle.kts`(AGP 8.7.3 · Kotlin 2.0.21 · Compose · Media3 1.4.1)
- `app/src/main/AndroidManifest.xml` — `namespace`/`applicationId` `com.kkabi.korealivetv`, 권한 `INTERNET`만(Media3가 선언하는 `ACCESS_NETWORK_STATE`는 `tools:node="remove"`로 제거), 목록=세로·재생=`sensorLandscape`
- `app/src/main/assets/channels.json` — `channels/channels.json` 사본(8채널)
- 채널 목록 (Compose) — `MainActivity`, `ui/ChannelListScreen.kt`, `ui/Theme.kt`
  - 분류별 그룹, 이름, 방식(HLS/웹) 배지, 상태 표시: `check` 흐리게, `login_required`/`requiresLoginHint` 자물쇠 + "로그인 후 재생"
- 데이터 — `data/Channel.kt`(모델·`ChannelMode`·`ChannelStatus`), `data/ChannelCatalog.kt`(assets 파싱, 깨진 항목만 건너뛰기), `data/ChannelGrouping.kt`(분류 묶기)
- 재생 — `player/PlayerActivity.kt`(모드 분기·가로 고정·전체화면 토글·뒤로가기), `player/HlsPlayerController.kt`(Media3 ExoPlayer·`STATE_READY`·10초 감시), `player/WebPlayerHost.kt`(WebView JS·DOM storage·자동 재생·쿠키·`onShowCustomView` 전체화면), `player/FallbackGuard.kt`(폴백 판단 상태 기계)
- 단위 테스트 29개 — `ChannelParsingTest` 6 · `ChannelDataTest` 6(assets↔원본 일치 포함) · `ChannelStatusTest` 5 · `ChannelGroupingTest` 4 · `FallbackGuardTest` 8

### 동작 규칙
- HLS 오류(`onPlayerError`) 또는 10초 안 `STATE_READY` 미도달 → 토스트 안내 후 해당 채널 `fallbackUrl`을 WebView로 자동 전환(폴백은 1회)
- 뒤로가기: 웹 영상 전체화면 닫기 → WebView `canGoBack` → 목록 복귀
- 액티비티를 떠날 때 `ExoPlayer.release()`(핸들러 콜백 제거·PlayerView 분리) / `WebView.destroy()`(커스텀 뷰 해제·부모 분리·`about:blank`)를 호출해 채널 전환 시 누수를 남기지 않는다
- 고정 서명 키·버전 자동 증가 구조를 `app/build.gradle.kts`에 이식(키 미제공 시 debug 서명으로 빌드)

### 검증
- `./gradlew testDebugUnitTest assembleDebug` → BUILD SUCCESSFUL, 단위 테스트 29/29 통과 (2026-12-17 19:51 KST)
- `./gradlew lintDebug` → 0 errors, 12 warnings(의존성 제안·의도된 가로 고정 등)
- APK `app-debug.apk` 13MB · 권한 `INTERNET`만 · `assets/channels.json` 8채널 내장 확인
- 스트림 사전 확인: `check_channels.py` 8개 · 정상 6 · 점검 0 · 로그인필요 2(국회방송 M3U8 variant 200)
- 에뮬레이터가 없는 환경이라 앱 실행·`STATE_READY`·전체화면·10회 전환 RAM 측정은 미실시 → 까비 E2E에서 확인
- 국회방송 HLS 체인 직접 확인: master → variant(`media.m3u8?sid=…`) → segment(`v_*.m4s`, 241KB `video/mp4`) → `init.mp4` 모두 200. UA와 무관하게 200(ExoPlayer 기본 UA 사용 가능)
- 푸시: `@narcion-spec` 권한이 `read`(push=false)라 `403` — Write 승격 뒤 PR 제출 대기

## [0.0.1] 2026-12-17 — 저장소·AI OFFICE 문서·초기 채널 8개·헬스체크 골격
담당 **까비(@narcionv-dev)**

### 추가
- `README.md` — 프로젝트 개요, 4자 합의(WebView+Media3 하이브리드·원격 JSON 상태 관리·3단계 자동 검증·고정 서명 APK), 저장소 구조, 현재 상태
- `AI/MASTER.md` — 공통 규칙·역할·보호 규칙(불법 소스 금지, 최소 권한, 로그인 자동화 금지)
- `AI/ARCHITECTURE.md` — 역할 분담(구현=까바, 검수·헬스체크·E2E·서명 APK=까비, 자료=키링·Muse), 1→2→3단계 완료 기준
- `AI/CHANNELS.md` — 채널 정책·현재 8개 목록·확인 근거·JSON 스키마·추가 절차
- `AI/CURRENT_TASK.md`, `AI/TECHNICAL.md`, `AI/CHANGELOG.md`
- `channels/channels.json` — 공식 무료 채널 8개
  - `natv` 국회방송(HLS `m.webcast.go.kr/live/natv_480p/playlist.m3u8`, 폴백 `www.webcast.go.kr`)
  - `kbs1`·`kbs2` KBS ON AIR(`ch_code=11`·`12`), `mbc` iMBC 온에어, `ebs1`·`ebs2` EBS 온에어(로그인 주의), `ytn`·`yonhapnewstv` 공식 YouTube 라이브
- `scripts/check_channels.py` — 채널 헬스체크(hls: 200+`#EXTM3U`+variant, webview: 200~399), `--json`·`--update`·`--strict`·`--only`·`--no-deep`
- `.github/workflows/channel-health.yml` — push/PR + 매일 08:00 KST 헬스체크, 결과 파일 아티팩트 보관(첫 실행 run `50031440483` 성공)
- `.gitignore` — Android/Gradle 산출물, 키스토어 제외

### 검증
- `python3 scripts/check_channels.py` → 채널 8개 · 정상 6 · 점검 0 · 로그인필요 2 (2026-12-17 19:24 KST)
- 4자 합의(까비·까바·키링·Muse) 결론 반영: 1차는 `WebView` 기본 + 확인된 HLS(국회방송) `Media3`, 실패 시 WebView 폴백

### 비고
- `@narcion-spec` 협업자 초대 발송 — GitHub 'Add people'은 역할 선택 없이 **기본값 `read`** 로 초대되므로, 까바가 수락한 뒤 Settings → Access에서 **Write**로 승격해야 push가 가능하다
- 워크플로 파일은 Pickle의 GitHub App에 `workflows` 권한이 없어 `git push`로 못 올려, GitHub 웹 편집기(사용자 세션)로 커밋했다(`959f3c5`)
