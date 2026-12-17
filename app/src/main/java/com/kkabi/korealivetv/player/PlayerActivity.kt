package com.kkabi.korealivetv.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.kkabi.korealivetv.R
import com.kkabi.korealivetv.data.Channel
import com.kkabi.korealivetv.data.ChannelMode
import com.kkabi.korealivetv.data.ChannelStatus

/**
 * 재생 화면.
 *
 * - `mode: "hls"` → [HlsPlayerController] (Media3 ExoPlayer)
 * - `mode: "webview"` → [WebPlayerHost] (WebView)
 * - 화면은 가로 고정, 상단 바의 `전체화면`으로 시스템 바를 숨기고/보인다.
 * - 뒤로가기: WebView 뒤로 → 없으면 목록으로.
 * - 액티비티를 떠날 때 ExoPlayer `release()`, WebView `destroy()`를 반드시 부른다.
 */
class PlayerActivity : ComponentActivity() {

    private lateinit var root: FrameLayout
    private lateinit var contentContainer: FrameLayout
    private lateinit var topBar: View
    private lateinit var titleText: TextView
    private lateinit var fullscreenButton: TextView
    private lateinit var progress: ProgressBar
    private lateinit var statusText: TextView

    private var hls: HlsPlayerController? = null
    private var web: WebPlayerHost? = null
    private var isFullscreen = false

    /** HLS 실패로 WebView 폴백으로 넘어간 상태. 이후 HLS 재개·중복 폴백을 막는다. */
    private var usingWebFallback = false

    /** 폴백 토스트를 한 번만 띄우기 위한 표시. */
    private var fallbackAnnounced = false

