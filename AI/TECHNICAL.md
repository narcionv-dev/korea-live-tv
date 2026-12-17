# 기술 기준 (TECHNICAL)

기준 **2026-12-17** · 3단계(릴리스 준비) 시점

---

## 1. 저장소

| 항목 | 값 |
| --- | --- |
| 저장소 | `narcionv-dev/korea-live-tv` (공개) |
| 기본 브랜치 | `main` |
| 채널 JSON 원본 | `channels/channels.json` |
| 앱이 읽는 원격 주소(2단계) | `https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json` |
| 라이선스 | 미정(필요 시 사용자 확인 후 추가) |

## 2. 앱 기준값(1단계안)

| 항목 | 값 |
| --- | --- |
| 언어·빌드 | Kotlin, Gradle Kotlin DSL, AGP 8.x |
| namespace / applicationId | `com.kkabi.korealivetv` |
| `minSdk` / `compileSdk` / `targetSdk` | 26 / 35 / 35 |
| 권한 | `INTERNET` 만 (네트워크 상태 확인이 필요하면 `ACCESS_NETWORK_STATE` 추가) |
| 플레이어 | `androidx.media3:media3-exoplayer`, `media3-ui` (HLS는 `media3-exoplayer-hls`) |
| WebView | `javaScriptEnabled`, `domStorageEnabled`, `mediaPlaybackRequiresUserGesture = false`, 쿠키 허용, `allowFileAccess = false`·`allowContentAccess = false`, `mixedContentMode = MIXED_CONTENT_COMPATIBILITY_MODE`, `WebChromeClient.onShowCustomView` 전체화면 |
| 화면 | 목록=세로, 재생=가로(센서 회전 허용)+전체화면 토글 |

### 실제 적용값 (1단계 구현)

| 항목 | 값 |
| --- | --- |
| Gradle / AGP / Kotlin | 8.9(wrapper) / 8.7.3 / 2.0.21 (+ Compose 컴파일러 플러그인 2.0.21) |
| Compose | BOM 2024.10.01, material3 |
| Media3 | 1.4.1 (`media3-exoplayer`·`media3-exoplayer-hls`·`media3-ui`) |
| 메모리 설정 | `org.gradle.jvmargs=-Xmx2g` (4GB 환경에서도 빌드되게), Kotlin 데몬 `-Xmx1g` |
| 버전 | `versionCode` = `GITHUB_RUN_NUMBER`(로컬 1), `versionName` = `0.<단계>.<run>` (3단계: `0.3.<run>`) |
| 고정 서명 | debug 빌드는 기본 debug 키 · release는 `-PkkabiSigningStoreFile`·`-PkkabiSigningStorePassword`·`-PkkabiSigningKeyAlias`(·`-PkkabiSigningKeyPassword`) 또는 같은 이름의 환경변수가 있을 때만 그 키 |
| 릴리스 축소(R8) | `isMinifyEnabled`·`isShrinkResources` **기본 켜짐** · 규칙 `app/proguard-rules.pro` · 결과 2.47MB(축소 전 9.21MB) |
| release 서명 | 고정 키 있으면 그 키 → 없으면 **unsigned**(기본) · `-PkkabiReleaseDebugSign=true`일 때만 debug 키 |
| 비상 스위치 | `-PkkabiReleaseMinify=false` — R8 없이 release 빌드 |

### 로컬 빌드·테스트

```bash
./gradlew testDebugUnitTest assembleDebug   # 단위 테스트 54개 + app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug                          # 0 errors 유지
./gradlew assembleRelease                    # R8 축소 릴리스(키 없으면 app-release-unsigned.apk)
./gradlew assembleRelease -PkkabiReleaseDebugSign=true   # 기기 설치용(Android Debug 키 서명)
./gradlew assembleRelease -PkkabiReleaseMinify=false     # R8 없이(비상용)
./gradlew assembleRelease -PkkabiSigningStoreFile=/path/key.jks -PkkabiSigningStorePassword=… \
  -PkkabiSigningKeyAlias=… -PkkabiSigningKeyPassword=…  # 고정 키 서명(최종 배포본)
```

