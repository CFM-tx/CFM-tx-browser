package com.cfm.tx.browser.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 在线壁纸：不再只能从相册挑。
 * 两个来源——必应每日一图（有出处、每天换）、随机图片（Picsum）。
 * 下回来的图落在 App 私有目录，存 8 张滚动，设壁纸只存本地路径，不联网也能显示。
 */
object WallpaperRepo {

    data class Pick(val url: String, val label: String)

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun root(ctx: Context): File =
        File(ctx.filesDir, "wallpapers").apply { mkdirs() }

    /** 必应每日一图（中文本地化文案） */
    suspend fun bingDaily(): Pick = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=1&mkt=zh-CN")
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("必应返回 ${resp.code}")
            val obj = JSONObject(resp.body?.string().orEmpty())
            val img = obj.optJSONArray("images")?.optJSONObject(0) ?: error("必应没给图")
            val base = img.optString("urlbase")
            if (base.isBlank()) error("必应没给图")
            val label = img.optString("copyright").substringBefore("（").substringBefore("(").trim()
            Pick("https://www.bing.com${base}_1920x1080.jpg", label.ifBlank { "必应每日" })
        }
    }

    /** 随机一张 */
    suspend fun random(): Pick = withContext(Dispatchers.IO) {
        val seed = System.currentTimeMillis()
        Pick("https://picsum.photos/seed/$seed/1920/1200", "随机图片")
    }

    /** 把图下到本地，返回 file:// 路径；失败抛异常由界面显示 */
    suspend fun download(ctx: Context, pick: Pick): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(pick.url).header("User-Agent", "Mozilla/5.0 (Linux; Android 13)").build()
        val file = File(root(ctx), "wp-${System.currentTimeMillis()}.jpg")
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("下载失败 ${resp.code}")
            val body = resp.body ?: error("空响应")
            file.outputStream().use { out -> body.byteStream().copyTo(out) }
        }
        if (file.length() < 20_000) {
            file.delete()
            error("图太小，可能是占位页")
        }
        prune(ctx)
        "file://${file.absolutePath}"
    }

    /** 只留最近 8 张，别把缓存撑大 */
    private fun prune(ctx: Context) {
        runCatching {
            root(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.drop(8)?.forEach { it.delete() }
        }
    }

    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

    /**
     * App 启动时调用：开了「每天自动换」且今天还没换过，就拉一张必应每日。
     * 任何失败都静默保留旧壁纸，不打扰使用。
     */
    suspend fun autoRefreshIfNeeded(ctx: Context, store: Store) {
        if (!store.autoWallpaper.value) return
        if (store.wallpaperDay.value == today()) return
        runCatching {
            val path = download(ctx, bingDaily())
            withContext(Dispatchers.Main) {
                store.setWallpaper(path)
                store.setWallpaperDay(today())
            }
        }
    }
}
