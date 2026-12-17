#!/usr/bin/env python3
"""korea-live-tv 채널 헬스체크.

channels/channels.json 을 읽어 실제 응답으로 채널 상태를 확인한다.

  hls      : HTTP 200 + 본문이 #EXTM3U 로 시작 (마스터 플레이리스트면 첫 variant까지 확인)
  webview  : HTTP 200~399 (리다이렉트 추적 후 최종 응답)

사용:
  python3 scripts/check_channels.py                 # 표 형태
  python3 scripts/check_channels.py --json          # JSON 출력
  python3 scripts/check_channels.py --update        # 결과를 channels.json(status·last_checked)에 반영
  python3 scripts/check_channels.py --strict        # 실패가 하나라도 있으면 종료코드 1
  python3 scripts/check_channels.py --only natv,ytn # 특정 id만

의존성: Python 3.9+ 표준 라이브러리만 사용.
"""

from __future__ import annotations

import argparse
import json
import sys
import unicodedata
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CHANNELS_PATH = ROOT / "channels" / "channels.json"

KST = timezone(timedelta(hours=9))
UA = (
    "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
)

REQUIRED_FIELDS = ("id", "name", "mode", "streamUrl", "status", "last_checked")
VALID_MODES = ("hls", "webview")
VALID_STATUS = ("ok", "check", "login_required")

OK, CHECK, LOGIN_REQUIRED = "ok", "check", "login_required"


def now_kst() -> datetime:
    return datetime.now(KST).replace(microsecond=0)


def fetch(url: str, timeout: float) -> tuple[int | None, str, str]:
    """(상태코드, 본문 앞부분, 오류 메시지)를 돌려준다. 상태코드 None은 연결 실패."""
    req = urllib.request.Request(
        url,
        headers={
            "User-Agent": UA,
            "Accept": "*/*",
            "Accept-Language": "ko-KR,ko;q=0.9",
        },
    )
    try:
        with urllib.request.urlopen(req, timeout=timeout) as res:
            body = res.read(4096).decode("utf-8", errors="replace")
            return res.status, body, ""
    except urllib.error.HTTPError as e:
        try:
            body = e.read(1024).decode("utf-8", errors="replace")
        except Exception:  # noqa: BLE001 - 오류 본문은 참고용
            body = ""
        return e.code, body, f"HTTP {e.code} {e.reason}"
    except urllib.error.URLError as e:
        return None, "", f"연결 실패: {e.reason}"
    except Exception as e:  # noqa: BLE001 - 타임아웃·SSL 등
        return None, "", f"{type(e).__name__}: {e}"


def first_variant_url(body: str, base: str) -> str:
    """마스터 플레이리스트에서 첫 variant 주소를 절대 URL로 만든다. 없으면 빈 문자열."""
    lines = [ln.strip() for ln in body.splitlines()]
    for i, line in enumerate(lines):
        if line.startswith("#EXT-X-STREAM-INF"):
            for nxt in lines[i + 1:]:
                if nxt and not nxt.startswith("#"):
                    return urllib.parse.urljoin(base, nxt)
    return ""


def check_channel(ch: dict, timeout: float, deep: bool) -> dict:
    mode = ch["mode"]
    url = ch["streamUrl"]
    code, body, err = fetch(url, timeout)
    detail = ""
    ok = False

    if mode == "hls":
        if code == 200 and body.lstrip().startswith("#EXTM3U"):
            ok = True
            detail = "200 · M3U8"
            if deep:
                variant = first_variant_url(body, url)
                if variant:
                    vcode, vbody, verr = fetch(variant, timeout)
                    if vcode == 200 and vbody.lstrip().startswith("#EXTM3U"):
                        detail += " · variant 200"
                    else:
                        ok = False
                        detail = f"variant 실패 {vcode or verr}"
        elif code is None:
            detail = err
        else:
            detail = f"HTTP {code} · #EXTM3U 없음" if code == 200 else f"HTTP {code}"
    else:  # webview
        if code is not None and 200 <= code <= 399:
            ok = True
            detail = f"{code} · 페이지 응답"
        elif code is None:
            detail = err
        else:
            detail = f"HTTP {code}"

    if not ok:
        status = CHECK
    elif ch.get("requiresLoginHint"):
        status = LOGIN_REQUIRED
    else:
        status = OK

    return {
        "id": ch["id"],
        "name": ch["name"],
        "mode": mode,
        "url": url,
        "http": code,
        "reachable": ok,
        "status": status,
        "detail": detail,
    }


