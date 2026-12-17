package com.kkabi.korealivetv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelCatalog
import com.kkabi.korealivetv.data.ChannelRepository
import com.kkabi.korealivetv.player.PlayerActivity
import com.kkabi.korealivetv.ui.ChannelListRoute
import com.kkabi.korealivetv.ui.KoreaLiveTvTheme

/**
 * 앱 시작 화면. 채널 목록을 보여 주고, 채널을 고르면 [PlayerActivity]가 모드(HLS/WebView)에 맞게 재생한다.
 *
 * 목록 읽기(원격 `channels.json` → 실패 시 내장 `assets/channels.json`)는
 * [com.kkabi.korealivetv.ui.ChannelListViewModel]이 백그라운드에서 한다. 여기서는 재료만 준비한다.
 */
class MainActivity : ComponentActivity() {

    /** 원격을 못 받았을 때 쓸 내장 사본 리더. 실제 읽기는 IO 스레드에서 일어난다. */
    private val repository: ChannelRepository by lazy {
        ChannelRepository(
            bundledLoader = {
                assets.open(ChannelCatalog.ASSET_FILE)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            },
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            KoreaLiveTvTheme {
                ChannelListRoute(
                    repository = repository,
                    onChannelClick = { channel -> openPlayer(channel) },
                )
            }
        }
    }

    private fun openPlayer(channel: Channel) {
        startActivity(PlayerActivity.intent(this, channel))
    }
}
