# 기술 기준 (TECHNICAL)

기준 **2026-12-17** · 0단계(문서·채널·헬스체크) 시점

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
| WebView | `javaScriptEnabled`, `domStorageEnabled`, `mediaPlaybackRequiresUserGesture = false`, 쿠키 허용, `WebChromeClient.onShowCustomView` 전체화면 |
| 화면 | 목록=세로, 재생=가로(센서 회전 허용)+전체화면 토글 |

### 실제 적용값 (1단계 구현)

| 항목 | 값 |
| --- | --- |
| Gradle / AGP / Kotlin | 8.9(wrapper) / 8.7.3 / 2.0.21 (+ Compose 컴파일러 플러그인 2.0.21) |
| Compose | BOM 2024.10.01, material3 |
| Media3 | 1.4.1 (`media3-exoplayer`·`media3-exoplayer-hls`·`media3-ui`) |
| 메모리 설정 | `org.gradle.jvmargs=-Xmx2g` (4GB 환경에서도 빌드되게), Kotlin 데몬 `-Xmx1g` |
| 버전 | `versionCode` = `GITHUB_RUN_NUMBER`(로컬 1), `versionName` = `0.1.<run>` |
| 고정 서명 | `-PkkabiSigningStoreFile`·`-PkkabiSigningStorePassword`·`-PkkabiSigningKeyAlias`(·`-PkkabiSigningKeyPassword`) 또는 같은 이름의 환경변수, 없으면 debug 서명 |

### 로컬 빌드·테스트

```bash
./gradlew testDebugUnitTest assembleDebug   # 단위 테스트 29개 + app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug                          # 0 errors 유지
```

- 단위 테스트는 JVM에서 돌고 `org.json`은 `testImplementation("org.json:json")`로 실제 구현을 쓴다(android.jar 스텁 회피).
- `ChannelDataTest`가 `app/src/main/assets/channels.json`과 `channels/channels.json`이 **같은지** 검사한다. `check_channels.py --update`로 원본 `status`를 바꿨으면 assets 사본도 다시 복사해야 테스트가 통과한다.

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

## 5. 검증 기준(2단계에서 확정)

| 항목 | 기준 |
| --- | --- |
| 채널 헬스체크 | 8/8 응답, `check` 0 |
| E2E(에뮬레이터) | 국회방송 `STATE_READY` 진입, WebView 채널 로드 완료, 전체화면 토글, 목록 복귀 |
| RAM 누수 | 채널 10회 전환 후 `dumpsys meminfo` PSS 증가 임계 이하(2단계에서 수치 확정) |
| APK | 고정 서명, `INTERNET` 외 위험 권한 0, 설치·실행·재생 확인 |
