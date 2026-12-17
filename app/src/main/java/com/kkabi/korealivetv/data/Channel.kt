package com.kkabi.korealivetv.data

/**
 * 채널 재생 방식. `channels.json`의 `mode` 값과 대응한다.
 * - [HLS]: 방송사가 공개한 HLS 주소를 Media3 ExoPlayer로 재생 (국회방송)
 * - [WEBVIEW]: 방송사 공식 온에어 페이지를 WebView로 연다 (KBS·MBC·EBS·YTN·연합뉴스TV)
 */
enum class ChannelMode {
    HLS,
    WEBVIEW;

    companion object {
        /** 알 수 없는 값이면 null. (그런 항목은 목록에서 건너뛴다) */
        fun from(raw: String?): ChannelMode? = when (raw?.trim()?.lowercase()) {
            "hls" -> HLS
            "webview", "web" -> WEBVIEW
            else -> null
        }
    }
}

/**
 * 헬스체크 결과 상태. `scripts/check_channels.py --update`가 기록한 값을 그대로 읽는다.
 * 모르는 값은 [CHECK]로 본다(점검 필요로 흐리게 표시하는 쪽이 안전).
 */
enum class ChannelStatus {
    OK,
    CHECK,
    LOGIN_REQUIRED;

    companion object {
        fun from(raw: String?): ChannelStatus = when (raw?.trim()?.lowercase()) {
            "ok" -> OK
            "login_required" -> LOGIN_REQUIRED
            else -> CHECK
        }
    }
}

/**
 * 채널 한 개. 필드 이름은 `AI/CHANNELS.md` §3 스키마와 같다.
 */
data class Channel(
    val id: String,
    val name: String,
    val category: String,
    val mode: ChannelMode,
    val streamUrl: String,
    val fallbackUrl: String?,
    val fallbackMode: ChannelMode?,
    val requiresLoginHint: Boolean,
    val status: ChannelStatus,
    val lastChecked: String?,
    val note: String?,
) {
    /** 목록에서 흐리게(알파 낮게) 그릴지. `check`만 흐리게 한다. */
    val isDimmed: Boolean
        get() = status == ChannelStatus.CHECK

    /** 자물쇠 표시. 로그인 가능성이 있는 채널은 상태와 무관하게 표시한다. */
    val showsLock: Boolean
        get() = status == ChannelStatus.LOGIN_REQUIRED || requiresLoginHint

    /** 목록에 보여 줄 상태 문구. 화면 표기는 strings.xml이 기준이지만, 테스트·로그용으로 값도 둔다. */
    val statusLabel: String
        get() = when (status) {
            ChannelStatus.OK -> "정상"
            ChannelStatus.CHECK -> "점검"
            ChannelStatus.LOGIN_REQUIRED -> "로그인 후 재생"
        }

    /**
     * 목록 행 오른쪽 상태 뱃지 문구. 표시할 것이 없으면 null.
     * - 잠금(로그인 필요 또는 로그인 가능성) → "로그인 후 재생"
     * - 점검 필요 → "점검"
     */
    val badgeLabel: String?
        get() = when {
            showsLock -> "로그인 후 재생"
            status == ChannelStatus.CHECK -> "점검"
            else -> null
        }

    /** 목록 행 오른쪽에 붙는 방식 표기. */
    val modeLabel: String
        get() = when (mode) {
            ChannelMode.HLS -> "HLS"
            ChannelMode.WEBVIEW -> "웹"
        }

    /** HLS 실패 시 열 WebView 주소. 없으면 null(폴백 불가). */
    val fallbackWebUrl: String?
        get() = fallbackUrl?.takeIf { it.isNotBlank() }
}
