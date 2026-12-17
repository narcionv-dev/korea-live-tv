package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.CatalogSource
import com.kkabi.korealivetv.data.ChannelCatalog
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelRepository
import com.kkabi.korealivetv.data.HttpStatusException
import com.kkabi.korealivetv.data.RemoteFailureKind
import com.kkabi.korealivetv.data.ResponseTooLargeException
import com.kkabi.korealivetv.data.TextFetcher
import com.kkabi.korealivetv.data.UrlConnectionTextFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.io.StringReader
import java.net.SocketTimeoutException

/**
 * 원격 `channels.json` → 실패 시 내장 사본 폴백 검증.
 *
 * 실제 네트워크를 쓰지 않고, [TextFetcher]·내장 리더를 테스트 대역으로 바꿔 끼운다.
 */
class ChannelRepositoryTest {

    // ---------------------------------------------------------------- 테스트 데이터

    private val remoteJson = """
        {
          "version": 7,
          "channels": [
            {
              "id": "natv",
              "name": "국회방송",
              "category": "국회·공공",
              "mode": "hls",
              "streamUrl": "https://remote.example/natv.m3u8",
              "fallbackUrl": "https://remote.example/natv",
              "status": "ok"
            }
          ]
        }
    """.trimIndent()

    private val bundledJson = """
        {
          "version": 1,
          "channels": [
            {
              "id": "kbs1",
              "name": "KBS 1TV",
              "category": "지상파",
              "mode": "webview",
              "streamUrl": "https://bundled.example/kbs1",
              "fallbackUrl": "https://bundled.example/",
              "status": "ok"
            },
            {
              "id": "ebs1",
              "name": "EBS 1TV",
              "category": "지상파",
              "mode": "webview",
              "streamUrl": "https://bundled.example/ebs1",
              "requiresLoginHint": true,
              "status": "login_required"
            }
          ]
        }
    """.trimIndent()

    private fun repository(
        fetcher: TextFetcher,
        bundled: () -> String = { bundledJson },
    ) = ChannelRepository(
        bundledLoader = bundled,
        remoteFetcher = fetcher,
        remoteUrl = "https://example.test/channels.json",
    )

    private fun fetcherReturning(text: String) = object : TextFetcher {
        override fun fetch(url: String): String = text
    }

    private fun fetcherFailing(error: IOException) = object : TextFetcher {
        override fun fetch(url: String): String = throw error
    }

    // ---------------------------------------------------------------- 성공 / 폴백

    @Test
    fun `원격 목록을 받으면 원격 최신으로 읽는다`() {
        val load = repository(fetcherReturning(remoteJson)).load()

        assertEquals(CatalogSource.REMOTE, load.source)
        assertNull(load.remoteFailure)
        assertEquals(7, load.catalog.version)
        assertEquals(listOf("natv"), load.catalog.channels.map { it.id })
        assertEquals(ChannelMode.HLS, load.catalog.channels.single().mode)
    }

