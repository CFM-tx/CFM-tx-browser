package com.cfm.tx.browser.web

import android.webkit.WebView
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import kotlin.coroutines.resume
import com.cfm.tx.browser.logW

/**
 * 页面内视频接管：很多站点（尤其用 blob/MSE 的播放器）给不出可下载直链，
 * ExoPlayer 拿不到源，这时不硬抽流，直接把页面自己的 <video> 顶到全屏，
 * 控制层由本机画在上面，播放、进度、倍速都靠 JS 驱动同一个 video 元素。
 */
data class VideoState(val time: Double, val duration: Double, val playing: Boolean, val rate: Float)

private const val FIND_VIDEO = """
(function(){
  var vs = Array.prototype.slice.call(document.querySelectorAll('video'));
  if (!vs.length) return null;
  var best = null, bestArea = -1;
  for (var i = 0; i < vs.length; i++) {
    var r = vs[i].getBoundingClientRect();
    var area = Math.max(1, r.width) * Math.max(1, r.height);
    if (area > bestArea) { bestArea = area; best = vs[i]; }
  }
  window.__himiVid = best;
  return best ? 'ok' : null;
})()
"""

private const val PROMOTE = """
(function(){
  var v = window.__himiVid || null;
  if (!v) {
    var vs = document.querySelectorAll('video');
    if (!vs.length) return 'none';
    v = vs[0]; window.__himiVid = v;
  }
  try {
    var st = document.createElement('style');
    st.id = '__himi_full_css';
    st.innerHTML = 'html,body{overflow:hidden!important;margin:0!important;padding:0!important;background:#000!important}';
    document.head.appendChild(st);
    v.setAttribute('data-himi-old-style', v.getAttribute('style') || '');
    v.style.setProperty('position','fixed','important');
    v.style.setProperty('top','0','important');
    v.style.setProperty('left','0','important');
    v.style.setProperty('width','100vw','important');
    v.style.setProperty('height','100vh','important');
    v.style.setProperty('z-index','2147483647','important');
    v.style.setProperty('background','#000','important');
    v.style.setProperty('object-fit','contain','important');
    try { v.play(); } catch (e) {}
    return 'ok';
  } catch (e) { return 'err:' + e.message; }
})()
"""

private const val RESTORE = """
(function(){
  try {
    var st = document.getElementById('__himi_full_css');
    if (st) st.parentNode.removeChild(st);
    var v = window.__himiVid;
    if (v) {
      var old = v.getAttribute('data-himi-old-style') || '';
      v.setAttribute('style', old);
      v.removeAttribute('data-himi-old-style');
    }
    return 'ok';
  } catch (e) { return 'err'; }
})()
"""

private const val STATE = """
(function(){
  var v = window.__himiVid || document.querySelector('video');
  if (!v) return null;
  var d = isFinite(v.duration) ? v.duration : 0;
  return JSON.stringify({
    t: v.currentTime || 0,
    d: d,
    p: v.paused ? 0 : 1,
    r: v.playbackRate || 1
  });
})()
"""

private suspend fun WebView.eval(script: String): String = suspendCancellableCoroutine { cont ->
    try {
        evaluateJavascript(script) { raw ->
            val text = raw.trim().removeSurrounding("\"")
            if (cont.isActive) cont.resume(text)
        }
    } catch (e: Exception) {
        logW("网页视频接管", e)
        if (cont.isActive) cont.resume("")
    }
}

/** 页面上有没有能接管的 video（blob/MSE 也算，只要元素在） */
suspend fun WebView.hasInlineVideo(): Boolean = eval(FIND_VIDEO).let { it == "ok" }

/** 放行网页内的 video 播放，避免刚接管又被自动换成内置播放器 */
suspend fun WebView.allowInlineVideo() {
    eval("(function(){ try { window.__himiAllowInline = 1; return 'ok'; } catch(e) { return 'err'; } })()")
}

suspend fun WebView.promoteVideo(): Boolean {
    allowInlineVideo()
    return eval(PROMOTE).let { it == "ok" }
}

suspend fun WebView.restoreVideo() {
    eval(RESTORE)
}

suspend fun WebView.videoState(): VideoState? {
    val raw = eval(STATE)
    if (raw.isBlank() || raw == "null") return null
    return runCatching {
        val o = JSONObject(raw)
        VideoState(
            time = o.optDouble("t", 0.0),
            duration = o.optDouble("d", 0.0),
            playing = o.optInt("p", 0) == 1,
            rate = o.optDouble("r", 1.0).toFloat(),
        )
    }.getOrNull()
}

fun WebView.videoPlayPause() {
    evaluateJavascript(
        "(function(){var v=window.__himiVid||document.querySelector('video');if(!v)return;if(v.paused){v.play()}else{v.pause()}})()",
        null,
    )
}

fun WebView.videoSeek(seconds: Double) {
    evaluateJavascript(
        "(function(){var v=window.__himiVid||document.querySelector('video');if(!v)return;v.currentTime=$seconds})()",
        null,
    )
}

fun WebView.videoRate(rate: Float) {
    evaluateJavascript(
        "(function(){var v=window.__himiVid||document.querySelector('video');if(!v)return;v.playbackRate=$rate})()",
        null,
    )
}
