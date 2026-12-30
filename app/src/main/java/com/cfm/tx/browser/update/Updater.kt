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
    /** 这份清单从哪个渠道拿到的：局域网 / Git */
    val channel: String = "",
)

/** 更新渠道：0 自动（先局域网后 Git）/ 1 只走局域网端口 / 2 只走 Git 仓库 */
enum class UpdateChannel(val id: Int, val label: String, val desc: String) {
    AUTO(0, "自动", "先问家里的 NAS，连不上再问 Git"),
    LAN(1, "局域网", "只走 NAS 的 8099 端口，最快"),
    GIT(2, "Git", "只走 GitHub 上的 release 清单，出门在外用");

    companion object {
        fun of(id: Int): UpdateChannel = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * 双通道更新：同一份 latest.json 放在两处——
 * 1) 家里 NAS 的静态端口（局域网，快，不占公网流量）
 * 2) Git 仓库的 release/ 目录（公网 raw，出门也能更）
 * 两边格式完全一致、都校验 sha256，谁版本高就用谁；APK 地址各写绝对 URL。
 */
object Updater {

    /** NAS 上的静态服务 */
    const val LAN_FEED = "http://192.168.1.213:8099/browser/latest.json"

    /** Git 仓库里的清单（走 raw，匿名可读） */
    const val GIT_FEED = "https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/main/release/latest.json"

    /** raw 在国内常连不上，走 CDN 镜像；同仓库同文件 */
    const val GIT_MIRROR = "https://fastly.jsdelivr.net/gh/CFM-tx/CFM-tx-browser@main/release/latest.json"

    /** 第二道镜像：raw 反向代理，2026-12-31 实测可用且不会像 jsDelivr 那样缓存旧清单 */
    const val GIT_PROXY = "https://gh-proxy.com/https://raw.githubusercontent.com/CFM-tx/CFM-tx-browser/main/release/latest.json"
    private const val PROXY_PREFIX = "https://gh-proxy.com/"

    private val base = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun quick() = base.newBuilder().callTimeout(5, TimeUnit.SECONDS).build()

    /**
     * 按渠道取清单。返回 null 表示「已经是最高版本」；
     * 抛异常表示所尝试的渠道全都拿不到清单。
     */
    suspend fun check(mode: Int, currentCode: Int): UpdateInfo? = withContext(Dispatchers.IO) {
        val channel = UpdateChannel.of(mode)
        val order = when (channel) {
            UpdateChannel.LAN -> listOf(LAN_FEED to "局域网")
            UpdateChannel.GIT -> listOf(GIT_PROXY to "Git 加速", GIT_MIRROR to "Git 镜像", GIT_FEED to "Git")
            UpdateChannel.AUTO -> listOf(
                LAN_FEED to "局域网",
                GIT_PROXY to "Git 加速",
                GIT_MIRROR to "Git 镜像",
                GIT_FEED to "Git",
            )
        }
        var best: UpdateInfo? = null
        val errors = mutableListOf<String>()
        for ((feed, label) in order) {
            val info = try {
                read(feed, label)
            } catch (e: Exception) {
                logW("更新检查 $label", e)
                errors.add("$label：${e.message ?: "连不上"}")
                continue
            }
            if (info.versionCode > currentCode && (best == null || info.versionCode > best.versionCode)) {
                best = info
            }
            // 局域网命中就不再问公网；其余渠道要把最高版本比完，避免镜像缓存旧清单把版本压回去
            if (best != null && channel == UpdateChannel.LAN) break
        }
        if (best == null && errors.size == order.size) {
            error(errors.joinToString("；"))
        }
        best
    }

    private fun read(url: String, label: String): UpdateInfo {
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
                apkUrl = throughMirror(rawApk, url),
                size = obj.optLong("size"),
                sha256 = obj.optString("sha256"),
                notes = obj.optString("notes"),
                changelog = groups,
                channel = label,
            )
        }
    }

    /** 清单从镜像拿到的，就顺着同一个镜像下包，否则 raw 在手机上大概率下不动 */
    private fun throughMirror(apkUrl: String, feed: String): String = when {
        apkUrl.isBlank() -> apkUrl
        feed.startsWith(PROXY_PREFIX) -> PROXY_PREFIX + apkUrl
        feed.contains("jsdelivr.net/gh/") ->
            apkUrl
                .replace("https://raw.githubusercontent.com/", "https://fastly.jsdelivr.net/gh/")
                .replace("/main/release/", "@main/release/")
        else -> apkUrl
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
        base.newCall(req).execute().use { resp ->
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
