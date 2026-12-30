package com.cfm.tx.browser

import android.app.Application
import android.content.Context
import com.cfm.tx.browser.api.AiClient
import com.cfm.tx.browser.data.AiSettings
import com.cfm.tx.browser.data.Store
import com.cfm.tx.browser.web.TabsController

class BrowserApp : Application() {
    lateinit var store: Store
    lateinit var tabs: TabsController
    lateinit var ai: AiSettings
    lateinit var aiClient: AiClient

    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        tabs = TabsController(this, store)
        ai = AiSettings(this)
        aiClient = AiClient(ai)
        tabs.newTab()
    }
}

val Context.browserApp: BrowserApp
    get() = applicationContext as BrowserApp
