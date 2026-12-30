package com.cfm.tx.browser.api

import android.content.Context
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.Haptics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import com.cfm.tx.browser.logW

/**
 * AI 请求的后台执行器：跑在 Application 作用域，退出 AI 页面、切标签、回桌面都不打断。
 * 页面只看状态，不再自己 launch 协程，所以「点完总结就返回」不会把请求一起取消。
 */
class AiTaskRunner(private val ctx: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    /** 正在跑 */
    val running = MutableStateFlow(false)
    /** 在跑/刚跑完的任务名，例如「总结本页」 */
    val label = MutableStateFlow("")
    val result = MutableStateFlow("")
    val streaming = MutableStateFlow(false)
    val error = MutableStateFlow<String?>(null)
    /** 开始时间（毫秒），用于页面里显示已经等了多久 */
    val startedAt = MutableStateFlow(0L)
    /** 结束时间（毫秒），0 表示还没结果；用来判断「有新结果」 */
    val finishedAt = MutableStateFlow(0L)

    private var lastSystem = ""
    private var lastUser = ""

    fun start(label: String, system: String, user: String) {
        if (running.value) return
        lastSystem = system
        lastUser = user
        this.label.value = label
        result.value = ""
        error.value = null
        streaming.value = false
        finishedAt.value = 0L
        startedAt.value = System.currentTimeMillis()
        running.value = true
        job = scope.launch {
            try {
                val builder = StringBuilder()
                ctx.browserApp.aiClient.stream(system, user).collect { chunk ->
                    builder.append(chunk)
                    result.value = builder.toString()
                    streaming.value = true
                }
                if (builder.isBlank()) error.value = "模型返回为空，检查一下模型名是否正确"
            } catch (e: CancellationException) {
                throw e
            } catch (e: AiError) {
                error.value = e.message
            } catch (e: Exception) {
                logW("AI 任务", e)
                error.value = e.message ?: "调用失败"
            } finally {
                running.value = false
                streaming.value = false
                finishedAt.value = System.currentTimeMillis()
                Haptics.play(ctx, Haptics.Tap.Confirm)
            }
        }
    }

    /** 出错后原样再问一次 */
    fun retry() {
        if (lastUser.isBlank()) return
        start(label.value.ifBlank { "重试" }, lastSystem, lastUser)
    }

    fun cancel() {
        job?.cancel()
        job = null
        running.value = false
        streaming.value = false
        finishedAt.value = System.currentTimeMillis()
        if (result.value.isBlank() && error.value == null) error.value = "已停止"
    }

    /** 用户看过了，清掉「有新结果」标记 */
    fun markSeen() {
        finishedAt.value = 0L
    }

    /** 后台跑完、用户还没看过 */
    fun hasUnseen(): Boolean = !running.value && finishedAt.value > 0L &&
        (result.value.isNotBlank() || error.value != null)
}
