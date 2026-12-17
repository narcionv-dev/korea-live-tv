# 채널 정책과 목록 (CHANNELS)

`channels/channels.json` 이 **앱이 읽는 단일 원본**이다. 이 문서는 그 목록의 사람용 요약과, 채널을 추가·검증하는 절차다.
기준 **2026-12-17** · 출처: 노션 4자 합의(까비 · 까바 · 키링 · Muse)

---

## 1. 수록 정책

- **공식 무료만**: 방송사 공식 온에어 페이지, 방송사 공식 YouTube 라이브, 방송사가 공개한 HLS.
- **제외**: 불법·비공식 중계, 녹화물 재배포, 우회 프록시, 유료 결제·별도 앱 설치가 필요한 소스.
- **로그인**: 앱이 대신 로그인하지 않는다. 시청에 로그인이 필요할 수 있는 채널은 `requiresLoginHint: true` + `status: "login_required"`로 두고 잠금 표시한다.
- **삭제 금지**: 응답이 실패해도 항목을 지우지 않고 `status: "check"`로 남긴다. 목록에서 숨길지는 앱이 판단한다.

---

## 2. 현재 채널 (8개)

| id | 이름 | 분류 | mode | 주소 | fallback | status |
| --- | --- | --- | --- | --- | --- | --- |
| `natv` | 국회방송 | 국회·공공 | `hls` | `https://m.webcast.go.kr/live/natv_480p/playlist.m3u8` | `https://www.webcast.go.kr/` (webview) | `ok` |
| `kbs1` | KBS 1TV | 지상파 | `webview` | `https://onair.kbs.co.kr/index.html?sname=onair&stype=live&ch_code=11&ch_type=globalList` | `https://onair.kbs.co.kr/` | `ok` |
| `kbs2` | KBS 2TV | 지상파 | `webview` | `https://onair.kbs.co.kr/index.html?sname=onair&stype=live&ch_code=12&ch_type=globalList` | `https://onair.kbs.co.kr/` | `ok` |
| `mbc` | MBC 온에어 | 지상파 | `webview` | `https://onair.imbc.com/` | 같음 | `ok` |
| `ebs1` | EBS 1TV | 지상파 | `webview` | `https://www.ebs.co.kr/onair?channelCode=ebs1` | `https://www.ebs.co.kr/onair` | `login_required` |
| `ebs2` | EBS 2TV | 지상파 | `webview` | `https://www.ebs.co.kr/onair?channelCode=ebs2` | `https://www.ebs.co.kr/onair` | `login_required` |
| `ytn` | YTN | 뉴스 | `webview` | `https://www.youtube.com/@ytnnews24/live` | 같음 | `ok` |
| `yonhapnewstv` | 연합뉴스TV | 뉴스 | `webview` | `https://www.youtube.com/@yonhapnewstv23/live` | 같음 | `ok` |

### 확인 근거 (2026-12-17 직접 응답)

- **국회방송**: `natv_480p/playlist.m3u8` → `200`, `content-type: application/vnd.apple.mpegurl`, 본문 `#EXTM3U` + variant `/live/natv_480p/media.m3u8?sid=…`. 공식 웹 시청 페이지 `https://www.webcast.go.kr/` → `200`. (`https://m.webcast.go.kr/` 루트는 `404`라 폴백으로 쓰지 않는다.)
- **KBS**: `https://onair.kbs.co.kr/` → `200`(KBS ON AIR). 페이지 안 채널 링크가 `ch_code=11`(1TV)·`ch_code=12`(2TV) 딥링크를 쓰는 것을 확인해 그 주소로 넣었다.
- **MBC**: `https://onair.imbc.com/` → `200`(iMBC 온에어). 고정 m3u8이 없어 WebView.
- **EBS**: `onair?channelCode=ebs1`·`ebs2` → `200`. 서명 만료로 재생 실패가 있을 수 있어 `requiresLoginHint: true`.
- **YTN / 연합뉴스TV**: 공식 YouTube 라이브 → `200`. HLS 고정 주소가 없어 WebView.

키링 조사(2026-12-17) 결론: KBS·YTN·연합뉴스TV·MBC는 **고정 m3u8이 없거나 YouTube 임베드**여서 1차는 WebView 중심, **국회방송만 바로 재생되는 HLS** → `mode` 혼합안으로 확정.

---

## 3. `channels.json` 스키마

```jsonc
{
  "version": 1,
  "updated_at": "2026-12-17T19:30:00+09:00",
  "source": "노션 4자 합의 …",
  "policy": { "official_only": true, "note": "…", "status_values": { "ok": "…", "check": "…", "login_required": "…" } },
  "channels": [
    {
      "id": "natv",                  // 고유 id(영문 소문자·숫자). 앱 저장키·로그에 쓴다
      "name": "국회방송",             // 화면 표기 이름
      "category": "국회·공공",        // 목록 그룹
      "mode": "hls",                 // "hls" | "webview"
      "streamUrl": "https://…m3u8",  // 재생할 주소
      "fallbackUrl": "https://…",    // hls 실패 시 / 페이지 대체 주소
      "fallbackMode": "webview",     // fallback 재생 방식(기본 webview)
      "requiresLoginHint": false,    // 선택. 로그인 필요 가능 채널
      "status": "ok",                // "ok" | "check" | "login_required"
      "last_checked": "2026-12-17T19:20:00+09:00",
      "note": "설명"
    }
  ]
}
```

- `mode: "hls"` 채널은 `fallbackUrl`이 **필수**다(스크립트가 검사).
- `status`·`last_checked`는 손으로 고치지 않고 `python3 scripts/check_channels.py --update`로 갱신한다.

---

## 4. 채널 추가 절차

1. **공식 여부 확인** — 방송사 공식 도메인/공식 YouTube 채널인지 확인한다(비공식 중계 금지).
2. **응답 확인** — `curl -A "Mozilla/5.0 (Linux; Android 15)" -L <주소>`로 `200`, HLS면 `#EXTM3U`까지 확인한다.
3. **JSON 추가** — 위 스키마대로 항목을 넣고 `id` 중복이 없는지 확인한다.
4. **헬스체크** — `python3 scripts/check_channels.py --update` → `status`·`last_checked` 반영.
5. **문서 갱신** — 이 문서의 §2 표와 `AI/CHANGELOG.md`를 함께 고친다.
6. PR로만 반영한다(merge는 까비·주민균 몫).
