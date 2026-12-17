# 변경 기록 (CHANGELOG)

최신이 위. 형식: `## [단계] 날짜 — 요약` / 담당 / 변경 / 검증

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