    /** 웹 페이지 열기 실패 안내를 한 번만 띄우기 위한 표시. */
    private var webErrorAnnounced = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 재생 화면은 항상 가로(센서 회전 허용).
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_player)

        root = findViewById(R.id.playerRoot)
        contentContainer = findViewById(R.id.playerContent)
        topBar = findViewById(R.id.playerTopBar)
        titleText = findViewById(R.id.playerTitle)
        fullscreenButton = findViewById(R.id.playerFullscreen)
        progress = findViewById(R.id.playerProgress)
        statusText = findViewById(R.id.playerStatus)

        findViewById<TextView>(R.id.playerClose).setOnClickListener { finish() }
        fullscreenButton.setOnClickListener { setFullscreen(!isFullscreen) }

        // 상단 바가 상태 표시줄과 겹치지 않게 inset을 적용한다(엣지 투 엣지).
        ViewCompat.setOnApplyWindowInsetsListener(topBar) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(
                bars.left + dp(12),
                bars.top + dp(4),
                bars.right + dp(8),
                dp(4),
            )
            insets
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = handleBack()
        })

        val loaded = channelFromIntent(intent)
        if (loaded == null) {
            Toast.makeText(this, R.string.fallback_no_url, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        titleText.text = buildString {
            append(loaded.name)
            if (loaded.status == ChannelStatus.LOGIN_REQUIRED) {
                append("  ·  ")
                append(getString(R.string.player_login_needed))
            }
        }

        when (loaded.mode) {
            ChannelMode.HLS -> startHls(loaded)
            ChannelMode.WEBVIEW -> startWeb(loaded.streamUrl)
        }
    }

    // ---------------------------------------------------------------- 재생 시작

    private fun startHls(target: Channel) {
        showLoading(true)
        val controller = HlsPlayerController(
            context = this,
            onReady = {
                // 폴백으로 넘어간 뒤 늦게 도착한 READY는 무시한다(WebView 위에 로딩이 겹치지 않게).
                if (!usingWebFallback) showLoading(false)
            },
            onFallback = { reason -> fallbackToWeb(target, reason) },
        )
        hls = controller
        controller.attach(contentContainer)
        controller.start(target.streamUrl)
    }

    /** WebView로 재생한다. 폴백으로도 같은 경로를 쓴다. */
    private fun startWeb(url: String) {
        showLoading(true)
        statusText.visibility = View.GONE
        val host = web ?: WebPlayerHost(
            context = this,
            container = contentContainer,
            fullscreenHost = root,
            onProgress = { percent -> showLoading(percent < 100) },
            onPageFinished = { showLoading(false) },
            onFullscreenChanged = { shown -> onWebFullscreenChanged(shown) },
            onError = { reason -> announceWebError(reason) },
        ).also { web = it }
        host.load(url)
    }

    /**
     * HLS 오류·10초 타임아웃 → `fallbackUrl`을 WebView로 열고 토스트로 알린다.
     *
     * - 폴백은 **액티비티당 한 번**만 한다(오류와 타임아웃이 겹쳐도 토스트·WebView 로드가 두 번 뜨지 않게).
     * - `onStop`/`onDestroy`로 화면을 떠나는 중이면 아무것도 하지 않는다(해제된 플레이어·뷰를 건드리지 않게).
     */
    private fun fallbackToWeb(target: Channel, reason: String) {
        if (isDestroyed || isFinishing) return
        if (usingWebFallback) return
        usingWebFallback = true

        hls?.release()
        hls = null
        contentContainer.removeAllViews()

        val fallbackUrl = target.fallbackWebUrl
        if (fallbackUrl == null) {
            showLoading(false)
            statusText.text = getString(R.string.fallback_no_url)
            statusText.visibility = View.VISIBLE
            if (!fallbackAnnounced) {
                fallbackAnnounced = true
                Toast.makeText(this, R.string.fallback_no_url, Toast.LENGTH_LONG).show()
            }
            return
        }

        if (!fallbackAnnounced) {
            fallbackAnnounced = true
            Toast.makeText(
                this,
                getString(R.string.fallback_hls_error) + "\n(" + reason + ")",
                Toast.LENGTH_LONG,
            ).show()
        }
        startWeb(fallbackUrl)
    }

    /** 웹 페이지를 열지 못했을 때는 로딩을 멈추고 한 번만 알린다(빈 화면 방지). */
    private fun announceWebError(reason: String) {
        if (isDestroyed || isFinishing) return
        if (webErrorAnnounced) return
        webErrorAnnounced = true
        showLoading(false)
        statusText.text = getString(R.string.player_web_error)
        statusText.visibility = View.VISIBLE
        Toast.makeText(this, getString(R.string.player_web_error) + "\n(" + reason + ")", Toast.LENGTH_LONG)
            .show()
    }

    // ---------------------------------------------------------------- 화면·뒤로가기

    private fun setFullscreen(enabled: Boolean) {
        isFullscreen = enabled
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            fullscreenButton.setText(R.string.player_fullscreen_exit)
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            fullscreenButton.setText(R.string.player_fullscreen)
        }
    }

    private fun onWebFullscreenChanged(shown: Boolean) {
        if (shown) {
            // 웹 영상 전체화면이 뜨면 시스템 바를 숨긴다(YouTube 등 자체 컨트롤이 종료 버튼을 제공).
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            setFullscreen(isFullscreen)
        }
    }

    private fun handleBack() {
        // 1) 웹 영상 전체화면이 떠 있으면 먼저 닫는다.
        if (web?.hideCustomView() == true) return
        // 2) WebView 히스토리가 있으면 뒤로.
        if (web?.canGoBack() == true) {
            web?.goBack()
            return
        }
        // 3) 아니면 목록으로 돌아간다.
        finish()
    }

    // ---------------------------------------------------------------- 수명주기 정리

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
    }

    override fun onPause() {
        super.onPause()
        web?.pause()
    }

    override fun onResume() {
        super.onResume()
        // 화면으로 돌아오면 이어서 재생한다. (폴백 WebView 상태에서는 WebView만 재개)
        if (usingWebFallback) {
            web?.resume()
        } else {
            hls?.resume()
        }
    }

    override fun onStop() {
        // 화면을 벗어나면 재생을 멈춘다(백그라운드 오디오·메모리 점유 방지).
        // HLS는 10초 감시도 함께 멈춰, 백그라운드에서 폴백이 터지지 않게 한다.
        if (!usingWebFallback) hls?.pause()
        super.onStop()
    }

    override fun onDestroy() {
        // 플레이어/WebView는 여기서 확실히 해제한다. 채널 전환도 이 경로를 지난다.
        hls?.release()
        hls = null
        web?.destroy()
        web = null
        contentContainer.removeAllViews()
        super.onDestroy()
    }

    // ---------------------------------------------------------------- 도우미

    private fun showLoading(visible: Boolean) {
        progress.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) statusText.visibility = View.GONE
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val EXTRA_ID = "channel.id"
        private const val EXTRA_NAME = "channel.name"
        private const val EXTRA_CATEGORY = "channel.category"
        private const val EXTRA_MODE = "channel.mode"
        private const val EXTRA_STREAM_URL = "channel.streamUrl"
        private const val EXTRA_FALLBACK_URL = "channel.fallbackUrl"
        private const val EXTRA_REQUIRES_LOGIN = "channel.requiresLoginHint"
        private const val EXTRA_STATUS = "channel.status"
        private const val EXTRA_NOTE = "channel.note"

        fun intent(context: Context, channel: Channel): Intent =
            Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_ID, channel.id)
                putExtra(EXTRA_NAME, channel.name)
                putExtra(EXTRA_CATEGORY, channel.category)
                putExtra(EXTRA_MODE, channel.mode.name)
                putExtra(EXTRA_STREAM_URL, channel.streamUrl)
                putExtra(EXTRA_FALLBACK_URL, channel.fallbackUrl)
                putExtra(EXTRA_REQUIRES_LOGIN, channel.requiresLoginHint)
                putExtra(EXTRA_STATUS, channel.status.name)
                putExtra(EXTRA_NOTE, channel.note)
            }

        /** 인텐트에서 채널을 복원한다. 필수 값이 없으면 null. */
        fun channelFromIntent(intent: Intent): Channel? {
            val id = intent.getStringExtra(EXTRA_ID) ?: return null
            val streamUrl = intent.getStringExtra(EXTRA_STREAM_URL) ?: return null
            val mode = intent.getStringExtra(EXTRA_MODE)?.let {
                runCatching { ChannelMode.valueOf(it) }.getOrNull()
            } ?: return null
            return Channel(
                id = id,
                name = intent.getStringExtra(EXTRA_NAME) ?: id,
                category = intent.getStringExtra(EXTRA_CATEGORY) ?: "기타",
                mode = mode,
                streamUrl = streamUrl,
                fallbackUrl = intent.getStringExtra(EXTRA_FALLBACK_URL),
                fallbackMode = ChannelMode.WEBVIEW,
                requiresLoginHint = intent.getBooleanExtra(EXTRA_REQUIRES_LOGIN, false),
                status = intent.getStringExtra(EXTRA_STATUS)?.let {
                    runCatching { ChannelStatus.valueOf(it) }.getOrNull()
                } ?: ChannelStatus.OK,
                lastChecked = null,
                note = intent.getStringExtra(EXTRA_NOTE),
            )
        }
    }
}
