package com.kkabi.korealivetv

import com.kkabi.korealivetv.data.ChannelCatalog
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 저장소의 실제 채널 데이터 검증.
 *
 * - `app/src/main/assets/channels.json`(앱이 읽는 사본)이 8개 채널을 정상 파싱하는지
 * - 그 사본이 원본 `channels/channels.json`과 같은지 (복사 누락 방지)
 */
class ChannelDataTest {

    private fun locate(relativePath: String): File {
        var dir: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        while (dir != null) {
            val candidate = File(dir, relativePath)
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        throw AssertionError(
            "$relativePath 파일을 찾지 못했습니다. (user.dir=${System.getProperty("user.dir")})",
        )
    }

    private fun assetsCatalog() = ChannelCatalog.parse(
        locate("app/src/main/assets/channels.json").readText(Charsets.UTF_8),
    )

    @Test
    fun `앱 assets 사본이 8개 공식 채널을 읽는다`() {
        val catalog = assetsCatalog()

        assertEquals(1, catalog.version)
        assertEquals(
            listOf("natv", "kbs1", "kbs2", "mbc", "ebs1", "ebs2", "ytn", "yonhapnewstv"),
            catalog.channels.map { it.id },
        )
        assertEquals(
            listOf("국회·공공", "지상파", "뉴스"),
            catalog.channels.map { it.category }.distinct(),
        )
    }

    @Test
    fun `국회방송은 HLS이고 폴백 주소가 있다`() {
        val natv = assetsCatalog().channels.first { it.id == "natv" }

        assertEquals(ChannelMode.HLS, natv.mode)
        assertTrue(natv.streamUrl.endsWith(".m3u8"))
        assertNotNull(natv.fallbackWebUrl)
        assertEquals(ChannelStatus.OK, natv.status)
    }

    @Test
    fun `HLS 채널은 모두 fallbackUrl을 가진다`() {
        val hlsChannels = assetsCatalog().channels.filter { it.mode == ChannelMode.HLS }

        assertTrue(hlsChannels.isNotEmpty())
        hlsChannels.forEach { channel ->
            assertNotNull("${channel.id}에 fallbackUrl이 없습니다", channel.fallbackWebUrl)
        }
    }

    @Test
    fun `모든 채널 주소는 https다 - 불법·비공식 소스 금지`() {
        assetsCatalog().channels.forEach { channel ->
            assertTrue("${channel.id} streamUrl", channel.streamUrl.startsWith("https://"))
            channel.fallbackUrl?.let { url ->
                assertTrue("${channel.id} fallbackUrl", url.startsWith("https://"))
            }
        }
    }

    @Test
    fun `EBS 채널은 로그인 필요로 표시된다`() {
        val ebs = assetsCatalog().channels.filter { it.id.startsWith("ebs") }

        assertEquals(2, ebs.size)
        ebs.forEach { channel ->
            assertEquals(ChannelStatus.LOGIN_REQUIRED, channel.status)
            assertTrue(channel.showsLock)
        }
    }

    @Test
    fun `assets 사본이 원본 channels json과 같다`() {
        val assetsText = locate("app/src/main/assets/channels.json").readText(Charsets.UTF_8)
        val sourceText = locate("channels/channels.json").readText(Charsets.UTF_8)

        val assets = ChannelCatalog.parse(assetsText)
        val source = ChannelCatalog.parse(sourceText)

        assertEquals(
            "채널이 다릅니다. channels/channels.json을 assets로 다시 복사하세요.",
            source.channels,
            assets.channels,
        )
    }
}
