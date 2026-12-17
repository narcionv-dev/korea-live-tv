package com.kkabi.korealivetv.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

/**
 * `mode: "hls"` 채널용 Media3 ExoPlayer.
 *
 * - `STATE_READY` 도달 / 오류 / 10초 타임아웃을 [FallbackGuard]로 판단해 [onFallback]을 부른다.
 * - [release]는 핸들러 콜백 제거 → PlayerView 분리 → ExoPlayer.release() 순서로 확실히 해제한다.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class HlsPlayerController(
    private val context: Context,
    private val onReady: () -> Unit = {},
    private val onFallback: (reason: String) -> Unit,
    private val guard: FallbackGuard = FallbackGuard(),
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var playerView: PlayerView? = null
    private var player: ExoPlayer? = null
    private var released = false

    private val timeoutTask = Runnable {
        if (guard.onTimeout() == FallbackGuard.Action.FALLBACK) {
            onFallback("10초 안에 재생이 시작되지 않았습니다")
        }
    }

    /** PlayerView를 만들고 [parent]에 붙인 뒤 ExoPlayer를 준비한다. */
    fun attach(parent: ViewGroup) {
        if (released) return
        val view = PlayerView(context).apply {
            useController = true
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
        }
        val exoPlayer = ExoPlayer.Builder(context).build()
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    guard.onReady()
                    mainHandler.removeCallbacks(timeoutTask)
                    onReady()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "HLS 재생 오류: ${error.errorCodeName}", error)
                mainHandler.removeCallbacks(timeoutTask)
                if (guard.onError() == FallbackGuard.Action.FALLBACK) {
                    // Player 콜백 안에서 바로 release()하지 않도록 다음 루프에 넘긴다.
                    mainHandler.post { onFallback("재생 오류(${error.errorCodeName})") }
                }
            }
        })
        view.player = exoPlayer
        playerView = view
        player = exoPlayer
        parent.addView(view)
    }

    /** HLS 주소를 재생하고 10초 감시를 시작한다. */
    fun start(url: String) {
        val exoPlayer = player ?: return
        val item = MediaItem.Builder()
            .setUri(url)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        mainHandler.removeCallbacks(timeoutTask)
        mainHandler.postDelayed(timeoutTask, guard.timeoutMs)
    }

    fun pause() {
        player?.pause()
    }

    /** 액티비티를 떠날 때 반드시 호출한다(메모리 누수 방지). */
    fun release() {
        released = true
        mainHandler.removeCallbacksAndMessages(null)
        playerView?.let { view ->
            view.player = null
            (view.parent as? ViewGroup)?.removeView(view)
        }
        playerView = null
        player?.let { exoPlayer ->
            runCatching { exoPlayer.stop() }
            runCatching { exoPlayer.clearMediaItems() }
            runCatching { exoPlayer.release() }
        }
        player = null
        Log.i(TAG, "ExoPlayer released")
    }

    companion object {
        private const val TAG = "HlsPlayerController"
    }
}
