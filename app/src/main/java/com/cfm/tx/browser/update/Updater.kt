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
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import com.cfm.tx.browser.logW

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
 * 更新只走 Git 仓库：一份 latest.json 放在 release/ 目录，raw 直连 + CDN 镜像兜底，
 * 都校验 sha256、都比 versionCode，谁编号高用谁。没有局域网源、没有渠道可选、apkUrl 就是仓库地址。
 */
object Updater {

    /** Git 仓库里的清单（走 raw，匿名可读） */
    const val GIT_FEED = "https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/main/release/latest.json"

    /** raw 常抽风时的兜底镜像：同仓库同文件，只读清单，apkUrl 仍按清单里的 Git 地址下 */
    const val GIT_MIRROR = "https://fastly.jsdelivr.net/gh/CFM-tx/CFM-tx-browser@main/release/latest.json"

    private val base = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun quick() = base.newBuilder().callTimeout(5, TimeUnit.SECONDS).build()

    /**
     * 取 Git 上的清单。返回 null 表示「已经是最高版本」；
     * 抛异常表示直连与镜像都拿不到清单（断网、被墙），调用方据此给失败提示。
     */
    suspend fun check(currentCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        val order = listOf(
            GIT_FEED to "Git",
            GIT_MIRROR to "Git 镜像",
        )
        var best: UpdateInfo? = null
        val errors = mutableListOf<String>()
        for ((feed, label) in order) {
            val info = try {
                read(feed)
            } catch (e: Exception) {
                logW("更新检查 $label", e)
                errors.add("$label：${e.message ?: "连不上"}")
                continue
            }
            if (info.versionCode > currentCode && (best == null || info.versionCode > best.versionCode)) {
                best = info
            }
            // 两条线都比完：镜像可能缓存旧清单，不能拿它把版本压回去
        }
        if (best == null && errors.size == order.size) {
            error("连不上 Git 清单：${errors.joinToString("；")}")
        }
        best
    }

    private fun read(url: String): UpdateInfo {
        val req = Request.Builder().url(url).header("Cache-Control", "no-cache").build()
        quick().newCall(req).execute().use { resp ->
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
            val rawApk = obj.optString("apkUrl")
            return UpdateInfo(
                versionName = obj.optString("versionName"),
                versionCode = obj.optInt("versionCode"),
                apkUrl = rawApk,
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

        val existing = if (target.exists()) target.length() else 0L
        var resume = existing > 0 && info.size > 0 && existing < info.size
        val reqBuilder = Request.Builder().url(info.apkUrl)
        if (resume) reqBuilder.header("Range", "bytes=$existing-")
        var lastError: Exception? = null
        for (attempt in 1..3) {
            try {
                reqBuilder.build().let { req ->
                    base.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("下载失败：HTTP ${resp.code}")
                        val body = resp.body ?: error("下载失败：空响应")
                        val supportsRange = resp.code == 206 &&
                            resp.header("Content-Range")?.contains("bytes ") == true
                        if (resume && !supportsRange) {
                            target.delete()
                            resume = false
                        }
                        val contentLength = body.contentLength()
                        val total = when {
                            supportsRange -> parseContentRangeTotal(resp.header("Content-Range"))
                                ?: (existing + (contentLength ?: 0L))
                            contentLength != null && contentLength > 0 -> contentLength
                            else -> info.size
                        }
                        val start = if (resume && supportsRange) existing else 0L
                        if (!resume) target.delete()
                        RandomAccessFile(target, "rw").use { raf ->
                            raf.seek(start)
                            body.byteStream().use { input ->
                                val buf = ByteArray(64 * 1024)
                                var done = start
                                var last = done
                                while (true) {
                                    val n = input.read(buf)
                                    if (n <= 0) break
                                    raf.write(buf, 0, n)
                                    done += n
                                    if (done - last > 256 * 1024) {
                                        last = done
                                        onProgress(done, total)
                                    }
                                }
                                raf.setLength(done)
                                onProgress(done, total)
                            }
                        }
                    }
                }
                lastError = null
                break
            } catch (e: Exception) {
                lastError = e
                logW("更新下载第 $attempt 次失败", e)
                if (attempt == 3) throw e
                // 连接中断后按当前文件长度续传；服务端不支持 Range 时下一轮自动重下。
                resume = target.exists() && target.length() > 0
                kotlinx.coroutines.delay(800L * attempt)
            }
        }
        if (lastError != null) throw lastError
        val got = sha256(target)
        if (info.sha256.isNotBlank() && !got.equals(info.sha256, ignoreCase = true)) {
            target.delete()
            error("校验不通过，已丢弃这个包")
        }
        target
    }


    private fun parseContentRangeTotal(value: String?): Long? {
        val text = value?.substringAfter('/')?.trim().orEmpty()
        return text.toLongOrNull()?.takeIf { it > 0 }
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
