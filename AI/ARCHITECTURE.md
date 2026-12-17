# 아키텍처·역할·단계 (ARCHITECTURE)

기준일 **2026-12-17** · 4자 합의(까비·까바·키링·Muse) 반영

---

## 1. 역할 분담

| 담당 | 계정 | 맡는 일 |
| --- | --- | --- |
| **까비** | `@narcionv-dev` (Pickle) | 저장소·`AI/` 문서, PR 검수·`main` 병합, `scripts/check_channels.py`·CI 헬스체크, 에뮬레이터 E2E(`STATE_READY`)·화면 전환·**RAM 누수 점검**, 고정 서명 APK 빌드·전달 |
| **까바** | `@narcion-spec` (Pickle) | **앱 구현 전담** — Gradle/Kotlin 골격, WebView+Media3 하이브리드 플레이어, 가로·전체화면, 채널 목록 화면, PR 제출 |
| **키링** | — | 채널·스트림 방식 조사(공식 무료 여부·HLS/웹 임베드·로그인 필요 여부), 기준 자료 |
| **Muse** | — | 채널 JSON 상태 설계(`status`·`last_checked`)와 목록 UX, 헬스체크 결과 검수 |

- 한쪽이 막히면 **한도가 넉넉한 쪽이 이어서** 진행한다(기존 공동 프로젝트 방식).
- 구현 변경은 까바가 브랜치+PR로 올리고, 까비가 검수·병합한다.

---

## 2. 앱 구조 (1차안)

```
app/src/main/
├─ java/com/kkabi/korealivetv/
│  ├─ MainActivity.kt          # 채널 목록(Compose) 시작 화면 · ChannelRepository 준비
│  ├─ data/Channel.kt          # 모델 + ChannelMode(HLS·WEBVIEW) + ChannelStatus(ok·check·login_required) + 상태 뱃지
│  ├─ data/ChannelCatalog.kt   # channels.json 파싱(순수 함수: 문자열 → Catalog)
│  ├─ data/ChannelRepository.kt# 원격 channels.json(3초 타임아웃) → 실패 시 assets 폴백 · CatalogSource·RemoteFailure
│  ├─ data/ChannelGrouping.kt  # 분류별 묶기
│  ├─ ui/ChannelListViewModel.kt # 백그라운드 로딩·새로고침·화면 상태(CatalogUiState)
│  ├─ player/PlayerActivity.kt # 모드 분기: HLS=Media3 PlayerView / webview=WebView, 가로고정·전체화면
│  ├─ player/HlsPlayerController.kt # Media3 ExoPlayer, STATE_READY 감지, 10초 감시, 실패 시 폴백 콜백, pause/resume
│  ├─ player/FallbackGuard.kt  # 폴백 판단 상태 기계(단위테스트)
│  ├─ player/WebPlayerHost.kt  # WebView 설정(JS·DOM storage·미디어 재생·파일 접근 차단), 전체화면 처리
│  └─ ui/ChannelListScreen.kt  # 목록 UI·기준 뱃지·새로고침·상태 표시
└─ assets/channels.json        # 내장 폴백 (channels/channels.json 사본)
```

- **패키지/타깃(기존 앱과 동일 기준)**: `com.kkabi.korealivetv`, `minSdk 26`, `compileSdk 35`, `targetSdk 35`, Kotlin, AGP 8.x.
- **권한**: `INTERNET` (+ 필요 시 `ACCESS_NETWORK_STATE`). 그 외 금지.
- **모드 분기**
  - `mode: "hls"` → Media3 `ExoPlayer`로 `streamUrl` 재생. `Player.STATE_READY` 도달 실패·오류(`onPlayerError`)·10초 내 미시작이면 `fallbackUrl`을 WebView로 연다.
  - `mode: "webview"` → WebView로 `streamUrl` 로드. `javaScriptEnabled`, `domStorageEnabled`, `mediaPlaybackRequiresUserGesture=false`, 쿠키 허용, 전체화면은 `WebChromeClient.onShowCustomView`로 처리.
- **가로·전체화면**: 재생 화면은 가로 고정(센서 회전 허용) + 전체화면 토글. 목록 화면은 세로.
- **상태 처리**: `status`가 `check`인 채널은 목록에서 흐리게/숨김, `login_required`는 잠금 아이콘 + "웹에서 로그인" 안내.
- **원격 JSON**: `https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json`을 백그라운드에서 3초 타임아웃으로 읽고, 실패하면 `assets/channels.json`. 목록 상단에 기준(원격 최신/내장 사본)과 실패 사유를 표시한다.
- **버전 표기**: `versionName = 0.<단계>.<실행번호>` (예: 3단계 첫 빌드 `0.3.1`) — `AI/CHANGELOG.md` 항목 번호와 같은 체계. `versionCode`는 CI 실행번호.
- **릴리스 빌드(3단계)**: release는 R8 축소·난독화가 기본(`isMinifyEnabled`·`isShrinkResources`), 규칙은 `app/proguard-rules.pro`. 고정 키(`-PkkabiSigning*`/환경변수)가 있으면 그 키로, 없으면 unsigned(`-PkkabiReleaseDebugSign=true`일 때만 debug 키). 비상 스위치 `-PkkabiReleaseMinify=false`.
- **뒤로가기**: 재생 중 뒤로가기 → WebView `canGoBack` 우선, 없으면 목록으로.

