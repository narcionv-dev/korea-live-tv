package com.kkabi.korealivetv

import com.kkabi.korealivetv.player.FallbackGuard
import com.kkabi.korealivetv.player.FallbackGuard.Action
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** HLS 실패 → WebView 폴백 판단 검증. */
class FallbackGuardTest {

    @Test
    fun `10초 기본 타임아웃`() {
        assertEquals(10_000L, FallbackGuard().timeoutMs)
    }

    @Test
    fun `재생 시작 전 오류는 폴백`() {
        val guard = FallbackGuard()

        assertEquals(Action.FALLBACK, guard.onError())
        assertTrue(guard.hasFallenBack)
    }

    @Test
    fun `10초 안에 STATE_READY에 못 가면 폴백`() {
        val guard = FallbackGuard()

        assertEquals(Action.FALLBACK, guard.onTimeout())
    }

    @Test
    fun `재생이 시작됐으면 타임아웃으로 폴백하지 않는다`() {
        val guard = FallbackGuard()

        guard.onReady()

        assertTrue(guard.isReady)
        assertEquals(Action.NONE, guard.onTimeout())
        assertFalse(guard.hasFallenBack)
    }

    @Test
    fun `재생 도중 끊긴 오류는 폴백한다`() {
        val guard = FallbackGuard()

        guard.onReady()

        assertEquals(Action.FALLBACK, guard.onError())
    }

    @Test
    fun `폴백은 한 번만 - 오류 뒤 타임아웃이 와도 다시 폴백하지 않는다`() {
        val guard = FallbackGuard()

        assertEquals(Action.FALLBACK, guard.onError())
        assertEquals(Action.NONE, guard.onTimeout())
        assertEquals(Action.NONE, guard.onError())
    }

    @Test
    fun `타임아웃 뒤 오류가 와도 다시 폴백하지 않는다`() {
        val guard = FallbackGuard()

        assertEquals(Action.FALLBACK, guard.onTimeout())
        assertEquals(Action.NONE, guard.onError())
    }

    @Test
    fun `타임아웃 시간을 바꿀 수 있다`() {
        assertEquals(3_000L, FallbackGuard(timeoutMs = 3_000L).timeoutMs)
    }
}
