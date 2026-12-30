package com.cfm.tx.browser.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ChangeGroup(val title: String, val items: List<String>)

data class UpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val size: Long,
    val sha256: String,
    val notes: String,
    val changelog: List<ChangeGroup>,
)

/**
 * 自建更新源：NAS 上的静态 latest.json（不是应用商店，也不走任何第三方后台）。
 * 只做三件事：拉清单、下包、校验 sha256 后交给系统安装器。
 */
object Updater {

    const val FEED = "http://192.168.1.213:8099/browser/latest.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun check(): UpdateInfo = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(FEED).header("Cache-Control", "no-cache").build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("更新源返回 ${resp.code}")
            val body = resp.body?.string().orEmpty()
            val obj = JSONObject(body)
            val groups = mutableListOf<ChangeGroup>()
            obj.optJSONArray("changelog")?.forEachObject { g ->
                val items = mutableListOf<String>()
                g.optJSONArray("items")?.let { arr ->
                    for (i in 0 until arr.length()) items.add(arr.optString(i))
                }
                groups.add(ChangeGroup(g.optString("title"), items))
            }
            UpdateInfo(
                versionName = obj.optString("versionName"),
                versionCode = obj.optInt("versionCode"),
                apkUrl = obj.optString("apkUrl"),
                size = obj.optLong("size"),
                sha256 = obj.optString("sha256"),
                notes = obj.optString("notes"),
                changelog = groups,
            )
        }
    }

    suspend fun download(
        ctx: Context,
        info: UpdateInfo,
        onProgress: (done: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        val dir = File(ctx.cacheDir, "update").apply { mkdirs() }
        val target = File(dir, "HIMI-Browser-${info.versionName}.apk")
        if (target.exists() && target.length() == info.size && sha256(target) == info.sha256) return@withContext target

        val req = Request.Builder().url(info.apkUrl).build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("下载失败：HTTP ${resp.code}")
            val total = resp.body?.contentLength()?.takeIf { it > 0 } ?: info.size
            resp.body?.byteStream()?.use { input ->
                target.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var last = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (done - last > 256 * 1024) {
                            last = done
                            onProgress(done, total)
                        }
                    }
                    out.flush()
                    onProgress(done, total)
                }
            }
        }
        val got = sha256(target)
        if (info.sha256.isNotBlank() && !got.equals(info.sha256, ignoreCase = true)) {
            target.delete()
            error("校验不通过，已丢弃这个包")
        }
        target
    }

    fun install(ctx: Context, apk: File) {
        val uri: Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) optJSONObject(i)?.let(block)
    }
}
