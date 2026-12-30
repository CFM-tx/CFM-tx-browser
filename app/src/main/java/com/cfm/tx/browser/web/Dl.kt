package com.cfm.tx.browser.web

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.cfm.tx.browser.logW
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebSettings

/**
 * 统一走系统 DownloadManager：通知栏有进度、断点续传交给系统，文件落在
 * 公共 Download/<子目录>/ 下，其他文件管理器能直接看到。
 *
 * 全 App 只有这一个下载入口：网页的 DownloadListener 和播放器里的
 * 「下载这个视频」都走这里，区别只是把页面的 UA / Content-Disposition 带过来。
 */
fun enqueueDownload(
    ctx: Context,
    url: String,
    dir: String,
    name: String? = null,
    mime: String? = null,
    userAgent: String? = null,
    contentDisposition: String? = null,
): Long? {
    if (url.isBlank() || url.startsWith("blob:") || url.startsWith("data:")) return null
    return try {
        val fileName = name?.takeIf { it.isNotBlank() }
            ?: URLUtil.guessFileName(url, contentDisposition, mime)
        val ua = userAgent?.takeIf { it.isNotBlank() } ?: WebSettings.getDefaultUserAgent(ctx)
        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(fileName)
            .addRequestHeader("User-Agent", ua)
            .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url).orEmpty())
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                "${dir.ifBlank { "HIMI" }}/$fileName",
            )
        if (!mime.isNullOrBlank()) request.setMimeType(mime)
        val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)
    } catch (e: Exception) {
        logW("下载入队", e, url)
        null
    }
}

/** 公共下载目录下的子目录绝对路径，给界面显示用 */
fun downloadPathOf(dir: String): String =
    "${Environment.getExternalStorageDirectory().absolutePath}/Download/${dir.ifBlank { "HIMI" }}"
