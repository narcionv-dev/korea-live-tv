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
 * - 화면을 벗어나면 [pause]로 멈추고, 돌아오면 [resume]으로 이어서 재생한다(자동 재개).
 * - [release]는 핸들러 콜백 제거 → PlayerView 분리 → ExoPlayer.release() 순서로 확실히 해제한다.
 * - `release()` 뒤에는 어떤 콜백도 [onFallback]을 부르지 않는다(폴백이 `onDestroy`와 겹치지 않게).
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

    /** 화면 이탈([pause]) 때문에 멈춘 상태. 이때만 [resume]이 자동으로 이어 재생한다. */
    private var pausedByHost = false

    private val timeoutTask = Runnable {
        // 화면을 떠났거나 이미 해제했으면 폴백하지 않는다.
        if (released || pausedByHost) return@Runnable
        if (guard.onTimeout() == FallbackGuard.Action.FALLBACK) {
            onFallback(TIMEOUT_REASON)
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
                if (playbackState == Player.STATE_READY && !released) {
                    guard.onReady()
                    mainHandler.removeCallbacks(timeoutTask)
                    onReady()
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.w(TAG, "HLS 재생 오류: ${error.errorCodeName}", error)
                mainHandler.removeCallbacks(timeoutTask)
                if (released) return
                if (guard.onError() == FallbackGuard.Action.FALLBACK) {
                    // Player 콜백 안에서 바로 release()하지 않도록 다음 루프에 넘긴다.
                    mainHandler.post {
                        if (!released) onFallback("재생 오류(${error.errorCodeName})")
                    }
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
        if (released) return
        val item = MediaItem.Builder()
            .setUri(url)
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .build()
        exoPlayer.setMediaItem(item)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        startTimeoutWatch()
    }

    /** 화면 이탈 등으로 재생을 멈춘다. 10초 감시도 함께 멈춘다(백그라운드에서 폴백이 터지지 않게). */
    fun pause() {
        if (released) return
        pausedByHost = true
        mainHandler.removeCallbacks(timeoutTask)
        player?.pause()
    }

    /**
     * 돌아왔을 때 이어서 재생한다.
     * 아직 `STATE_READY` 전이면 감시를 다시 걸어, 재개 뒤에도 실패하면 폴백한다.
     */
    fun resume() {
        if (released) return
        val exoPlayer = player ?: return
        if (!pausedByHost) return
        pausedByHost = false
        exoPlayer.playWhenReady = true
        exoPlayer.play()
        if (!guard.isReady && !guard.hasFallenBack) startTimeoutWatch()
    }

    /** 액티비티를 떠날 때 반드시 호출한다(메모리 누수 방지). */
    fun release() {
        released = true
        pausedByHost = false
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

    private fun startTimeoutWatch() {
        mainHandler.removeCallbacks(timeoutTask)
        if (!guard.hasFallenBack) mainHandler.postDelayed(timeoutTask, guard.timeoutMs)
    }

    companion object {
        private const val TAG = "HlsPlayerController"
        const val TIMEOUT_REASON = "10초 안에 재생이 시작되지 않았습니다"
    }
}
