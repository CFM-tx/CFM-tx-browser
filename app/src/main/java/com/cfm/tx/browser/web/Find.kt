package com.cfm.tx.browser.web

import android.webkit.WebView
import org.json.JSONObject

/**
 * 网页内查找：把命中处包成 <mark>，再逐个滚到视野中央，并高亮当前那一个。
 * 不用 window.find()，因为那个既数不出总数，也没法连续跳到第 N 个。
 */
object Finder {

    fun start(web: WebView, query: String, onCount: (Int) -> Unit) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clear(web)
            onCount(0)
            return
        }
        val q = JSONObject.quote(trimmed)
        web.evaluateJavascript("Number($START_BODY($q))") { raw ->
            val n = raw?.trim()?.trim('"')?.toDoubleOrNull()?.toInt() ?: 0
            onCount(n)
            if (n > 0) go(web, 0)
        }
    }

    fun go(web: WebView, index: Int) {
        web.evaluateJavascript("Number($GO_BODY($index))", null)
    }

    fun clear(web: WebView) {
        web.evaluateJavascript(CLEAR, null)
    }

    /** 清掉上一次的高亮与样式 */
    private const val CLEAR = """(function(){
try{
  var ms = window.__himi_marks || [];
  for (var k = 0; k < ms.length; k++) {
    var m = ms[k];
    if (!m || !m.parentNode) continue;
    m.parentNode.replaceChild(document.createTextNode(m.textContent), m);
  }
  window.__himi_marks = [];
  var s = document.getElementById('__himi_find_style');
  if (s) s.remove();
}catch(e){}
return 0;
})()"""

    /** 参数是待查词（已 JSON 转义），返回值是命中个数 */
    private const val START_BODY = """(function(q){
try{
  var old = window.__himi_marks || [];
  for (var k = 0; k < old.length; k++) {
    var om = old[k];
    if (om && om.parentNode) om.parentNode.replaceChild(document.createTextNode(om.textContent), om);
  }
  window.__himi_marks = [];
  if (!document.body) return 0;
  var st = document.getElementById('__himi_find_style');
  if (!st) {
    st = document.createElement('style');
    st.id = '__himi_find_style';
    st.textContent = 'mark.__himi_mark{background:#FFD93D;color:#000;border-radius:2px;padding:0 1px}mark.__himi_mark.__himi_cur{background:#FF9F0A;box-shadow:0 0 0 2px #FF9F0A}';
    (document.head || document.body).appendChild(st);
  }
  var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
    acceptNode: function(n){
      if (!n.nodeValue || !n.nodeValue.trim()) return NodeFilter.FILTER_REJECT;
      var p = n.parentNode;
      if (!p) return NodeFilter.FILTER_REJECT;
      var tag = p.nodeName;
      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'TEXTAREA' || tag === 'INPUT') return NodeFilter.FILTER_REJECT;
      if (p.closest && p.closest('.__himi_mark')) return NodeFilter.FILTER_REJECT;
      return NodeFilter.FILTER_ACCEPT;
    }
  });
  var nodes = [], n;
  while ((n = walker.nextNode())) { nodes.push(n); if (nodes.length > 4000) break; }
  var needle = q.toLowerCase(), marks = [];
  for (var i = 0; i < nodes.length; i++) {
    var node = nodes[i], text = node.nodeValue, low = text.toLowerCase(), at = low.indexOf(needle);
    if (at < 0) continue;
    var frag = document.createDocumentFragment(), last = 0;
    while (at >= 0) {
      if (at > last) frag.appendChild(document.createTextNode(text.substring(last, at)));
      var m = document.createElement('mark');
      m.className = '__himi_mark';
      m.textContent = text.substring(at, at + q.length);
      frag.appendChild(m);
      marks.push(m);
      last = at + q.length;
      at = low.indexOf(needle, last);
    }
    if (last < text.length) frag.appendChild(document.createTextNode(text.substring(last)));
    node.parentNode.replaceChild(frag, node);
  }
  window.__himi_marks = marks;
  return marks.length;
}catch(e){ return 0; }
})"""

    /** 参数是第几个命中（从 0 起），滚过去并高亮 */
    private const val GO_BODY = """(function(i){
try{
  var ms = window.__himi_marks || [];
  if (!ms.length) return 0;
  for (var k = 0; k < ms.length; k++) ms[k].classList.remove('__himi_cur');
  var m = ms[i];
  if (!m) return ms.length;
  m.classList.add('__himi_cur');
  try { m.scrollIntoView({block: 'center', inline: 'nearest', behavior: 'smooth'}); } catch(e) { m.scrollIntoView(); }
  return ms.length;
}catch(e){ return 0; }
})"""
}
