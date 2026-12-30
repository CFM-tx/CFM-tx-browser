package com.cfm.tx.browser.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * 全局触感反馈。全 App 只有这一处发声，时长与振幅都按事件分档，
 * 强度三档只做整体缩放，不改变事件之间的关系。
 *
 * 0 关 / 1 轻 / 2 标准 / 3 明显
 */
object Haptics {

    /** 由 Store 同步过来的强度档位 */
    var level: Int = 2

    enum class Tap(val ms: Long, val amp: Int) {
        /** 普通可点元素：按钮、行、磁贴 */
        Light(9, 55),
        /** 次要确认：切开关、选分段、切换主题 */
        Toggle(12, 85),
        /** 主操作确认：保存、删除、开始下载 */
        Confirm(16, 120),
        /** 长按 */
        Long(22, 150),
        /** 失败/错误 */
        Error(30, 190),
    }

    fun play(ctx: Context, tap: Tap) {
        val lv = level
        if (lv <= 0) return
        val scale = when (lv) {
            1 -> 0.6f
            3 -> 1.45f
            else -> 1f
        }
        val ms = (tap.ms * scale).toLong().coerceIn(4L, 60L)
        val amp = (tap.amp * scale).toInt().coerceIn(1, 255)
        runCatching {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(ms)
            }
        }
    }
}