- 4GB 램에서 `lintDebug`까지 한 번에 돌리면 Gradle 데몬이 OOM으로 죽는다(`hs_err_pid*.log`). 작업을 나눠 실행하거나 `-Dorg.gradle.jvmargs="-Xmx1300m -XX:MaxMetaspaceSize=512m"`로 낮춘다.
- **`assembleRelease`(R8 + `lintVitalRelease`)는 메모리를 더 쓴다.** 기본 `-Xmx2g`·parallel로 돌리면 native OOM(`CodeHeap::expand_by`)이 난다. 아래 조합으로 전체 clean 빌드가 통과한다(2m14s):

```bash
./gradlew --no-parallel --max-workers=1 -Dkotlin.compiler.execution.strategy=in-process \
  -Dorg.gradle.jvmargs="-Xmx1100m -XX:MaxMetaspaceSize=448m -XX:ReservedCodeCacheSize=192m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC" \
  clean :app:assembleRelease
```
- 단위 테스트는 JVM에서 돌고 `org.json`은 `testImplementation("org.json:json")`로 실제 구현을 쓴다(android.jar 스텁 회피). 비동기 로딩 테스트는 `kotlinx-coroutines-test`(`StandardTestDispatcher` + `Dispatchers.setMain`).
- `ChannelDataTest`가 `app/src/main/assets/channels.json`과 `channels/channels.json`이 **같은지** 검사한다. `check_channels.py --update`로 원본 `status`를 바꿨으면 assets 사본도 다시 복사해야 테스트가 통과한다.

## 2-1. 원격 채널 목록 (2단계)

| 항목 | 값 |
| --- | --- |
| 원격 주소 | `https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json` (`ChannelCatalog.REMOTE_URL`) |
| 타임아웃 | `connectTimeout=3000`, `readTimeout=3000` (`ChannelRepository.REMOTE_TIMEOUT_MS`, `UrlConnectionTextFetcher`) |
| 성공 판정 | HTTP 2xx + JSON 파싱 결과 `channels`가 1개 이상 |
| 폴백 | 타임아웃·HTTP 오류·연결 실패·JSON 깨짐·빈 목록·**상한 초과** → `assets/channels.json`, 사유는 `RemoteFailure`(`TIMEOUT`·`HTTP_ERROR`·`INVALID_JSON`·`EMPTY`·`NETWORK`·`TOO_LARGE`) |
| 응답 상한 | `ChannelRepository.MAX_RESPONSE_CHARS = 256 * 1024`자 — `readLimited()`가 상한을 넘는 순간 읽기를 멈춘다(`ResponseTooLargeException`). 현재 목록은 4.2KB |
| 스레드 | 읽기·파싱 모두 `Dispatchers.IO` (`ChannelListViewModel`). 메인 스레드 네트워크·동기 파싱 없음 |
| 화면 | 상단 기준 뱃지(원격 최신/내장 사본) + 실패 사유 한 줄, 새로고침(당겨서/버튼) |
| 실패 시 동작 | 내장 사본까지 비었을 때만 오류 화면(그 외에는 목록을 항상 보여 준다) |
| 권한 | `INTERNET`만 — 네트워크 상태 확인 API를 쓰지 않아 `ACCESS_NETWORK_STATE`는 계속 제거 |

## 2-2. 릴리스 빌드·서명 (3단계)

