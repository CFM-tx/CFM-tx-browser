package com.cfm.tx.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/**
 * README 用的轻量 Markdown 渲染：标题、段落、列表、引用、代码块、分割线 + 行内粗体/代码/链接。
 * 不引入第三方渲染库（省安装包体积，也没有 WebView 的启动开销）。
 */
@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { parseMd(text) }
    Column(modifier.fillMaxWidth()) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    Spacer(Modifier.height(if (block.level <= 2) 14.dp else 8.dp))
                    Text(
                        inline(block.text),
                        style = T.h2.copy(
                            fontSize = when (block.level) {
                                1 -> 24.sp
                                2 -> 20.sp
                                3 -> 17.sp
                                else -> 15.sp
                            },
                            lineHeight = 30.sp,
                        ),
                    )
                    Spacer(Modifier.height(4.dp))
                }

                is MdBlock.Para -> {
                    Text(
                        inline(block.text),
                        style = T.body.copy(lineHeight = 23.sp),
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }

                is MdBlock.Bullets -> {
                    Column(Modifier.padding(vertical = 2.dp)) {
                        block.items.forEach { item ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text("•", style = T.body.copy(color = C.accent))
                                Spacer(Modifier.width(8.dp))
                                Text(inline(item), style = T.body.copy(lineHeight = 22.sp), modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                is MdBlock.Ordered -> {
                    Column(Modifier.padding(vertical = 2.dp)) {
                        block.items.forEachIndexed { idx, item ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text("${idx + 1}.", style = T.sub.copy(color = C.accent), modifier = Modifier.width(22.dp))
                                Text(inline(item), style = T.body.copy(lineHeight = 22.sp), modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                is MdBlock.Quote -> {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Box(Modifier.width(2.dp).height(18.dp).background(C.accent))
                        Spacer(Modifier.width(10.dp))
                        Text(inline(block.text), style = T.bodyDim.copy(lineHeight = 22.sp))
                    }
                }

                is MdBlock.Code -> {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .glass(radius = 12.dp, fill = Color(0x66000000))
                            .padding(12.dp),
                    ) {
                        if (block.lang.isNotBlank()) {
                            Text(block.lang, style = T.foot.copy(color = C.accent))
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            block.code,
                            style = T.mono,
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        )
                    }
                }

                is MdBlock.Rule -> {
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth().height(0.6.dp).background(C.stroke))
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Para(val text: String) : MdBlock
    data class Bullets(val items: List<String>) : MdBlock
    data class Ordered(val items: List<String>) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val lang: String, val code: String) : MdBlock
    data object Rule : MdBlock
}

private val headingRe = Regex("^(#{1,6})\\s+(.*)$")
private val bulletRe = Regex("^[-*+]\\s+(.*)$")
private val orderedRe = Regex("^\\d+[.)]\\s+(.*)$")
private val ruleRe = Regex("^(-{3,}|\\*{3,}|_{3,})$")

private fun parseMd(src: String): List<MdBlock> {
    val lines = src.replace("\r\n", "\n").replace("\r", "\n").split("\n")
    val out = ArrayList<MdBlock>(64)
    var i = 0
    while (i < lines.size) {
        val raw = lines[i]
        val line = raw.trimEnd()
        val trimmed = line.trim()
        when {
            trimmed.startsWith("```") -> {
                val lang = trimmed.removePrefix("```").trim()
                val buf = StringBuilder()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    buf.append(lines[i]).append('\n')
                    i++
                }
                i++ // 跳过结束的 ```
                out.add(MdBlock.Code(lang, buf.toString().trimEnd('\n')))
            }

            trimmed.isEmpty() -> i++

            // HTML 注释、徽章、居中的 <p align=center>、<img> 之类一律跳过，避免整段噪音
            trimmed.startsWith("<!--") -> {
                while (i < lines.size && !lines[i].contains("-->")) i++
                i++
            }

            trimmed.startsWith("<") -> i++

            headingRe.matches(trimmed) -> {
                val m = headingRe.find(trimmed)!!
                out.add(MdBlock.Heading(m.groupValues[1].length, m.groupValues[2].trim()))
                i++
            }

            ruleRe.matches(trimmed) -> {
                out.add(MdBlock.Rule)
                i++
            }

            bulletRe.matches(trimmed) -> {
                val items = ArrayList<String>()
                while (i < lines.size && bulletRe.matches(lines[i].trim())) {
                    items.add(bulletRe.find(lines[i].trim())!!.groupValues[1].trim())
                    i++
                }
                out.add(MdBlock.Bullets(items))
            }

            orderedRe.matches(trimmed) -> {
                val items = ArrayList<String>()
                while (i < lines.size && orderedRe.matches(lines[i].trim())) {
                    items.add(orderedRe.find(lines[i].trim())!!.groupValues[1].trim())
                    i++
                }
                out.add(MdBlock.Ordered(items))
            }

            trimmed.startsWith(">") -> {
                val buf = StringBuilder()
                while (i < lines.size && lines[i].trim().startsWith(">")) {
                    buf.append(lines[i].trim().removePrefix(">").trim()).append(' ')
                    i++
                }
                out.add(MdBlock.Quote(buf.toString().trim()))
            }

            // 表格：直接按等宽文本展示，比拆成假表格更实用
            trimmed.startsWith("|") -> {
                val buf = StringBuilder()
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    buf.append(lines[i].trim()).append('\n')
                    i++
                }
                out.add(MdBlock.Code("", buf.toString().trimEnd()))
            }

            else -> {
                val buf = StringBuilder()
                while (i < lines.size) {
                    val t = lines[i].trim()
                    if (t.isEmpty() || t.startsWith("```") || t.startsWith("<") ||
                        headingRe.matches(t) || bulletRe.matches(t) || orderedRe.matches(t) ||
                        t.startsWith(">") || t.startsWith("|") || ruleRe.matches(t)
                    ) break
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(t)
                    i++
                }
                if (buf.isNotEmpty()) out.add(MdBlock.Para(buf.toString()))
                else i++
            }
        }
    }
    return out
}

/** 行内样式：**粗体**、`代码`、[文字](链接)、![图](地址) */
private fun inline(src: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < src.length) {
        when {
            src.startsWith("![", i) -> {
                val close = src.indexOf(']', i + 2)
                if (close > 0) {
                    append("[图]")
                    i = close + 1
                    // 跳过 (url)
                    if (i < src.length && src[i] == '(') {
                        val rp = src.indexOf(')', i)
                        i = if (rp > 0) rp + 1 else i
                    }
                } else {
                    append(src[i]); i++
                }
            }

            src.startsWith("**", i) -> {
                val end = src.indexOf("**", i + 2)
                if (end > i) {
                    pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = C.text))
                    append(src.substring(i + 2, end))
                    pop()
                    i = end + 2
                } else {
                    append("**"); i += 2
                }
            }

            src[i] == '`' -> {
                val end = src.indexOf('`', i + 1)
                if (end > i) {
                    pushStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            color = C.accent,
                            background = Color(0x1AFFFFFF),
                            fontSize = 13.sp,
                        )
                    )
                    append(src.substring(i + 1, end))
                    pop()
                    i = end + 1
                } else {
                    append('`'); i++
                }
            }

            src[i] == '[' -> {
                val close = src.indexOf(']', i + 1)
                if (close > 0 && close + 1 < src.length && src[close + 1] == '(') {
                    val rp = src.indexOf(')', close)
                    if (rp > close) {
                        pushStyle(SpanStyle(color = C.accent))
                        append(src.substring(i + 1, close))
                        pop()
                        i = rp + 1
                    } else {
                        append(src[i]); i++
                    }
                } else {
                    append(src[i]); i++
                }
            }

            else -> {
                append(src[i]); i++
            }
        }
    }
}
