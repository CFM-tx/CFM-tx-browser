package com.cfm.tx.browser

import android.app.Application
import android.content.Context
import com.cfm.tx.browser.api.AiClient
import com.cfm.tx.browser.api.AiTaskRunner
import com.cfm.tx.browser.data.AiSettings
import com.cfm.tx.browser.data.Store
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.web.TabsController

class BrowserApp : Application() {
    lateinit var store: Store
    lateinit var tabs: TabsController
    lateinit var ai: AiSettings
    lateinit var aiClient: AiClient
    lateinit var aiTask: AiTaskRunner
    var activity: MainActivity? = null

    override fun onCreate() {
        super.onCreate()
        com.cfm.tx.browser.AppLog.init(this)
        store = Store(this)
        tabs = TabsController(this, store)
        ai = AiSettings(this)
        aiClient = AiClient(ai)
        aiTask = AiTaskRunner(this)
        tabs.newTab()
        com.cfm.tx.browser.ui.Haptics.level = store.hapticLevel.value
        applyTheme()
    }

    /** 跟随系统或手动指定，最终只落到一个开关：C.light */
    fun applyTheme(systemNight: Boolean = isSystemNight()) {
        C.light = when (store.themeMode.value) {
            1 -> false
            2 -> true
            else -> !systemNight
        }
        tabs.applyPageTheme()
    }

    private fun isSystemNight(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
}

val Context.browserApp: BrowserApp
    get() = applicationContext as BrowserApp
