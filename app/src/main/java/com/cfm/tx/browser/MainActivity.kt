package com.cfm.tx.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.cfm.tx.browser.ui.BrowserScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent { BrowserScreen() }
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