def load_channels(path: Path) -> dict:
    if not path.exists():
        raise SystemExit(f"채널 파일이 없습니다: {path}")
    data = json.loads(path.read_text(encoding="utf-8"))
    channels = data.get("channels")
    if not isinstance(channels, list) or not channels:
        raise SystemExit("channels 배열이 비었습니다.")
    problems = []
    for ch in channels:
        missing = [f for f in REQUIRED_FIELDS if f not in ch]
        if missing:
            problems.append(f"{ch.get('id', '?')}: 필수 필드 누락 {missing}")
        if ch.get("mode") not in VALID_MODES:
            problems.append(f"{ch.get('id', '?')}: mode={ch.get('mode')!r} (hls|webview)")
        if ch.get("status") not in VALID_STATUS:
            problems.append(f"{ch.get('id', '?')}: status={ch.get('status')!r}")
        if ch.get("mode") == "hls" and "fallbackUrl" not in ch:
            problems.append(f"{ch.get('id', '?')}: hls 채널은 fallbackUrl 필요")
    if problems:
        raise SystemExit("채널 파일 검사 실패:\n- " + "\n- ".join(problems))
    return data


def display_width(text: str) -> int:
    """한글·한자 등 동아시아 넓은 문자를 2칸으로 센다."""
    return sum(2 if unicodedata.east_asian_width(c) in ("W", "F") else 1 for c in text)


def pad(text: str, width: int) -> str:
    return text + " " * max(0, width - display_width(text))


def print_table(results: list[dict], checked_at: datetime) -> None:
    icon = {OK: "✅", CHECK: "⚠️ ", LOGIN_REQUIRED: "🔒"}
    width = max(display_width(r["name"]) for r in results)
    print(f"채널 헬스체크 · {checked_at.isoformat()} · {len(results)}개")
    print("-" * 78)
    for r in results:
        print(f"{icon[r['status']]} {pad(r['name'], width)}  {r['mode']:<7} {r['detail']}")
    counts = {s: sum(1 for r in results if r["status"] == s) for s in VALID_STATUS}
    print("-" * 78)
    print(
        f"정상 {counts[OK]} · 점검 {counts[CHECK]} · 로그인필요 {counts[LOGIN_REQUIRED]}"
        "   (✅ ok  ⚠️ check  🔒 login_required)"
    )


def main() -> int:
    ap = argparse.ArgumentParser(description="korea-live-tv 채널 헬스체크")
    ap.add_argument("--json", action="store_true", help="JSON으로 출력")
    ap.add_argument("--update", action="store_true", help="결과를 channels.json에 반영")
    ap.add_argument("--strict", action="store_true", help="실패 시 종료코드 1")
    ap.add_argument("--timeout", type=float, default=15.0, help="요청 타임아웃(초, 기본 15)")
    ap.add_argument("--only", default="", help="쉼표로 구분한 id만 검사")
    ap.add_argument("--no-deep", action="store_true", help="hls variant 2차 확인 생략")
    args = ap.parse_args()

    data = load_channels(CHANNELS_PATH)
    channels = data["channels"]
    only = {s.strip() for s in args.only.split(",") if s.strip()}
    if only:
        channels = [c for c in channels if c["id"] in only]
        if not channels:
            raise SystemExit(f"해당 id의 채널이 없습니다: {sorted(only)}")

    checked_at = now_kst()
    results = [check_channel(ch, args.timeout, not args.no_deep) for ch in channels]

    if args.update:
        by_id = {r["id"]: r for r in results}
        for ch in data["channels"]:
            r = by_id.get(ch["id"])
            if r:
                ch["status"] = r["status"]
                ch["last_checked"] = checked_at.isoformat()
        data["updated_at"] = checked_at.isoformat()
        CHANNELS_PATH.write_text(
            json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
        )

    if args.json:
        counts = {s: sum(1 for r in results if r["status"] == s) for s in VALID_STATUS}
        print(
            json.dumps(
                {
                    "ok": counts[CHECK] == 0,
                    "checked_at": checked_at.isoformat(),
                    "summary": counts,
                    "results": results,
                },
                ensure_ascii=False,
                indent=2,
            )
        )
    else:
        print_table(results, checked_at)

    failed = [r for r in results if r["status"] == CHECK]
    if args.strict and failed:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
