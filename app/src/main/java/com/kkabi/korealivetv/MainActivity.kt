package com.kkabi.korealivetv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelCatalog
import com.kkabi.korealivetv.player.PlayerActivity
import com.kkabi.korealivetv.ui.ChannelListErrorScreen
import com.kkabi.korealivetv.ui.ChannelListScreen
import com.kkabi.korealivetv.ui.KoreaLiveTvTheme

/**
 * 앱 시작 화면. `assets/channels.json`을 앱 시작 시 파싱해 목록으로 보여 준다.
 * 채널을 고르면 [PlayerActivity]가 모드(HLS/WebView)에 맞게 재생한다.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 파일이 작아 앱 시작 시 동기로 읽는다. 실패하면 화면에 원인을 보여 준다.
        val loaded = runCatching { ChannelCatalog.load(this) }

        setContent {
            KoreaLiveTvTheme {
                loaded.fold(
                    onSuccess = { catalog ->
                        ChannelListScreen(
                            channels = catalog.channels,
                            onChannelClick = { channel -> openPlayer(channel) },
                        )
                    },
                    onFailure = { error ->
                        ChannelListErrorScreen(
                            message = error.message ?: error.javaClass.simpleName,
                        )
                    },
                )
            }
        }
    }

    private fun openPlayer(channel: Channel) {
        startActivity(PlayerActivity.intent(this, channel))
    }
}
