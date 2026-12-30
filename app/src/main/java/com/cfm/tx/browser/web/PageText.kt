package com.cfm.tx.browser.web

import android.webkit.WebView
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONTokener
import kotlin.coroutines.resume
import com.cfm.tx.browser.logW

/**
 * 把当前页面正文抽出来喂给模型：
 * 优先 article/main 这类语义容器，去掉重复空行；正文里本来就有的导航文字不做精细清洗（后续可加）。
 */
private const val EXTRACT_JS = """
(function(){
  try {
    var root = document.querySelector('article') || document.querySelector('main') || document.body;
    if (!root) return '';
    var t = root.innerText || '';
    t = t.replace(/[ \t]+/g, ' ').replace(/\n{3,}/g, '\n\n');
    return t.trim();
  } catch (e) { return ''; }
})()
"""

suspend fun WebView.pageText(limit: Int = 12000): String = suspendCancellableCoroutine { cont ->
    try {
        evaluateJavascript(EXTRACT_JS) { raw ->
            val text = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
            if (cont.isActive) cont.resume(text.take(limit))
        }
    } catch (e: Exception) {
        logW("取网页正文", e)
        if (cont.isActive) cont.resume("")
    }
}

/** 取选中的文字，没有选中就返回空 */
suspend fun WebView.selectedText(limit: Int = 4000): String = suspendCancellableCoroutine { cont ->
    try {
        evaluateJavascript("(function(){try{return String(window.getSelection ? window.getSelection().toString() : '');}catch(e){return '';}})()") { raw ->
            val text = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull().orEmpty()
            if (cont.isActive) cont.resume(text.take(limit))
        }
    } catch (e: Exception) {
        logW("取选中文字", e)
        if (cont.isActive) cont.resume("")
    }
}
