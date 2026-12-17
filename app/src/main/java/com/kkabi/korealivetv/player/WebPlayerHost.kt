package com.kkabi.korealivetv.player

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout

/**
 * `mode: "webview"` 채널용 WebView.
 *
 * - JS·DOM storage·미디어 자동 재생·쿠키 허용 (AI/TECHNICAL.md §2)
 * - 영상 전체화면은 [WebChromeClient.onShowCustomView]로 [fullscreenHost]에 덧붙인다.
 * - [destroy]는 커스텀 뷰 해제 → 부모에서 분리 → `about:blank` → `destroy()` 순서.
 */
class WebPlayerHost(
    private val context: Context,
    private val container: FrameLayout,
    private val fullscreenHost: FrameLayout,
    private val onProgress: (Int) -> Unit = {},
    private val onPageFinished: () -> Unit = {},
    private val onFullscreenChanged: (Boolean) -> Unit = {},
    /** 메인 페이지를 열지 못했을 때(네트워크 오류·HTTP 4xx/5xx). 사유 문자열을 넘긴다. */
    private val onError: (String) -> Unit = {},
) {
    private var webView: WebView? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    /** [url]을 연다. 이미 WebView가 있으면 그 안에서 이동한다(같은 액티비티에서 폴백 전환 시). */
    @SuppressLint("SetJavaScriptEnabled")
    fun load(url: String) {
        val existing = webView
        if (existing != null) {
            existing.loadUrl(url)
            return
        }
        val view = WebView(context).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                loadsImagesAutomatically = true
                mediaPlaybackRequiresUserGesture = false
                // --- 보안 하드닝 (1단계 검수 반영) ---
                // 방송사 페이지는 로컬 파일을 읽을 필요가 없다. file://·content:// 접근을 끈다.
                allowFileAccess = false
                allowContentAccess = false
                // https 페이지 안의 http 이미지·영상만 허용한다(스크립트는 차단 유지).
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setGeolocationEnabled(false)
                setSupportMultipleWindows(false)
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            webChromeClient = HostChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    onProgress(100)
                    onPageFinished()
                }

                // 하위 리소스(광고·이미지) 실패는 무시하고, 메인 페이지 실패만 알린다.
                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        onError("${error?.description ?: ""}(${error?.errorCode ?: -1})")
                    }
                }

                override fun onReceivedHttpError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    errorResponse: WebResourceResponse?,
                ) {
                    val code = errorResponse?.statusCode ?: 0
                    if (request?.isForMainFrame == true && code >= 400) onError("HTTP $code")
                }
            }
            isVerticalScrollBarEnabled = true
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
        webView = view
        container.addView(view)
        view.loadUrl(url)
    }

    /** 뒤로가기 한 번을 WebView가 처리했는지. */
    fun canGoBack(): Boolean = webView?.canGoBack() == true

    fun goBack() {
        webView?.goBack()
    }

    /** 네이티브 영상 전체화면(예: YouTube 라이브)이 떠 있는지. */
    val isCustomViewShown: Boolean get() = customView != null

    /** 떠 있는 영상 전체화면을 닫는다. 닫았으면 true. */
    fun hideCustomView(): Boolean {
        val shown = customView != null
        if (shown) {
            removeCustomView()
        }
        return shown
    }

    fun pause() {
        webView?.onPause()
        webView?.pauseTimers()
    }

    fun resume() {
        webView?.onResume()
        webView?.resumeTimers()
    }

    /** 화면을 떠날 때 반드시 호출한다(메모리 누수·백그라운드 재생 방지). */
    fun destroy() {
        removeCustomView()
        val view = webView
        webView = null
        if (view != null) {
            (view.parent as? ViewGroup)?.removeView(view)
            runCatching {
                view.stopLoading()
                view.loadUrl("about:blank")
                view.removeAllViews()
                view.destroy()
            }.onFailure { Log.w(TAG, "WebView destroy 중 오류", it) }
        }
        runCatching { CookieManager.getInstance().flush() }
        Log.i(TAG, "WebView destroyed")
    }

    private fun removeCustomView() {
        customView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        runCatching { onFullscreenChanged(false) }
    }

    private inner class HostChromeClient : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            onProgress(newProgress)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (view == null) return
            if (customView != null) {
                // 이미 전체화면이 떠 있으면 새 요청은 무시하고 원래 콜백을 닫는다.
                callback?.onCustomViewHidden()
                return
            }
            customView = view
            customViewCallback = callback
            fullscreenHost.addView(
                view,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                ),
            )
            onFullscreenChanged(true)
        }

        override fun onHideCustomView() {
            removeCustomView()
        }
    }

    companion object {
        private const val TAG = "WebPlayerHost"
    }
}
