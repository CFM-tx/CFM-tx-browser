package com.cfm.tx.browser.web

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.cfm.tx.browser.data.SearchEngine
import com.cfm.tx.browser.data.Store
import com.cfm.tx.browser.ui.theme.C
import java.net.URLEncoder

private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

/** 长按网页拿到的命中信息：链接 / 图片 / 选中的文字 */
data class HitInfo(val kind: String, val url: String?, val text: String?)

/** 一个标签页：WebView 实例 + 供 Compose 读的状态 */
class Tab(val id: Long, val web: WebView, val incognito: Boolean = false) {
    var title by mutableStateOf("")
    var url by mutableStateOf("")
    var loading by mutableStateOf(false)
    var progress by mutableIntStateOf(0)
    var error by mutableStateOf<String?>(null)
    var errorCode by mutableIntStateOf(0)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)

    /** 页面里嗅到的视频直链（mp4/m3u8/webm/mkv），给内置播放器用 */
    var media by mutableStateOf<List<String>>(emptyList())

    fun addMedia(urls: List<String>) {
        if (urls.isEmpty()) return
        val merged = LinkedHashSet(media)
        urls.forEach { if (it.startsWith("http")) merged.add(it) }
        if (merged.size != media.size) media = merged.toList().takeLast(8)
    }

    /** 侧滑预览用的缩略图，页面加载完时拍一张 */
    var thumb: android.graphics.Bitmap? = null

    val blank: Boolean get() = url.isBlank()
    val displayTitle: String get() = title.ifBlank { url.substringAfter("://").substringBefore('/') }.ifBlank { "新建标签页" }
}

/**
 * 标签管理：每个标签一个真实 WebView（保留滚动位置、登录态、表单内容），
 * 切换标签只是把对应 View 挂到容器上。
 */
