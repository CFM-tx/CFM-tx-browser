package com.cfm.tx.browser

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.cfm.tx.browser.ui.BrowserScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        (application as BrowserApp).activity = this
        (application as BrowserApp).applyTheme()
        handleIntent(intent)
        setContent {
            // 读一下状态，主题切换时整棵树重组
            com.cfm.tx.browser.ui.theme.C.light
            val light = com.cfm.tx.browser.ui.theme.C.light
            val scheme = if (light) {
                androidx.compose.material3.lightColorScheme(
                    primary = androidx.compose.ui.graphics.Color(0xFF0A84FF),
                    background = androidx.compose.ui.graphics.Color(0xFFF4F4F7),
                    surface = androidx.compose.ui.graphics.Color(0xFFFBFBFD),
                    onBackground = androidx.compose.ui.graphics.Color(0xFF141416),
                    onSurface = androidx.compose.ui.graphics.Color(0xFF141416),
                )
            } else {
                androidx.compose.material3.darkColorScheme(
                    primary = androidx.compose.ui.graphics.Color(0xFF0A84FF),
                    background = androidx.compose.ui.graphics.Color(0xFF08080A),
                    surface = androidx.compose.ui.graphics.Color(0xFF121216),
                    onBackground = androidx.compose.ui.graphics.Color(0xFFF5F6F8),
                    onSurface = androidx.compose.ui.graphics.Color(0xFFF5F6F8),
                )
            }
            androidx.compose.material3.MaterialTheme(colorScheme = scheme) {
                BrowserScreen()
            }
        }

        applyBarIcons()

        // 开了「每天自动换」就在启动时拉一张，失败保留旧壁纸
        lifecycleScope.launch {
            val app = application as BrowserApp
            com.cfm.tx.browser.data.WallpaperRepo.autoRefreshIfNeeded(this@MainActivity, app.store)
        }
    }

    /**
     * 把屏幕左右两侧一条窄带从系统返回手势里让出来，交给网页容器做侧滑回退。
     * 只在上网界面开启；进了设置、播放器这些全屏页就还回去，系统手势照常用。
     */
    fun setEdgeGestureExclusion(on: Boolean) {
        val decor = window.decorView
        decor.post {
            if (!on) {
                decor.systemGestureExclusionRects = emptyList()
                return@post
            }
            val w = decor.width
            val h = decor.height
            if (w <= 0 || h <= 0) return@post
            val edge = (22 * resources.displayMetrics.density).toInt()
            decor.systemGestureExclusionRects = listOf(
                Rect(0, 0, edge, h),
                Rect(w - edge, 0, w, h),
            )
        }
    }

    /** 状态栏图标跟主题走：浅色底配深色图标 */
    fun applyBarIcons() {
        val light = com.cfm.tx.browser.ui.theme.C.light
        val insets = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        insets.isAppearanceLightStatusBars = light
        insets.isAppearanceLightNavigationBars = light
        window.decorView.setBackgroundColor(
            if (light) android.graphics.Color.parseColor("#F4F4F7") else android.graphics.Color.parseColor("#08080A"),
        )
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        (application as BrowserApp).applyTheme()
        applyBarIcons()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** 从别的应用点链接/分享文本进来时，开新标签打开 */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val app = applicationContext as BrowserApp
        val url = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            else -> null
        }
        if (url.isNullOrBlank()) return
        val target = if (url.startsWith("http")) url else com.cfm.tx.browser.web.normalizeInput(url, app.store.engine.value)
        app.tabs.newTab(target)
    }
}
