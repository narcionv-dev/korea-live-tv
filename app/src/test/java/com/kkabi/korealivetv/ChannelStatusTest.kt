package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 목록의 상태 표시 규칙 검증 (`check` 흐리게, `login_required` 잠금). */
class ChannelStatusTest {

    private fun channel(
        status: ChannelStatus,
        requiresLoginHint: Boolean = false,
        fallbackUrl: String? = "https://fallback.example/",
    ) = Channel(
        id = "test",
        name = "테스트",
        category = "지상파",
        mode = ChannelMode.HLS,
        streamUrl = "https://stream.example/live.m3u8",
        fallbackUrl = fallbackUrl,
        fallbackMode = ChannelMode.WEBVIEW,
        requiresLoginHint = requiresLoginHint,
        status = status,
        lastChecked = null,
        note = null,
    )

    @Test
    fun `ok는 흐리지 않고 잠그지 않는다`() {
        val channel = channel(ChannelStatus.OK)

        assertFalse(channel.isDimmed)
        assertFalse(channel.showsLock)
        assertEquals("정상", channel.statusLabel)
    }

    @Test
    fun `check는 흐리게 표시한다`() {
        val channel = channel(ChannelStatus.CHECK)

        assertTrue(channel.isDimmed)
        assertFalse(channel.showsLock)
        assertEquals("점검 필요", channel.statusLabel)
    }

    @Test
    fun `login_required는 잠금 표시하고 흐리게 하지 않는다`() {
        val channel = channel(ChannelStatus.LOGIN_REQUIRED)

        assertFalse(channel.isDimmed)
        assertTrue(channel.showsLock)
        assertTrue(channel.statusLabel.contains("로그인"))
    }

    @Test
    fun `로그인 가능성 힌트만 있어도 잠금 표시한다`() {
        val channel = channel(ChannelStatus.OK, requiresLoginHint = true)

        assertTrue(channel.showsLock)
        assertFalse(channel.isDimmed)
    }

    @Test
    fun `fallbackUrl이 비면 폴백 주소는 null`() {
        assertNull(channel(ChannelStatus.OK, fallbackUrl = "   ").fallbackWebUrl)
        assertEquals(
            "https://fallback.example/",
            channel(ChannelStatus.OK).fallbackWebUrl,
        )
    }
}
