package com.cfm.tx.browser.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * 设计令牌（与 HIMI / DevicePulse 同一套语义）：
 * 深石墨底 + 半透明玻璃卡 + 发丝描边 + 系统式蓝，全部按数值自绘，不使用 Material 默认观感。
 */
object C {
    /** 是否浅色模式：唯一开关，改它就整体换肤（Compose 读状态会自动重组） */
    var light by mutableStateOf(false)

    val bg: Color get() = if (light) Color(0xFFF4F4F7) else Color(0xFF08080A)
    val glass: Color get() = if (light) Color(0xF2FFFFFF) else Color(0x12FFFFFF)
    val glassSoft: Color get() = if (light) Color(0xE6FFFFFF) else Color(0x0AFFFFFF)
    val glassStrong: Color get() = if (light) Color(0xFFFFFFFF) else Color(0x1FFFFFFF)
    val stroke: Color get() = if (light) Color(0x1F000000) else Color(0x1AFFFFFF)
    val strokeStrong: Color get() = if (light) Color(0x33000000) else Color(0x33FFFFFF)

    /** 浮层遮罩：浅色下用浅一点的暗罩，否则整屏发黑 */
    val scrim: Color get() = if (light) Color(0x40000000) else Color(0x99000000)

    /** 浮层（菜单/面板）在浅色下需要更实的底，否则网页文字会透上来 */
    val sheet: Color get() = if (light) Color(0xFFFBFBFD) else Color(0xF0121216)

    val text: Color get() = if (light) Color(0xFF141416) else Color(0xFFF5F6F8)
    val text2: Color get() = if (light) Color(0xB0141416) else Color(0xB0F5F6F8)
    val text3: Color get() = if (light) Color(0x73141416) else Color(0x73F5F6F8)

    val accent: Color get() = Color(0xFF0A84FF)
    val green: Color get() = if (light) Color(0xFF1FA84A) else Color(0xFF30D158)
    val orange: Color get() = if (light) Color(0xFFC46A00) else Color(0xFFFF9F0A)
    val red: Color get() = if (light) Color(0xFFD6352C) else Color(0xFFFF453A)
    val purple: Color get() = if (light) Color(0xFF8A3FD1) else Color(0xFFBF5AF2)
    val teal: Color get() = Color(0xFF40C8E0)
}

object T {
    val title: TextStyle get() = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp, color = C.text)
    val h2: TextStyle get() = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = C.text)
    val h3: TextStyle get() = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.text)
    val body: TextStyle get() = TextStyle(fontSize = 15.sp, color = C.text)
    val bodyDim: TextStyle get() = TextStyle(fontSize = 15.sp, color = C.text2)
    val sub: TextStyle get() = TextStyle(fontSize = 13.sp, color = C.text2)
    val foot: TextStyle get() = TextStyle(fontSize = 11.sp, color = C.text3, letterSpacing = 0.2.sp)
    val mono: TextStyle get() = TextStyle(fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, color = C.text, lineHeight = 18.sp)
    val monoSmall: TextStyle get() = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = C.text2)
}

/** 按语言给个色点，纯装饰 */
fun languageColor(name: String?): Color = when (name?.lowercase()) {
    "kotlin" -> Color(0xFFA97BFF)
    "java" -> Color(0xFFB07219)
    "python" -> Color(0xFF3572A5)
    "javascript" -> Color(0xFFF1E05A)
    "typescript" -> Color(0xFF3178C6)
    "go" -> Color(0xFF00ADD8)
    "rust" -> Color(0xFFDEA584)
    "swift" -> Color(0xFFF05138)
    "c" -> Color(0xFF555555)
    "c++" -> Color(0xFFF34B7D)
    "shell" -> Color(0xFF89E051)
    "html" -> Color(0xFFE34C26)
    "css" -> Color(0xFF563D7C)
    "vue" -> Color(0xFF41B883)
    "dart" -> Color(0xFF00B4AB)
    else -> C.text3
}
