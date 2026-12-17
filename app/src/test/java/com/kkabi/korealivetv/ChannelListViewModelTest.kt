package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.Catalog
import com.kkabi.korealivetv.data.CatalogLoad
import com.kkabi.korealivetv.data.CatalogLoader
import com.kkabi.korealivetv.data.CatalogSource
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus
import com.kkabi.korealivetv.data.RemoteFailure
import com.kkabi.korealivetv.data.RemoteFailureKind
import com.kkabi.korealivetv.ui.ChannelListViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 목록 비동기 로더(ViewModel) 검증 — 첫 로딩·새로고침·실패 처리가 메인 스레드 IO 없이 동작하는지. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChannelListViewModelTest {

    private lateinit var dispatcher: TestDispatcher

    private fun channel(id: String, name: String = id) = Channel(
        id = id,
        name = name,
        category = "지상파",
        mode = ChannelMode.WEBVIEW,
        streamUrl = "https://example.test/$id",
        fallbackUrl = null,
        fallbackMode = null,
        requiresLoginHint = false,
        status = ChannelStatus.OK,
        lastChecked = null,
        note = null,
    )

    private fun load(vararg ids: String, source: CatalogSource = CatalogSource.REMOTE) = CatalogLoad(
        catalog = Catalog(version = 1, updatedAt = null, channels = ids.map { channel(it) }),
        source = source,
    )

    private class FakeLoader : CatalogLoader {
        var calls = 0
        var result: () -> CatalogLoad = { error("준비되지 않음") }

        override fun load(): CatalogLoad {
            calls++
            return result()
        }
    }

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `첫 로딩은 백그라운드로 미뤄지고 로딩 상태로 시작한다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply { result = { load("kbs1") } }

        val viewModel = ChannelListViewModel(loader, dispatcher)

        // 아직 IO가 돌기 전: 화면은 로딩만 보여 준다.
        assertTrue(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.isBlankLoading)
        assertFalse(viewModel.state.value.hasChannels)
        assertNull(viewModel.state.value.source)

        advanceUntilIdle()

        assertEquals(listOf("kbs1"), viewModel.state.value.channels.map { it.id })
        assertEquals(CatalogSource.REMOTE, viewModel.state.value.source)
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isBlankLoading)
        assertNull(viewModel.state.value.remoteFailure)
    }

    @Test
    fun `원격 실패로 내장 사본을 쓰면 사유를 남긴다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply {
            result = {
                load("kbs1", "ebs1", source = CatalogSource.BUNDLED).copy(
                    remoteFailure = RemoteFailure(RemoteFailureKind.TIMEOUT),
                )
            }
        }

        val viewModel = ChannelListViewModel(loader, dispatcher)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(CatalogSource.BUNDLED, state.source)
        assertEquals(RemoteFailureKind.TIMEOUT, state.remoteFailure?.kind)
        assertTrue(state.hasChannels)
        assertFalse(state.isFatalError)
    }

    @Test
    fun `새로고침은 진행 표시 후 새 목록으로 바꾼다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply { result = { load("kbs1") } }
        val viewModel = ChannelListViewModel(loader, dispatcher)
        advanceUntilIdle()

        loader.result = { load("kbs1", "mbc") }
        viewModel.refresh()

        assertTrue(viewModel.state.value.isRefreshing)

        advanceUntilIdle()

        assertFalse(viewModel.state.value.isRefreshing)
        assertEquals(listOf("kbs1", "mbc"), viewModel.state.value.channels.map { it.id })
        assertEquals(2, loader.calls)
    }

    @Test
    fun `새로고침이 실패하면 기존 목록을 유지하고 사유만 남긴다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply { result = { load("kbs1") } }
        val viewModel = ChannelListViewModel(loader, dispatcher)
        advanceUntilIdle()

        loader.result = { throw IllegalStateException("내장 채널 목록이 비어 있습니다") }
        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(listOf("kbs1"), state.channels.map { it.id })
        assertTrue(state.errorMessage.orEmpty().contains("비어 있습니다"))
        assertFalse(state.isRefreshing)
        assertFalse(state.isFatalError)
    }

    @Test
    fun `첫 로딩부터 실패하면 오류 화면 상태가 된다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply { result = { throw IllegalStateException("자산 없음") } }

        val viewModel = ChannelListViewModel(loader, dispatcher)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertTrue(state.isFatalError)
        assertEquals("자산 없음", state.errorMessage)
        assertFalse(state.hasChannels)
    }

    @Test
    fun `로딩 중 새로고침 요청은 중복 실행하지 않는다`() = runTest(dispatcher) {
        val loader = FakeLoader().apply { result = { load("kbs1") } }
        val viewModel = ChannelListViewModel(loader, dispatcher)

        viewModel.refresh()
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(1, loader.calls)
    }
}