    @Test
    fun `원격 타임아웃이면 내장 사본으로 폴백한다`() {
        val load = repository(fetcherFailing(SocketTimeoutException("timeout"))).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.TIMEOUT, load.remoteFailure?.kind)
        assertEquals(listOf("kbs1", "ebs1"), load.catalog.channels.map { it.id })
    }

    @Test
    fun `원격 HTTP 오류면 내장 사본으로 폴백하고 상태 코드를 남긴다`() {
        val load = repository(fetcherFailing(HttpStatusException(503))).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.HTTP_ERROR, load.remoteFailure?.kind)
        assertEquals("503", load.remoteFailure?.detail)
    }

    @Test
    fun `원격 연결 실패면 내장 사본으로 폴백한다`() {
        val load = repository(fetcherFailing(IOException("no route"))).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.NETWORK, load.remoteFailure?.kind)
    }

    @Test
    fun `원격 JSON이 깨졌으면 내장 사본으로 폴백한다`() {
        val load = repository(fetcherReturning("{ this is not json")).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.INVALID_JSON, load.remoteFailure?.kind)
    }

    @Test
    fun `원격 JSON이 비어 있으면 내장 사본으로 폴백한다`() {
        val emptyRemote = """{"version":9,"channels":[]}"""

        val load = repository(fetcherReturning(emptyRemote)).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.EMPTY, load.remoteFailure?.kind)
        assertEquals(2, load.catalog.channels.size)
    }

    @Test
    fun `원격 항목이 모두 잘못돼 결과가 비면 내장 사본으로 폴백한다`() {
        // mode를 알 수 없어 전부 건너뛰는 경우
        val brokenItems = """
            {"version":1,"channels":[{"id":"x","mode":"unknown","streamUrl":"https://x.example"}]}
        """.trimIndent()

        val load = repository(fetcherReturning(brokenItems)).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.EMPTY, load.remoteFailure?.kind)
    }

    @Test
    fun `내장 사본까지 비어 있으면 예외를 던진다`() {
        val emptyBundled = """{"version":1,"channels":[]}"""

        val error = assertThrows(IllegalStateException::class.java) {
            repository(fetcherFailing(SocketTimeoutException("timeout")), bundled = { emptyBundled }).load()
        }

        assertTrue(error.message.orEmpty().contains("assets/channels.json"))
    }

    @Test
    fun `페처가 던진 예상 밖 예외도 폴백으로 흡수한다`() {
        val badUrl = object : TextFetcher {
            override fun fetch(url: String): String = throw IllegalArgumentException("bad url")
        }

        val load = repository(badUrl).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.NETWORK, load.remoteFailure?.kind)
    }

    // ---------------------------------------------------------------- 타임아웃 설정

    @Test
    fun `원격 타임아웃은 3초다`() {
        assertEquals(3_000, ChannelRepository.REMOTE_TIMEOUT_MS)
    }

    @Test
    fun `HTTP 페처 기본 타임아웃은 연결·읽기 모두 3초다`() {
        val fetcher = UrlConnectionTextFetcher()

        assertEquals(3_000, fetcher.connectTimeoutMs)
        assertEquals(3_000, fetcher.readTimeoutMs)
    }

    @Test
    fun `2xx만 성공으로 본다`() {
        UrlConnectionTextFetcher.ensureSuccess(200)
        UrlConnectionTextFetcher.ensureSuccess(204)

        assertEquals(404, assertThrows(HttpStatusException::class.java) {
            UrlConnectionTextFetcher.ensureSuccess(404)
        }.code)
        assertEquals(500, assertThrows(HttpStatusException::class.java) {
            UrlConnectionTextFetcher.ensureSuccess(500)
        }.code)
    }

    @Test
    fun `원격 주소는 저장소 main의 channels json이다`() {
        assertEquals(
            "https://raw.githubusercontent.com/narcionv-dev/korea-live-tv/main/channels/channels.json",
            ChannelCatalog.REMOTE_URL,
        )
    }

    @Test
    fun `폴백 사유 문구에 상태 코드가 들어간다`() {
        val load = repository(fetcherFailing(HttpStatusException(429))).load()

        assertTrue(load.remoteFailure?.describe().orEmpty().contains("429"))
    }

    // ---------------------------------------------------------------- 응답 크기 상한

    @Test
    fun `원격 응답이 크기 상한을 넘으면 내장 사본으로 폴백한다`() {
        val load = repository(fetcherFailing(ResponseTooLargeException(1024))).load()

        assertEquals(CatalogSource.BUNDLED, load.source)
        assertEquals(RemoteFailureKind.TOO_LARGE, load.remoteFailure?.kind)
        assertTrue(load.remoteFailure?.describe().orEmpty().contains("너무 큼"))
    }

    @Test
    fun `상한 이하 응답은 잘리지 않고 그대로 읽는다`() {
        val text = "a".repeat(5_000)

        val read = UrlConnectionTextFetcher.readLimited(StringReader(text), 8_192)

        assertEquals(5_000, read.length)
        assertEquals(text, read)
    }

    @Test
    fun `상한을 넘는 응답은 ResponseTooLargeException을 던진다`() {
        val text = "a".repeat(9_000)

        val error = assertThrows(ResponseTooLargeException::class.java) {
            UrlConnectionTextFetcher.readLimited(StringReader(text), 8_192)
        }

        assertEquals(8_192, error.limit)
    }

    @Test
    fun `원격 응답 상한은 256K자다`() {
        assertEquals(256 * 1024, ChannelRepository.MAX_RESPONSE_CHARS)
        assertEquals(ChannelRepository.MAX_RESPONSE_CHARS, UrlConnectionTextFetcher().maxResponseChars)
    }

    @Test
    fun `응답 상한은 실제 channels json보다 넉넉하다`() {
        // 단위 테스트 작업 폴더가 모듈(app/)이거나 저장소 루트일 수 있어 위로 올라가며 찾는다.
        var dir: java.io.File? = java.io.File(System.getProperty("user.dir") ?: ".").absoluteFile
        var json: java.io.File? = null
        while (dir != null && json == null) {
            listOf("src/main/assets/channels.json", "app/src/main/assets/channels.json")
                .map { java.io.File(dir, it) }
                .firstOrNull { it.isFile }
                ?.let { json = it }
            dir = dir.parentFile
        }
        val text = (json ?: throw AssertionError("channels.json을 찾지 못했습니다")).readText()

        assertTrue(
            "assets/channels.json(${text.length}자)이 상한보다 작아야 한다",
            text.length < ChannelRepository.MAX_RESPONSE_CHARS,
        )
    }
}
