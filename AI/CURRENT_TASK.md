# 현재 작업 지시서 (CURRENT_TASK)

작업 순서: **작업 지시(이 문서) → 구현(까바, 브랜치+PR) → 검수·병합(까비) → 빌드·전달(까비)**. 결과는 각 Task 아래 `Test Result` / `Final Result`에 기록한다.

---

## Task (2026-12-17, 1단계) — **Android 골격 · WebView+Media3 · 가로/전체화면 · 채널 목록** (착수 대기)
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
- [ ] `assembleDebug` 성공, 앱 실행 시 채널 8개 목록 표시(카테고리·상태 포함)
- [ ] 국회방송 선택 → `STATE_READY` 도달 → 영상 재생
- [ ] KBS1/KBS2/MBC/EBS/YTN/연합뉴스TV 선택 → WebView 페이지 로드, 재생 가능
- [ ] HLS 주소를 일부러 틀리게 했을 때 `fallbackUrl`(webcast.go.kr)로 자동 전환
- [ ] 재생 화면 가로 고정·전체화면 토글 동작, 목록 복귀 시 플레이어 해제
- [ ] 채널 10회 연속 전환 후 메모리 증가 이상 없음(점검 결과 기재)
- [ ] `AI/CURRENT_TASK.md`·`AI/CHANGELOG.md` 갱신, PR 제출(merge 안 함)

### Test Result
- 대기 (까바 구현 후 기재)

### Final Result
- 대기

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