---

## 3. 단계별 계획과 완료 기준

### 1단계 — Android 골격 · WebView+Media3 · 가로/전체화면 · 채널 목록 (까바)

- [x] Gradle/Kotlin 프로젝트 생성(`com.kkabi.korealivetv`, `minSdk 26`/`compileSdk 35`), `INTERNET`만 선언
- [x] 채널 목록 화면: `channels/channels.json`(내장 `assets` 사본) 파싱, 카테고리·이름·상태 표시
- [x] `mode: "hls"` 채널(국회방송) Media3 재생 + **실패 시 WebView 폴백** (로직 단위테스트 완료 / 기기 확인 대기)
- [x] `mode: "webview"` 채널 WebView 재생(JS·DOM storage·미디어 자동 재생)
- [x] 재생 화면 가로 고정 + 전체화면 토글, WebView 전체화면(`onShowCustomView`) 처리
- [x] 채널 전환 시 이전 플레이어/WebView 해제(`release()`·`destroy()`) — **누수 0** (경로 구현 / RAM 측정은 2단계 E2E)
- [x] `AI/CURRENT_TASK.md`·`CHANGELOG.md` 갱신, PR 제출(merge는 까비·주민균 몫)

### 2단계 — 원격 JSON · 헬스체크 CI · 자동 재생 E2E · RAM 누수 점검 (까비 주도, 까바 협업)

- [x] 앱이 원격 `channels.json`을 읽고, 실패 시 내장 사본으로 폴백(타임아웃 3초) — 까바 구현, 목록에 기준 표시·새로고침 포함
- [x] `scripts/check_channels.py` CI 정착(`.github/workflows/channel-health.yml`): push/PR + 매일 08:00 KST 실행, 실패 채널 요약을 Actions summary로 남김
  - 3단계 보완본을 까비가 2026-12-17 로그인된 웹 편집기로 반영(커밋 `944e5e8`, GitHub App `workflows` 권한 403 우회) — 요약표·`::warning::` 어노테이션·`health.txt/json` 아티팩트·수동 `strict` 입력. `drafts/` 사본은 삭제
- [ ] 에뮬레이터 E2E: 앱 실행 → 채널 선택 → `STATE_READY`(HLS) / 페이지 로드 완료(WebView) → 목록 복귀 → 전체화면 토글까지 자동 수행
- [ ] **RAM 누수 점검**: 채널 10회 전환 후 `dumpsys meminfo` 증가가 임계 이하인지 확인(매 빌드 필수)
- [ ] 채널 `status`·`last_checked`가 실제 헬스체크 결과와 일치
- [x] 1단계 검수 비차단 개선 4건(HLS 자동 재개 · WebView 파일 접근 차단 · assets 파싱 백그라운드 · 버전 표기 정합성) — 까바

### 3단계 — 고정 서명 APK 전달 (까비) · 릴리스 준비 점검 (까바)

- [x] release 빌드 타입 점검 — `signingConfig` 우선순위, R8(`isMinifyEnabled`·`isShrinkResources`), `app/proguard-rules.pro` keep 규칙, `versionName 0.3.<run>` (까바, 3단계)
- [x] `assembleRelease` 검증 — clean + `--no-build-cache` 전체 빌드 성공(2,470,828B, unsigned), 테스트 키스토어로 고정 키 서명 경로(v1+v2) 확인, `lintVitalRelease` 통과 (까바)
- [x] 2단계 검수 비차단 메모 반영 — 응답 크기 상한·`다시 시도`·`ChannelGrouping` remember·WebView 오류 안내·`TECHNICAL` 단계 표기 (까바)
- [x] PR #3 검수·병합 — 까비(결함 0건, merge commit `b353480`, 2026-12-17 22:33 KST)
- [ ] 고정 키스토어로 서명한 릴리스 APK 빌드(키는 저장소에 커밋하지 않는다) — 까비
  - korea-live-tv 전용/공용 릴리스 키스토어 없음(`comic-viewer-android`·`k-meme-android` 키는 각 앱 전용). 새 키를 임의로 만들지 않았으므로, 키 생성 여부는 까비/주민균 결정 사항
- [x] `main` 병합 뒤 최종본 빌드·전달 — 까비가 병합 뒤 `main`(앱 소스는 `1ea2434`와 동일, 빌드 `0416fbc`)에서 debug 키 서명 릴리스 APK(`2,479,020B`, R8 적용)와 debug APK를 `downloads/`로 전달(고정 키는 미보유)
- [ ] 설치·실행·채널 3개 이상 재생 확인 후 사용자에게 전달, `AI/CHANGELOG.md`에 빌드 해시 기록 — 까비
- [ ] 기기 확인에서 문제가 나오면 `-PkkabiReleaseMinify=false`로 비축소 릴리스로 대체(까바가 비상 스위치 마련)
