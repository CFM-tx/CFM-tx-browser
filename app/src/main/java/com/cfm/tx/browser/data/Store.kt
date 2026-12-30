package com.cfm.tx.browser.data

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.mutableStateOf
import org.json.JSONArray
import org.json.JSONObject
import com.cfm.tx.browser.logW

data class LinkItem(val title: String, val url: String, val time: Long = 0L)

enum class SearchEngine(val id: String, val label: String, val template: String) {
    BING("bing", "必应", "https://cn.bing.com/search?q=%s"),
    BAIDU("baidu", "百度", "https://www.baidu.com/s?wd=%s"),
    GOOGLE("google", "Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("ddg", "DuckDuckGo", "https://duckduckgo.com/?q=%s");

    companion object {
        fun of(id: String?): SearchEngine = entries.firstOrNull { it.id == id } ?: BING
    }
}

/** 系统当前是不是深色：Store 建得比 applyTheme 早，这里自己判断一次 */
private fun isNightUi(ctx: Context): Boolean =
    (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES

/** 收藏、历史、偏好：全部落在 SharedPreferences，可用状态供 Compose 直接读 */
class Store(ctx: Context) {

    private val sp = ctx.getSharedPreferences("browser_prefs", Context.MODE_PRIVATE)

    val engine = mutableStateOf(SearchEngine.of(sp.getString("engine", SearchEngine.BING.id)))
    val desktopUa = mutableStateOf(sp.getBoolean("desktop_ua", false))
    /**
     * 网页强制深色：独立开关，跟界面明暗无关。
     * 没存过就按系统明暗给个默认，浅色系统一装上不会被反成黑页。
     */
    val forceDark = mutableStateOf(sp.getBoolean("force_dark", isNightUi(ctx)))
    val bookmarks = mutableStateOf(read("bookmarks"))
    val history = mutableStateOf(read("history"))
    val shortcuts = mutableStateOf(loadShortcuts())

    /** 开发者入口：解锁后持久保留，可在开发者页关掉 */
    val devUnlocked = mutableStateOf(sp.getBoolean("dev_unlocked", false))

    fun setDevUnlocked(on: Boolean) {
        devUnlocked.value = on
        sp.edit().putBoolean("dev_unlocked", on).apply()
    }

    /** 0 跟随系统 / 1 浅色 / 2 深色 */
    val themeMode = mutableStateOf(sp.getInt("theme_mode", 0))

    /** 下载子目录：落在公共 Download/<名字>/ 下，空则用 HIMI */
    val downloadDir = mutableStateOf(sp.getString("download_dir", "HIMI").orEmpty())

    /** 页面默认缩放百分比：只缩放文字，不改布局 */
    val pageZoom = mutableStateOf(sp.getInt("page_zoom", 100))

    /** 触感强度：0 关 / 1 轻 / 2 标准 / 3 明显 */
    val hapticLevel = mutableStateOf(sp.getInt("haptic_level", 2))

    fun setHapticLevel(lv: Int) {
        hapticLevel.value = lv.coerceIn(0, 3)
        sp.edit().putInt("haptic_level", lv.coerceIn(0, 3)).apply()
    }

    /** 起始页壁纸（content:// Uri，空表示纯色底） */
    val wallpaperUri = mutableStateOf(sp.getString("wallpaper_uri", "").orEmpty())

    /** 起始页各模块开关 */
    val homeSearch = mutableStateOf(sp.getBoolean("home_search", true))
    val homeShortcuts = mutableStateOf(sp.getBoolean("home_shortcuts", true))
    val homeRecent = mutableStateOf(sp.getBoolean("home_recent", true))
    val homeBookmarks = mutableStateOf(sp.getBoolean("home_bookmarks", true))

    /** 每天自动换壁纸（取必应每日一图） */
    val autoWallpaper = mutableStateOf(sp.getBoolean("auto_wallpaper", false))

    /** 上次自动换壁纸的日期 yyyy-MM-dd */
    val wallpaperDay = mutableStateOf(sp.getString("wallpaper_day", "").orEmpty())

    fun setAutoWallpaper(on: Boolean) {
        autoWallpaper.value = on
        sp.edit().putBoolean("auto_wallpaper", on).apply()
    }

    fun setWallpaperDay(day: String) {
        wallpaperDay.value = day
        sp.edit().putString("wallpaper_day", day).apply()
    }

    fun setWallpaper(uri: String) {
        wallpaperUri.value = uri
        sp.edit().putString("wallpaper_uri", uri).apply()
    }

    fun setHomeSection(key: String, on: Boolean) {
        sp.edit().putBoolean(key, on).apply()
        when (key) {
            "home_search" -> homeSearch.value = on
            "home_shortcuts" -> homeShortcuts.value = on
            "home_recent" -> homeRecent.value = on
            "home_bookmarks" -> homeBookmarks.value = on
        }
    }

    /** 更新渠道：0 自动 / 1 局域网端口 / 2 Git 仓库 */
    /** 网页里的视频自动交给内置播放器 */
    val preferBuiltin = mutableStateOf(sp.getBoolean("prefer_builtin", true))

    fun setPreferBuiltin(on: Boolean) {
        preferBuiltin.value = on
        sp.edit().putBoolean("prefer_builtin", on).apply()
    }

    /** 播放时保持屏幕常亮 */
    val keepAwake = mutableStateOf(sp.getBoolean("keep_awake", true))

    fun setKeepAwake(on: Boolean) {
        keepAwake.value = on
        sp.edit().putBoolean("keep_awake", on).apply()
    }

    fun setDownloadDir(name: String) {
        val clean = name.trim().trim('/', '\\').replace("..", "").ifBlank { "HIMI" }
        downloadDir.value = clean
        sp.edit().putString("download_dir", clean).apply()
    }

    fun setPageZoom(percent: Int) {
        pageZoom.value = percent.coerceIn(50, 300)
        sp.edit().putInt("page_zoom", pageZoom.value).apply()
    }

    fun setThemeMode(mode: Int) {
        themeMode.value = mode
        sp.edit().putInt("theme_mode", mode).apply()
    }

    fun setEngine(e: SearchEngine) {
        engine.value = e
        sp.edit().putString("engine", e.id).apply()
    }

    fun setDesktopUa(on: Boolean) {
        desktopUa.value = on
        sp.edit().putBoolean("desktop_ua", on).apply()
    }

    fun setForceDark(on: Boolean) {
        forceDark.value = on
        sp.edit().putBoolean("force_dark", on).apply()
    }

    fun addShortcut(title: String, url: String) {
        if (url.isBlank()) return
        if (shortcuts.value.any { sameUrl(it.url, url) }) return
        shortcuts.value = shortcuts.value + LinkItem(title.ifBlank { hostOf(url) }, url)
        write("shortcuts", shortcuts.value)
    }

    fun removeShortcut(url: String) {
        shortcuts.value = shortcuts.value.filterNot { sameUrl(it.url, url) }
        write("shortcuts", shortcuts.value)
    }

    fun resetShortcuts() {
        shortcuts.value = DEFAULT_SHORTCUTS
        write("shortcuts", shortcuts.value)
    }

    fun isBookmarked(url: String): Boolean = bookmarks.value.any { sameUrl(it.url, url) }

    fun addBookmark(title: String, url: String) {
        if (url.isBlank()) return
        val list = bookmarks.value.filterNot { sameUrl(it.url, url) }
        val next = listOf(LinkItem(title.ifBlank { hostOf(url) }, url)) + list
        bookmarks.value = next.take(200)
        write("bookmarks", bookmarks.value)
    }

    fun removeBookmark(url: String) {
        bookmarks.value = bookmarks.value.filterNot { sameUrl(it.url, url) }
        write("bookmarks", bookmarks.value)
    }

    fun toggleBookmark(title: String, url: String) {
        if (isBookmarked(url)) removeBookmark(url) else addBookmark(title, url)
    }

    fun addHistory(title: String, url: String) {
        if (url.isBlank() || url.startsWith("about:")) return
        val list = history.value.filterNot { sameUrl(it.url, url) }
        history.value = (listOf(LinkItem(title.ifBlank { hostOf(url) }, url, System.currentTimeMillis())) + list).take(300)
        write("history", history.value)
    }

    /** 只删某个时间点之后的记录（对应「过去 N 小时/天」） */
    fun clearHistorySince(cutoff: Long) {
        history.value = if (cutoff <= 0L) emptyList() else history.value.filter { it.time < cutoff }
        write("history", history.value)
    }

    fun clearHistory() {
        history.value = emptyList()
        write("history", history.value)
    }

    fun removeHistory(url: String) {
        history.value = history.value.filterNot { sameUrl(it.url, url) }
        write("history", history.value)
    }

    private fun sameUrl(a: String, b: String): Boolean =
        a.trimEnd('/').equals(b.trimEnd('/'), ignoreCase = true)

    private fun hostOf(url: String): String =
        url.substringAfter("://", url).substringBefore('/').ifBlank { url }

    private fun loadShortcuts(): List<LinkItem> {
        if (!sp.contains("shortcuts")) {
            write("shortcuts", DEFAULT_SHORTCUTS)
            return DEFAULT_SHORTCUTS
        }
        return read("shortcuts")
    }

    private fun read(key: String): List<LinkItem> = try {
        val a = JSONArray(sp.getString(key, "[]").orEmpty())
        (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val u = o.optString("u")
            if (u.isBlank()) null else LinkItem(o.optString("t"), u, o.optLong("ts"))
        }
    } catch (e: Exception) {
        logW("读取本地数据 $key", e)
        emptyList()
    }

    private fun write(key: String, list: List<LinkItem>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("t", it.title).put("u", it.url).put("ts", it.time)) }
        sp.edit().putString(key, a.toString()).apply()
    }

    companion object {
        /** 新装默认的主页快捷站点 */
        val DEFAULT_SHORTCUTS = listOf(
            LinkItem("GitHub", "https://github.com"),
            LinkItem("Trending", "https://github.com/trending"),
            LinkItem("Gitee", "https://gitee.com"),
            LinkItem("MDN", "https://developer.mozilla.org/zh-CN/"),
            LinkItem("Stack Overflow", "https://stackoverflow.com"),
            LinkItem("Kotlin", "https://kotlinlang.org/docs/home.html"),
            LinkItem("V2EX", "https://www.v2ex.com"),
            LinkItem("哔哩哔哩", "https://www.bilibili.com"),
        )
    }
}
