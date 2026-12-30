package com.cfm.tx.browser.ui.theme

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
    val bg = Color(0xFF08080A)
    val glass = Color(0x12FFFFFF)
    val glassSoft = Color(0x0AFFFFFF)
    val glassStrong = Color(0x1FFFFFFF)
    val stroke = Color(0x1AFFFFFF)
    val strokeStrong = Color(0x33FFFFFF)

    val text = Color(0xFFF5F6F8)
    val text2 = Color(0xB0F5F6F8)
    val text3 = Color(0x73F5F6F8)

    val accent = Color(0xFF0A84FF)
    val green = Color(0xFF30D158)
    val orange = Color(0xFFFF9F0A)
    val red = Color(0xFFFF453A)
    val purple = Color(0xFFBF5AF2)
    val teal = Color(0xFF40C8E0)
}

object T {
    val title = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.6).sp, color = C.text)
    val h2 = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp, color = C.text)
    val h3 = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = C.text)
    val body = TextStyle(fontSize = 15.sp, color = C.text)
    val bodyDim = TextStyle(fontSize = 15.sp, color = C.text2)
    val sub = TextStyle(fontSize = 13.sp, color = C.text2)
    val foot = TextStyle(fontSize = 11.sp, color = C.text3, letterSpacing = 0.2.sp)
    val mono = TextStyle(fontSize = 12.5.sp, fontFamily = FontFamily.Monospace, color = C.text, lineHeight = 18.sp)
    val monoSmall = TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = C.text2)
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
