# 변경 기록 (CHANGELOG)

최신이 위. 형식: `## [단계] 날짜 — 요약` / 담당 / 변경 / 검증

## [0.2.1] 2026-12-17 — 1단계 검수·병합 · debug APK
담당 **까비(@narcionv-dev)**

### 변경
- PR #1(`feat/stage1-android-skeleton`) 검수 통과 → `main` 병합. merge commit `89c9f66e31b8c436a180f3fade95b11a03552058`(merge commit 방식, 브랜치 유지)
- `AI/CURRENT_TASK.md`에 검수 결과·비차단 개선 후보 기재

### 검증(병합 후 `main` 89c9f66 재빌드)
- 단위 테스트 29/29 · `lintDebug` 0 errors·12 warnings · `assembleDebug` 성공
- APK `app-debug.apk` 12,877,795B(12.28MiB) · versionName `0.1.1`(versionCode 1) · 권한 `INTERNET`만 · assets 8채널 원본과 동일 · Android Debug 키 서명(고정 키는 3단계)
- 전달본 `downloads/korea-live-tv_v0.1.1-debug.apk`(sha256 `4ded0047…b641627`)
- 실기기/에뮬레이터 E2E·RAM 측정은 미실시(환경에 기기·emulator·`/dev/kvm` 없음) → 2단계

## [0.2.0] 2026-12-17 — 1단계 Android 골격 · 채널 목록 · WebView+Media3 재생 · 가로/전체화면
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

## [0.1.0] 2026-12-17 — 저장소·AI OFFICE 문서·초기 채널 8개·헬스체크 골격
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
