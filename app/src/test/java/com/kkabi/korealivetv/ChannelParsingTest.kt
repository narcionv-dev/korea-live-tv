package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.ChannelCatalog
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** `channels.json` 파싱 검증. ([ChannelCatalog.parse]는 Android에 기대지 않는 순수 함수) */
class ChannelParsingTest {

    private val sample = """
        {
          "version": 1,
          "updated_at": "2026-12-17T19:24:46+09:00",
          "channels": [
            {
              "id": "natv",
              "name": "국회방송",
              "category": "국회·공공",
              "mode": "hls",
              "streamUrl": "https://m.webcast.go.kr/live/natv_480p/playlist.m3u8",
              "fallbackUrl": "https://www.webcast.go.kr/",
              "fallbackMode": "webview",
              "status": "ok",
              "last_checked": "2026-12-17T19:24:46+09:00",
              "note": "국회 인터넷의사중계시스템 공식 HLS(480p)"
            },
            {
              "id": "ebs1",
              "name": "EBS 1TV",
              "category": "지상파",
              "mode": "webview",
              "streamUrl": "https://www.ebs.co.kr/onair?channelCode=ebs1",
              "fallbackUrl": "https://www.ebs.co.kr/onair",
              "fallbackMode": "webview",
              "requiresLoginHint": true,
              "status": "login_required",
              "last_checked": "2026-12-17T19:24:46+09:00"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `스키마의 필수 필드를 모두 읽는다`() {
        val catalog = ChannelCatalog.parse(sample)

        assertEquals(1, catalog.version)
        assertEquals("2026-12-17T19:24:46+09:00", catalog.updatedAt)
        assertEquals(2, catalog.channels.size)

        val natv = catalog.channels[0]
        assertEquals("natv", natv.id)
        assertEquals("국회방송", natv.name)
        assertEquals("국회·공공", natv.category)
        assertEquals(ChannelMode.HLS, natv.mode)
        assertEquals("https://m.webcast.go.kr/live/natv_480p/playlist.m3u8", natv.streamUrl)
        assertEquals("https://www.webcast.go.kr/", natv.fallbackUrl)
        assertEquals(ChannelMode.WEBVIEW, natv.fallbackMode)
        assertEquals(ChannelStatus.OK, natv.status)
        assertFalse(natv.requiresLoginHint)
        assertNotNull(natv.lastChecked)

        val ebs = catalog.channels[1]
        assertEquals(ChannelStatus.LOGIN_REQUIRED, ebs.status)
        assertTrue(ebs.requiresLoginHint)
        assertNull(ebs.note)
    }

    @Test
    fun `id나 streamUrl이 없는 항목은 건너뛰고 나머지는 살린다`() {
        val broken = """
            {
              "version": 1,
              "channels": [
                { "id": "", "name": "빈 id", "mode": "webview", "streamUrl": "https://a.example/" },
                { "id": "no-url", "name": "주소 없음", "mode": "webview" },
                { "id": "ok", "name": "정상", "mode": "webview", "streamUrl": "https://b.example/" }
              ]
            }
        """.trimIndent()

        val catalog = ChannelCatalog.parse(broken)

        assertEquals(1, catalog.channels.size)
        assertEquals("ok", catalog.channels[0].id)
    }

    @Test
    fun `알 수 없는 mode는 그 항목만 버린다`() {
        val json = """
            {
              "version": 1,
              "channels": [
                { "id": "x", "name": "알 수 없음", "mode": "rtmp", "streamUrl": "https://c.example/" },
                { "id": "y", "name": "웹", "mode": "webview", "streamUrl": "https://d.example/" }
              ]
            }
        """.trimIndent()

        val catalog = ChannelCatalog.parse(json)

        assertEquals(listOf("y"), catalog.channels.map { it.id })
    }

    @Test
    fun `알 수 없는 status는 점검 필요로 처리한다`() {
        val json = """
            {
              "version": 1,
              "channels": [
                { "id": "z", "name": "상태 없음", "mode": "webview", "streamUrl": "https://e.example/" }
              ]
            }
        """.trimIndent()

        val catalog = ChannelCatalog.parse(json)

        assertEquals(ChannelStatus.CHECK, catalog.channels[0].status)
    }

    @Test
    fun `분류가 비면 기타로 묶인다`() {
        val json = """
            {
              "version": 1,
              "channels": [
                { "id": "z", "name": "분류 없음", "mode": "webview", "streamUrl": "https://f.example/" }
              ]
            }
        """.trimIndent()

        val catalog = ChannelCatalog.parse(json)

        assertEquals("기타", catalog.channels[0].category)
        assertEquals("z", catalog.channels[0].name.let { catalog.channels[0].id })
    }

    @Test
    fun `빈 채널 배열도 실패하지 않는다`() {
        val catalog = ChannelCatalog.parse("""{ "version": 1, "channels": [] }""")

        assertTrue(catalog.isEmpty)
        assertNull(catalog.updatedAt)
    }
}