class TabsController(
    private val ctx: Context,
    private val store: Store,
) {
    val tabs = mutableStateListOf<Tab>()
    var activeId by mutableLongStateOf(0L)
    var newWindowRequest by mutableStateOf<Tab?>(null)

    /** 长按网页的回调，由界面层接手出浮层 */
    var onLongPress: ((HitInfo) -> Unit)? = null

    /** 网页里的播放器开始播时回调，界面层直接换成内置播放器 */
    var onOpenVideo: ((String) -> Unit)? = null
    private var seq = 1L

    fun active(): Tab? = tabs.firstOrNull { it.id == activeId } ?: tabs.firstOrNull()

    fun newTab(url: String? = null, activate: Boolean = true, incognito: Boolean = false): Tab {
        val web = createWebView()
        val tab = Tab(++seq, web, incognito)
        attachClients(tab)
        tabs.add(tab)
        if (activate) activeId = tab.id
        if (!url.isNullOrBlank()) web.loadUrl(url)
        return tab
    }

    fun closeTab(tab: Tab) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        tabs.removeAt(index)
        tab.web.stopLoading()
        tab.web.loadUrl("about:blank")
        tab.web.destroy()
        if (tabs.isEmpty()) {
            newTab()
        } else if (activeId == tab.id) {
            activeId = tabs[(index - 1).coerceAtLeast(0)].id
        }
    }

    fun select(id: Long) {
        activeId = id
    }

    /** 地址栏提交：可能是网址，也可能是搜索词 */
    fun loadInActive(input: String) {
        val target = normalizeInput(input, store.engine.value)
        val tab = active() ?: newTab()
        tab.web.loadUrl(target)
    }

    fun reload(tab: Tab) {
        if (tab.error != null) {
            tab.error = null
            tab.web.reload()
        } else if (tab.blank) {
            // 空白页不需要刷新
        } else {
            tab.web.reload()
        }
    }

    /** 桌面版 / 手机版 UA 切换后，所有标签同步生效 */
    fun applyUserAgent() {
        val desktop = store.desktopUa.value
        tabs.forEach { tab ->
            val s = tab.web.settings
            s.userAgentString = if (desktop) DESKTOP_UA else null
            tab.web.reload()
        }
    }

    /** 页面缩放：只改文字大小，不动布局，站点排版不会被撑坏 */
    fun applyZoom(percent: Int) {
        tabs.forEach { it.web.settings.textZoom = percent }
    }

    /** 网页底色跟主题走：浅色模式下别留一圈黑边 */
    fun applyPageTheme() {
        val color = if (C.light) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#08080A")
        tabs.forEach { it.web.setBackgroundColor(color) }
    }

    fun applyDarkMode() {
        // 浅色模式下不强制反色，否则页面一片发灰，跟界面互相打架
        val on = store.forceDark.value && !C.light
        tabs.forEach { tab ->
            val s = tab.web.settings
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(s, on)
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(
                    s,
                    if (on) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF,
                )
            }
            tab.web.reload()
        }
    }

    /** 只清缓存，不动 Cookie 和登录态 */
    fun clearCacheOnly() {
        WebView(ctx).clearCache(true)
        tabs.forEach { it.web.clearCache(true) }
        runCatching { ctx.cacheDir.deleteRecursively() }
    }

    /** 关掉所有标签，留一个新的起始页 */
    fun closeAll() {
        tabs.toList().forEach { tab ->
            tab.web.stopLoading()
            tab.web.loadUrl("about:blank")
            tab.web.destroy()
        }
        tabs.clear()
        newTab()
    }

    fun clearBrowsingData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebView(ctx).clearCache(true)
        WebView(ctx).clearHistory()
        tabs.forEach { it.web.clearCache(true) }
    }

    // ---------------- 内部 ----------------

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(): WebView {
        val web = WebView(ctx)
        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            setSupportZoom(true)
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_DEFAULT
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            if (store.desktopUa.value) userAgentString = DESKTOP_UA
            textZoom = store.pageZoom.value
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(this, store.forceDark.value && !C.light)
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(
                    this,
                    if (store.forceDark.value && !C.light) WebSettingsCompat.FORCE_DARK_ON else WebSettingsCompat.FORCE_DARK_OFF,
                )
            }
        }
        web.setBackgroundColor(if (C.light) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#08080A"))
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.setDownloadListener(downloadListener)
        web.addJavascriptInterface(object {
            @android.webkit.JavascriptInterface
            fun openVideo(url: String) {
                web.post { onOpenVideo?.invoke(url.orEmpty()) }
            }
        }, "HimiNative")
        web.setOnLongClickListener {
            val hit = web.hitTestResult
            val extra = hit.extra?.trim().orEmpty()
            val info = when (hit.type) {
                // 输入框、普通文字都交给 WebView 自己：长按选择文字、复制、全选
                WebView.HitTestResult.EDIT_TEXT_TYPE -> return@setOnLongClickListener false
                WebView.HitTestResult.IMAGE_TYPE -> HitInfo("image", extra, null)
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE ->
                    if (isImageUrl(extra)) HitInfo("image", extra, null) else HitInfo("link", extra, null)
                WebView.HitTestResult.SRC_ANCHOR_TYPE ->
                    if (isMediaUrl(extra)) HitInfo("video", extra, null) else HitInfo("link", extra, null)
                // 10/11 是 WebView 里视频元素的命中类型，公开常量在部分 SDK 上取不到，用数值判断
                10, 11 -> if (isMediaUrl(extra) || extra.startsWith("http")) {
                    HitInfo("video", extra, null)
                } else {
                    HitInfo("none", null, null)
                }
                else -> HitInfo("none", null, null)
            }
            if (info.kind == "none") {
                // 没命中链接/图片/视频：不拦，让网页自己的长按选择与复制菜单出来
                return@setOnLongClickListener false
            }
            onLongPress?.invoke(info)
            true
        }
        return web
    }

    private fun attachClients(tab: Tab) {
        val web = tab.web
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme?.lowercase().orEmpty()
                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "file" ||
                    scheme == "content" || scheme == "data" || scheme == "blob"
                ) {
                    return false
                }
                // intent://、mailto:、tel:、tg:// 之类交给系统处理
                return try {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                    true
                } catch (e: Exception) {
                    Toast.makeText(ctx, "没有能打开这种链接的应用", Toast.LENGTH_SHORT).show()
                    true
                }
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): android.webkit.WebResourceResponse? {
                val u = request.url.toString()
                if (isMediaUrl(u)) tab.addMedia(listOf(u))
                return null
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                tab.media = emptyList()
                tab.url = url.orEmpty()
                tab.loading = true
                tab.error = null
                tab.errorCode = 0
                tab.canBack = view.canGoBack()
                tab.canForward = view.canGoForward()
            }

            override fun onPageFinished(view: WebView, url: String?) {
                tab.loading = false
                tab.url = view.url ?: url.orEmpty()
                tab.title = view.title.orEmpty()
                tab.canBack = view.canGoBack()
                tab.canForward = view.canGoForward()
                if (!tab.incognito && !tab.url.startsWith("about:")) store.addHistory(tab.title, tab.url)
                view.post { tab.thumb = com.cfm.tx.browser.web.Thumbs.capture(view) }
                view.evaluateJavascript(TAKEOVER_JS, null)
                view.evaluateJavascript(SNIFF_JS) { raw ->
                    runCatching {
                        if (raw.isBlank() || raw == "null") return@runCatching
                        val arr = org.json.JSONArray(raw)
                        val list = mutableListOf<String>()
                        for (i in 0 until arr.length()) {
                            arr.optString(i).takeIf { it.startsWith("http") }?.let { list.add(it) }
                        }
                        tab.addMedia(list)
                    }
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (!request.isForMainFrame) return
                tab.loading = false
                tab.errorCode = error.errorCode
                tab.error = "${error.description}（错误码 ${error.errorCode}）"
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                tab.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) tab.title = title
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: android.os.Message,
            ): Boolean {
                // target=_blank 之类：开新标签，把新 WebView 交给系统去加载
                val newTab = newTab(null, activate = true)
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                transport.webView = newTab.web
                resultMsg.sendToTarget()
                return true
            }

            override fun onPermissionRequest(request: android.webkit.PermissionRequest) {
                // 自用浏览器不主动索要摄像头/麦克风，直接拒绝，避免站点静默开权限
                request.deny()
            }
        }
    }

    private val downloadListener = DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
        if (url.startsWith("blob:") || url.startsWith("data:")) {
            Toast.makeText(ctx, "这类内嵌下载暂不支持，可长按链接复制到别处", Toast.LENGTH_LONG).show()
            return@DownloadListener
        }
        try {
            val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val request = DownloadManager.Request(Uri.parse(url))
                .setMimeType(mimeType)
                .addRequestHeader("User-Agent", userAgent)
                .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url).orEmpty())
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    "${store.downloadDir.value.ifBlank { "HIMI" }}/$name",
                )
            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            Toast.makeText(ctx, "开始下载：$name", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(ctx, "下载失败：${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}

/** 地址栏输入 → 可加载的 URL：认域名就补协议，认不出来就当搜索词 */
fun normalizeInput(raw: String, engine: SearchEngine): String {
    val input = raw.trim()
    if (input.isEmpty()) return "about:blank"
    val lower = input.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://") || lower.startsWith("about:") ||
        lower.startsWith("file:") || lower.startsWith("content:") || lower.startsWith("view-source:")
    ) return input
    if (input.startsWith("//")) return "https:$input"
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(input)) return input

    val hasSpace = input.any { it.isWhitespace() }
    val hostPart = input.substringBefore('/').substringBefore('?').substringBefore(':')
    val looksHost = !hasSpace && (
        input.contains('.') || hostPart == "localhost" || Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(hostPart)
        )
    if (!looksHost) {
        return engine.template.format(URLEncoder.encode(input, "UTF-8"))
    }
    val scheme = if (looksPrivate(hostPart)) "http://" else "https://"
    return scheme + input
}

