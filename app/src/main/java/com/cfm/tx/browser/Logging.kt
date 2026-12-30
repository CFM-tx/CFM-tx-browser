package com.cfm.tx.browser

import android.util.Log

/** 全 App 只有一个日志出口：catch 里静默吞异常，出了问题就没有任何线索 */
const val LOG_TAG = "HiMi"

fun logW(where: String, e: Throwable, extra: String? = null) {
    val head = if (extra.isNullOrBlank()) where else "$where（$extra）"
    Log.w(LOG_TAG, head, e)
}
