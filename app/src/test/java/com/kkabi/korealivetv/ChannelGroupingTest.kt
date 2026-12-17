package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelGrouping
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 목록의 분류 묶기 검증. */
class ChannelGroupingTest {

    private fun channel(id: String, category: String) = Channel(
        id = id,
        name = id,
        category = category,
        mode = ChannelMode.WEBVIEW,
        streamUrl = "https://example.com/$id",
        fallbackUrl = null,
        fallbackMode = null,
        requiresLoginHint = false,
        status = ChannelStatus.OK,
        lastChecked = null,
        note = null,
    )

    @Test
    fun `JSON 순서대로 분류를 묶고 분류 안의 순서를 지킨다`() {
        val channels = listOf(
            channel("natv", "국회·공공"),
            channel("kbs1", "지상파"),
            channel("kbs2", "지상파"),
            channel("ytn", "뉴스"),
        )

        val groups = ChannelGrouping.byCategory(channels)

        assertEquals(listOf("국회·공공", "지상파", "뉴스"), groups.map { it.name })
        assertEquals(listOf("kbs1", "kbs2"), groups[1].channels.map { it.id })
    }

    @Test
    fun `같은 분류가 떨어져 있어도 한 묶음으로 모은다`() {
        val channels = listOf(
            channel("a", "지상파"),
            channel("b", "뉴스"),
            channel("c", "지상파"),
        )

        val groups = ChannelGrouping.byCategory(channels)

        assertEquals(listOf("지상파", "뉴스"), groups.map { it.name })
        assertEquals(listOf("a", "c"), groups[0].channels.map { it.id })
    }

    @Test
    fun `빈 분류는 기타로 묶인다`() {
        val groups = ChannelGrouping.byCategory(listOf(channel("x", "")))

        assertEquals(listOf("기타"), groups.map { it.name })
    }

    @Test
    fun `빈 목록은 빈 결과`() {
        assertTrue(ChannelGrouping.byCategory(emptyList()).isEmpty())
    }
}