/** 局域网/本机地址优先走 http，避免自建服务被 https 撞死 */
fun looksPrivate(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h == "127.0.0.1" || h == "::1") return true
    if (h.endsWith(".local") || h.endsWith(".lan") || h.endsWith(".localdomain")) return true
    val m = Regex("^(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})$").find(h) ?: return false
    val a = m.groupValues[1].toIntOrNull() ?: return false
    val b = m.groupValues[2].toIntOrNull() ?: return false
    return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31) || a == 127
}

/** 页面里现成的 <video> 源（含 blob 之外的直链），页面自己的播放器加载完才有值 */
/**
 * 页面里只要有 video 开始播放，就暂停网页那一份并通知 App，
 * 统一交给内置播放器（Media3）。网页内全屏接管时用 window.__himiAllowInline 放行。
 */
private const val TAKEOVER_JS = """
(function(){
  try {
    if (window.__himiTakeover) return 'ok';
    window.__himiTakeover = 1;
    document.addEventListener('play', function(e){
      try {
        var v = e.target;
        if (!v || v.tagName !== 'VIDEO') return;
        if (window.__himiAllowInline) return;
        try { v.pause(); } catch(x){}
        var src = v.currentSrc || v.src || '';
        if (window.HimiNative && window.HimiNative.openVideo) window.HimiNative.openVideo(src);
      } catch(x){}
    }, true);
    return 'ok';
  } catch (e) { return 'err'; }
})()
"""

private const val SNIFF_JS = """
(function(){
  try {
    var out = [];
    var vs = document.querySelectorAll('video');
    for (var i = 0; i < vs.length; i++) {
      var v = vs[i];
      var src = v.currentSrc || v.src || '';
      if (src && src.indexOf('http') === 0) out.push(src);
      var sources = v.querySelectorAll('source');
      for (var j = 0; j < sources.length; j++) {
        var s2 = sources[j].src || '';
        if (s2 && s2.indexOf('http') === 0) out.push(s2);
      }
    }
    return out;
  } catch (e) { return '[]'; }
})()
"""

/** 长按命中的是不是图片地址 */
internal fun isImageUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") ||
        path.endsWith(".webp") || path.endsWith(".gif") || path.endsWith(".bmp") ||
        url.startsWith("data:image/")
}

/** 资源请求里能认出是视频的：按扩展名判断，避免把普通接口当视频 */
internal fun isMediaUrl(url: String): Boolean {
    val path = url.substringBefore('?').lowercase()
    return path.endsWith(".mp4") || path.endsWith(".m3u8") || path.endsWith(".webm") ||
        path.endsWith(".mkv") || path.endsWith(".m4v") || path.endsWith(".mpd")
}
