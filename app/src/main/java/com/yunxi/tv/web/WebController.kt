package com.yunxi.tv.web

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.yunxi.tv.BuildConfig
import com.yunxi.tv.model.WebPrefs
import com.yunxi.tv.util.desktopViewportWidthDp
import java.util.Locale

/**
 * Bridge exposed to the injected script. Methods are called on a WebView
 * background thread, so reads are volatile and callbacks are posted to main.
 */
class YunxiWebBridge internal constructor(private val controller: WebController) {
    @JavascriptInterface
    fun isAutoFullscreenEnabled(): Boolean = controller.isAutoFullscreenEnabled()

    @JavascriptInterface
    fun isDesktopMode(): Boolean = controller.isDesktopMode()

    /** Actual CSS width for desktop-mode layout on this device (phone/tablet/TV vary). */
    @JavascriptInterface
    fun getDesktopViewportWidth(): Int = controller.desktopViewportWidth()

    @JavascriptInterface
    fun onFullscreenState(active: Boolean) = controller.onJsFullscreenState(active)
}

class WebController(
    private val host: Activity,
    private val webView: WebView,
    private val viewportWidthPx: () -> Int,
    private val listener: Listener
) {
    interface Listener {
        fun onWebLoading(url: String)
        fun onWebFinished(url: String, title: String?)
        fun onWebFailed(title: String, detail: String)
        fun onFullscreenChanged(active: Boolean)
        /** An HLS playlist request seen inside the current web page. */
        fun onWebStreamFound(url: String, headers: Map<String, String>)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var active = false
    @Volatile
    private var prefs: WebPrefs? = null
    private var documentStartSupported = false
    private var scriptHandler: ScriptHandler? = null
    private var pageFailed = false
    private var lastRequestedUrl: String? = null
    private var pageLoading = false
    private var usableNotified = false
    private val sniffedStreams = LinkedHashSet<String>()
    private var loadingToken = 0
    private var loadingTimeout: Runnable? = null

    init {
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)
        configureWebView()
        installDocumentStartScript()
        webView.addJavascriptInterface(YunxiWebBridge(this), "YunxiNative")
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.setBackgroundColor(Color.BLACK)
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false
        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.javaScriptCanOpenWindowsAutomatically = true
        s.setSupportMultipleWindows(false)
        s.loadsImagesAutomatically = true
        s.mediaPlaybackRequiresUserGesture = false
        @Suppress("DEPRECATION")
        s.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        s.allowFileAccess = false
        s.allowContentAccess = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.textZoom = 100
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.safeBrowsingEnabled = true
        @Suppress("DEPRECATION")
        s.setGeolocationEnabled(false)
        s.userAgentString = MOBILE_USER_AGENT
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                if (active) {
                    runCatching { maybeSniffStream(request.url?.toString().orEmpty(), request.requestHeaders) }
                }
                return null
            }

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme?.lowercase(Locale.US) ?: return true
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (!active || url.isNullOrBlank() || url == "about:blank") return
                android.util.Log.i("YunxiWeb", "started $url")
                pageFailed = false
                usableNotified = false
                pageLoading = true
                val token = ++loadingToken
                loadingTimeout?.let { mainHandler.removeCallbacks(it) }
                val timeoutTask = Runnable {
                    // Some rich portal pages keep long-polling/analytics requests
                    // open forever and never deliver onPageFinished. Do not let the
                    // loading card cover an already usable page indefinitely.
                    if (active && pageLoading && token == loadingToken) {
                        pageLoading = false
                        loadingTimeout = null
                        listener.onWebFinished(lastRequestedUrl.orEmpty(), view.title)
                    }
                }
                loadingTimeout = timeoutTask
                mainHandler.postDelayed(timeoutTask, PAGE_LOADING_TIMEOUT_MS)
                listener.onFullscreenChanged(false)
                listener.onWebLoading(url)
            }

            /**
             * Chromium 66 (TCL TV) can wait a long time before onPageFinished
             * because ads/trackers keep loading. The first committed frame is
             * already usable: dismiss our loading card and inject the fallback
             * fullscreen script here instead of waiting for every resource.
             */
            override fun onPageCommitVisible(view: WebView, url: String?) {
                if (!active || url.isNullOrBlank() || url == "about:blank" || pageFailed) return
                android.util.Log.i("YunxiWeb", "commitVisible $url")
                if (!documentStartSupported) view.evaluateJavascript(YUNXI_WEB_SCRIPT, null)
                notifyPageUsable(view, url)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (!active || url.isNullOrBlank() || url == "about:blank") return
                android.util.Log.i("YunxiWeb", "finished $url")
                if (!documentStartSupported) {
                    // Fallback for older WebView versions: inject into the top
                    // document after load. Cross-origin frames may not auto-enlarge.
                    view.evaluateJavascript(YUNXI_WEB_SCRIPT, null)
                }
                if (!pageFailed) notifyPageUsable(view, url)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (!active || !request.isForMainFrame) return
                pageFailed = true
                pageLoading = false
                cancelLoadingTimeout()
                listener.onFullscreenChanged(false)
                val code = error.errorCode
                val description = error.description?.toString().orEmpty()
                val title = when (code) {
                    WebViewClient.ERROR_HOST_LOOKUP -> "找不到网页服务器"
                    WebViewClient.ERROR_CONNECT -> "无法连接到网页"
                    WebViewClient.ERROR_TIMEOUT -> "网页加载超时"
                    WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> "网页安全连接失败"
                    WebViewClient.ERROR_REDIRECT_LOOP -> "网页重定向次数过多"
                    WebViewClient.ERROR_UNSUPPORTED_SCHEME -> "不支持的网页协议"
                    WebViewClient.ERROR_BAD_URL -> "网页地址格式不正确"
                    else -> "网页打开失败"
                }
                val detail = buildString {
                    append(description.ifBlank { "请检查网络连接或网页地址" })
                    append("（错误码 ")
                    append(code)
                    append("）")
                }
                listener.onWebFailed(title, detail)
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse
            ) {
                if (!active || !request.isForMainFrame) return
                val code = errorResponse.statusCode
                if (code < 400) return
                pageFailed = true
                pageLoading = false
                cancelLoadingTimeout()
                listener.onFullscreenChanged(false)
                val reason = errorResponse.reasonPhrase.orEmpty()
                listener.onWebFailed(
                    "网页返回错误（HTTP $code）",
                    buildString {
                        append(if (reason.isNotBlank()) reason else "服务器拒绝了请求")
                        append("。请检查网页地址，或稍后重试。")
                    }
                )
            }

            override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: android.net.http.SslError) {
                handler.cancel()
                if (!active) return
                val failingHost = runCatching { Uri.parse(error.url).host }.getOrNull()
                val currentHost = runCatching { Uri.parse(view.url.orEmpty()).host }.getOrNull()
                // Only replace the whole page with an error if the main document
                // itself failed; broken subresources are simply blocked.
                if (failingHost.isNullOrBlank() || currentHost == null || failingHost == currentHost) {
                    pageFailed = true
                    pageLoading = false
                    cancelLoadingTimeout()
                    listener.onFullscreenChanged(false)
                    listener.onWebFailed(
                        "网页证书不受信任",
                        "为保护你的连接，已停止加载这个网页（SSL 错误 ${error.primaryError}）。"
                    )
                }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                // A TV/web viewer does not need camera or microphone access.
                request.deny()
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback
            ) {
                callback.invoke(origin, false, false)
            }
        }
    }

    private fun installDocumentStartScript() {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            documentStartSupported = false
            return
        }
        try {
            scriptHandler = WebViewCompat.addDocumentStartJavaScript(webView, YUNXI_WEB_SCRIPT, setOf("*"))
            documentStartSupported = true
        } catch (t: Throwable) {
            android.util.Log.w("YunxiWeb", "Document-start script unavailable", t)
            documentStartSupported = false
        }
    }

    fun load(url: String, webPrefs: WebPrefs) {
        active = true
        pageFailed = false
        synchronized(sniffedStreams) { sniffedStreams.clear() }
        lastRequestedUrl = url
        prefs = webPrefs
        applyPreferences(webPrefs)
        webView.loadUrl(url)
    }

    fun reload() {
        val url = lastRequestedUrl ?: return
        active = true
        pageFailed = false
        synchronized(sniffedStreams) { sniffedStreams.clear() }
        prefs?.let { applyPreferences(it) }
        webView.loadUrl(url)
    }

    private fun applyPreferences(p: WebPrefs) {
        val s = webView.settings
        s.userAgentString = if (p.desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
        // Desktop pages get a viewport width equal to the real device width in
        // dp (injected by the JS meta viewport), so 100% zoom fits the screen.
        // Do not force a fixed 1280px layout and shrink phones by 28-60%.
        webView.setInitialScale(if (p.desktopMode) 100 else 0)
    }

    private fun cancelLoadingTimeout() {
        loadingTimeout?.let { mainHandler.removeCallbacks(it) }
        loadingTimeout = null
    }

    private fun maybeSniffStream(url: String, requestHeaders: Map<String, String>?) {
        if (!active || url.isBlank()) return
        val path = url.substringBefore('#').substringBefore('?').lowercase(Locale.US)
        if (!path.endsWith(".m3u8") && !path.endsWith(".m3u")) return
        val added = synchronized(sniffedStreams) { sniffedStreams.add(url) }
        if (!added) return
        val headers = HashMap<String, String>()
        requestHeaders?.let { for ((k, v) in it) if (k.isNotBlank() && v.isNotBlank()) headers[k] = v }
        mainHandler.post {
            if (active) listener.onWebStreamFound(url, headers)
        }
    }

    private fun notifyPageUsable(view: WebView, url: String) {
        if (!active || pageFailed || usableNotified) return
        usableNotified = true
        android.util.Log.i("YunxiWeb", "usable $url")
        cancelLoadingTimeout()
        pageLoading = false
        listener.onWebFinished(url, view.title)
        view.evaluateJavascript("window.__yunxiAutoSync && window.__yunxiAutoSync();", null)
    }

    /** Used by the configurable remote scroll-wheel keys (8/0 by default). */
    fun scrollBy(pixels: Int) {
        if (!active || pixels == 0) return
        webView.evaluateJavascript(
            "(function(){try{window.scrollBy(0,$pixels);}catch(e){}})();",
            null
        )
    }

    fun stop() {
        if (!active) return
        active = false
        pageFailed = false
        pageLoading = false
        loadingToken++
        cancelLoadingTimeout()
        lastRequestedUrl = null
        prefs = null
        synchronized(sniffedStreams) { sniffedStreams.clear() }
        webView.stopLoading()
        runCatching { webView.loadUrl("about:blank") }
        mainHandler.post { listener.onFullscreenChanged(false) }
    }

    fun pauseHost() {
        webView.onPause()
        if (active) {
            webView.evaluateJavascript(
                "(function(){try{var m=document.querySelectorAll('video,audio');" +
                    "for(var i=0;i<m.length;i++){try{m[i].pause();}catch(e){}}}catch(e){}})();",
                null
            )
        }
    }

    fun resumeHost() {
        webView.onResume()
    }

    /** Called after the per-page settings dialog is saved. */
    fun applyEditedPreferences(newPrefs: WebPrefs, modeChanged: Boolean) {
        val old = prefs
        prefs = newPrefs
        if (old?.desktopMode != newPrefs.desktopMode || modeChanged) {
            reload()
        } else {
            webView.evaluateJavascript("window.__yunxiAutoSync && window.__yunxiAutoSync();", null)
        }
    }

    fun canGoBack(): Boolean = active && webView.canGoBack()

    fun goBack(): Boolean {
        if (!canGoBack()) return false
        webView.goBack()
        return true
    }

    fun destroy() {
        active = false
        webView.stopLoading()
        runCatching { webView.destroy() }
        scriptHandler = null
    }

    internal fun isAutoFullscreenEnabled(): Boolean = active && prefs?.autoFullscreen == true

    internal fun isDesktopMode(): Boolean = active && prefs?.desktopMode == true

    internal fun desktopViewportWidth(): Int {
        val metrics = host.resources.displayMetrics
        val widthPx = viewportWidthPx().takeIf { it > 0 } ?: metrics.widthPixels
        return desktopViewportWidthDp(widthPx, metrics.density)
    }

    internal fun onJsFullscreenState(isActive: Boolean) {
        mainHandler.post {
            if (active) listener.onFullscreenChanged(isActive)
        }
    }

    companion object {
        private const val PAGE_LOADING_TIMEOUT_MS = 7000L
        const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    }
}
