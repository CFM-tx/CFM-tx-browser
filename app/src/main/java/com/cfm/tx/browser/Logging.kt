package com.cfm.tx.browser

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 全 App 唯一的日志出口：控制台 + 本地文件，不联网、不上传 */
const val LOG_TAG = "HiMi"

/**
 * 本地日志仓库：落在 App 私有目录 files/logs/，按天一个文件，每 3 天清空一次（只留今天与往前两天）。
 * 所有异常都往这里写一份，出问题能在开发者选项里直接看、直接复制出来。
 */
object AppLog {

    private const val KEEP_DAYS = 3
    private const val MAX_BYTES_PER_FILE = 2L * 1024 * 1024

    @Volatile
    private var dir: File? = null

    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val lock = Any()
    private var lastPruneDay: String = ""

    val path: String get() = dir?.absolutePath ?: "(未初始化)"

    fun init(ctx: Context) {
        if (dir != null) return
        val d = File(ctx.filesDir, "logs").apply { mkdirs() }
        dir = d
        prune()
        installCrashHandler()
        lastPruneDay = dayFmt.format(Date())
        i("AppLog", "启动 ${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE})，日志每 3 天自动清一次")
    }

    fun i(where: String, msg: String) = write("I", where, msg, null)
    fun w(where: String, msg: String, e: Throwable? = null) = write("W", where, msg, e)
    fun e(where: String, msg: String, tr: Throwable? = null) = write("E", where, msg, tr)

    /** 最近 maxLines 行，给开发者选项看 */
    fun tail(maxLines: Int = 200): String {
        val f = today() ?: return "(还没有日志)"
        if (!f.exists()) return "(还没有日志)"
        return runCatching {
            f.readLines().takeLast(maxLines).joinToString("\n")
        }.getOrElse { "(读取失败：${it.message})" }
    }

    fun files(): List<File> = dir?.listFiles()?.sortedByDescending { it.name }.orEmpty()

    fun clear() {
        synchronized(lock) {
            files().forEach { runCatching { it.delete() } }
        }
    }

    fun sizeText(): String {
        val bytes = files().sumOf { it.length() }
        return when {
            bytes >= 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
            bytes >= 1024 -> "${bytes / 1024} KB"
            else -> "$bytes B"
        }
    }

    private fun today(): File? {
        val d = dir ?: return null
        return File(d, "himi-${dayFmt.format(Date())}.log")
    }

    private fun write(level: String, where: String, msg: String, tr: Throwable?) {
        val line = buildString {
            append(stamp.format(Date()))
            append(' ')
            append(level)
            append(' ')
            append(where)
            append(": ")
            append(msg)
            tr?.let {
                append('\n')
                append(Log.getStackTraceString(it))
            }
        }
        when (level) {
            "E" -> Log.e(LOG_TAG, "$where: $msg", tr)
            "W" -> Log.w(LOG_TAG, "$where: $msg", tr)
            else -> Log.i(LOG_TAG, "$where: $msg")
        }
        synchronized(lock) {
            if (dayFmt.format(Date()) != lastPruneDay) {
                lastPruneDay = dayFmt.format(Date())
                prune()
            }
            val f = today() ?: return
            runCatching {
                if (f.exists() && f.length() > MAX_BYTES_PER_FILE) {
                    f.renameTo(File(f.parentFile, f.name.replace(".log", "-old.log")))
                }
                f.appendText(line + "\n")
            }
        }
    }

    /** 每三天清一次：按文件名里的日期算，超过 3 天（今天 + 前两天）就删掉 */
    private fun prune() {
        val d = dir ?: return
        val keepFrom = dayFmt.format(Date(System.currentTimeMillis() - (KEEP_DAYS - 1) * 24L * 3600 * 1000))
        d.listFiles()?.forEach { f ->
            val date = f.name.removePrefix("himi-").removeSuffix(".log").removeSuffix("-old")
            val old = runCatching { date < keepFrom }.getOrDefault(false)
            if (old || runCatching { f.lastModified() < System.currentTimeMillis() - KEEP_DAYS * 24L * 3600 * 1000 }.getOrDefault(false)) {
                runCatching { f.delete() }
            }
        }
    }

    /** 崩溃也留一份，重启后能看到 */
    private fun installCrashHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            e("Crash", "线程 ${t.name} 崩了", e)
            prev?.uncaughtException(t, e)
        }
    }
}

fun logW(where: String, e: Throwable, extra: String? = null) {
    val head = if (extra.isNullOrBlank()) where else "$where（$extra）"
    AppLog.w(where, head, e)
}