| 항목 | 값 |
| --- | --- |
| R8 | `isMinifyEnabled = true`·`isShrinkResources = true`(`app/build.gradle.kts`). 축소 전 9,205,642B → 후 **2,470,828B** |
| keep 규칙 | `app/proguard-rules.pro` — `com.kkabi.korealivetv.**`(이름 보존), Activity/Application/Parcelable, Media3(`exoplayer`·`extractor`·`common` public/protected), Compose runtime, `WebViewClient`/`WebChromeClient` 멤버, `org.json`, `keepattributes` Signature·Annotations·SourceFile·LineNumberTable |
| 리플렉션 | 앱 코드 0건(`Class.forName`·`getDeclared*`·Gson/Moshi/Java 직렬화 없음) — R8 위험 낮음 |
| 산출물 검증 | `dexdump`로 앱 클래스·`ExoPlayer`·`HlsMediaSource`·Compose `Composer` 유지 확인, `Missing class` 경고 0건, `mapping.txt` 28MB |
| 서명 검증 | `apksigner verify --print-certs` — 고정 키 빌드(v1+v2) 확인, debug 키 빌드(CN=Android Debug) 확인 |
| 릴리스 권한 | `INTERNET` + 자동생성 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`만(축소 후에도 동일) |

## 3. 헬스체크 (`scripts/check_channels.py`)

```bash
python3 scripts/check_channels.py                 # 표
python3 scripts/check_channels.py --json          # {"ok","checked_at","summary","results"}
python3 scripts/check_channels.py --update        # status·last_checked 반영
python3 scripts/check_channels.py --strict        # 실패 시 exit 1
python3 scripts/check_channels.py --only natv,ytn # 일부만
python3 scripts/check_channels.py --no-deep       # hls variant 2차 확인 생략
```

- 판정: `hls` → HTTP 200 + 본문 `#EXTM3U`(+ 마스터면 첫 variant도 200/`#EXTM3U`), `webview` → HTTP 200~399(리다이렉트 추적 후 최종).
- `requiresLoginHint: true` 채널이 응답하면 `status`를 `login_required`로 둔다(잠금 표시용).
- 실패해도 채널을 삭제하지 않고 `check`로 남긴다.

## 4. CI (`.github/workflows/channel-health.yml`)

- 트리거: `main` push, PR, 매일 08:00 KST(23:00 UTC), 수동 실행
- 하는 일: `check_channels.py`를 표·JSON으로 실행하고 `health.txt`·`health.json`을 아티팩트로 남긴다
- 실패 채널이 있어도 **워크플로는 실패시키지 않는다**(방송사 사정으로 일시 오류가 잦다). `--strict`는 수동 점검용
- 2026-12-17 첫 실행 성공: run `50031440483` (23초) — 채널 8개 · 정상 6 · 점검 0 · 로그인필요 2
- 남은 일(2단계): Actions summary 표 출력·`--update` 자동 커밋은 까바 계정에서 워크플로를 편집해 추가한다(Pickle의 GitHub App은 `workflows` 권한이 없어 워크플로 파일을 쓸 수 없다)
- **3단계 보완본 반영 완료(2026-12-17)**: `drafts/korea-live-tv-channel-health.yml`(까바) — `$GITHUB_STEP_SUMMARY` 요약표·실패 채널 표·전체 채널 접기, `::warning::` 어노테이션, `health.txt/json` 아티팩트, 수동 `strict` 입력. GitHub App에 `workflows` 권한이 없어 푸시는 403이었고, 까비가 로그인된 웹 편집기로 `.github/workflows/channel-health.yml`을 갱신(커밋 `944e5e8`, `drafts/` 사본 삭제)

## 5. 검증 기준(2단계에서 확정)

| 항목 | 기준 |
| --- | --- |
| 채널 헬스체크 | 8/8 응답, `check` 0 |
| E2E(에뮬레이터) | 국회방송 `STATE_READY` 진입, WebView 채널 로드 완료, 전체화면 토글, 목록 복귀 |
| RAM 누수 | 채널 10회 전환 후 `dumpsys meminfo` PSS 증가 **≤ 50MB**, 마지막 5회(6→10회) 구간 증가 **≤ 10MB** (3단계 제안값 — 까비 E2E 실측 후 확정) |
| APK | 고정 서명, `INTERNET` 외 위험 권한 0, 설치·실행·재생 확인 |
| 릴리스 빌드 | `assembleRelease` 성공(R8 + `lintVitalRelease`), `lintDebug` 0 errors, `Missing class` 경고 0 |
