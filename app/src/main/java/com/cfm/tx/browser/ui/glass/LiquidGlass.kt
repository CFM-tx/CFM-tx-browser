package com.cfm.tx.browser.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.ui.theme.C

/**
 * 液态玻璃材质：三档固定材质，页面里不许再自造背景。
 *
 * 观感对齐 LiquidGlass-Vue（半透明填充 + 折射描边 + 掠光扫带 + 边缘弯折错觉），
 * 但只做 Android 上能稳定跑的部分：不做实时高斯——WebView 内容是独立合成层，
 * 抓帧模糊既掉帧又大概率抓到黑块。
 */
enum class GlassMaterial(
    /** 填充顶部/底部的不透明度（深色模式） */
    val fillTopDark: Float,
    val fillBottomDark: Float,
    /** 折射描边强度 */
    val rim: Float,
    /** 顶部光泽 */
    val sheen: Float,
    /** 斜向掠光扫带 */
    val streak: Float,
) {
    /** 透细节、边缘折射明显：地址栏、悬浮按钮 */
    Liquid(0.16f, 0.055f, 0.62f, 0.16f, 0.10f),

    /** 柔化背景、突出文字：菜单卡、面板、弹层 */
    Frosted(0.24f, 0.14f, 0.34f, 0.08f, 0.05f),

    /** 磨砂 + 强边缘高光：可点击、可拖动的控件 */
    Hybrid(0.20f, 0.09f, 0.50f, 0.13f, 0.08f),
}

/** 直接贴到已有容器上的玻璃底（替换原来的 .glass(fill = …)，不改结构） */
fun Modifier.liquidGlass(
    material: GlassMaterial = GlassMaterial.Hybrid,
    radius: Dp = 24.dp,
    solid: Color? = null,
    pressed: Boolean = false,
    shadow: Boolean = true,
): Modifier {
    val shape = RoundedCornerShape(radius)
    var m = this
    if (shadow) {
        m = m.shadow(
            elevation = 14.dp,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.26f),
            spotColor = Color.Black.copy(alpha = 0.32f),
        )
    }
    return m
        .clip(shape)
        .drawBehind { drawGlass(material, radius.toPx(), pressed, solid) }
}

/** 玻璃面板：需要独立一层的场合用这个 */
@Composable
fun GlassPanel(
    material: GlassMaterial = GlassMaterial.Hybrid,
    radius: Dp = 24.dp,
    modifier: Modifier = Modifier,
    pressed: Boolean = false,
    solid: Color? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.liquidGlass(material, radius, solid, pressed)) {
        content()
    }
}

/** 给需要强调的玻璃加一层品牌色调（AI 按钮、状态提示） */
fun accentGlass(color: Color, alpha: Float = 0.22f): Color =
    if (C.light) color.copy(alpha = alpha * 0.7f) else color.copy(alpha = alpha)

private fun DrawScope.drawGlass(
    material: GlassMaterial,
    radius: Float,
    pressed: Boolean,
    solid: Color?,
) {
    val light = C.light
    val boost = if (pressed) 1.35f else 1f
    val w = size.width
    val h = size.height
    val corner = CornerRadius(radius, radius)

    val fillTop = if (light) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = material.fillTopDark)
    val fillBottom = if (light) Color.White.copy(alpha = 0.62f) else Color.White.copy(alpha = material.fillBottomDark)
    val rimTop = Color.White.copy(alpha = (if (light) 0.95f else material.rim).coerceAtMost(1f))
    val rimMid = Color.White.copy(alpha = if (light) 0.25f else material.rim * 0.12f)
    val rimBottom = Color.White.copy(alpha = if (light) 0.45f else material.rim * 0.55f)

    // 0) 实底：浅色下页面文字不透上来
    drawRect(solid ?: if (light) Color(0xF2FFFFFF) else Color(0x0E0E12))

    // 1) 填充：上亮下暗，模拟玻璃厚度
    drawRect(Brush.verticalGradient(listOf(fillTop, fillBottom), startY = 0f, endY = h))

    // 2) 顶部光泽
    drawRect(
        Brush.verticalGradient(
            listOf(Color.White.copy(alpha = material.sheen * boost), Color.Transparent),
            startY = 0f,
            endY = h * 0.42f,
        ),
    )

    // 3) 底部回光
    drawRect(
        Brush.verticalGradient(
            listOf(Color.Transparent, Color.White.copy(alpha = 0.05f * boost)),
            startY = h * 0.62f,
            endY = h,
        ),
    )

    // 4) 斜向掠光：LiquidGlass 招牌的那道光
    if (material.streak > 0f) {
        drawRect(
            Brush.linearGradient(
                listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = material.streak * boost),
                    Color.White.copy(alpha = material.streak * 0.35f * boost),
                    Color.Transparent,
                ),
                start = Offset(w * 0.12f, 0f),
                end = Offset(w * 0.62f, h),
            ),
        )
    }

    // 5) 折射描边：左上亮、中部几乎无、右下回光
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(rimTop, rimMid, rimBottom),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        cornerRadius = corner,
        size = Size(w, h),
        style = Stroke(width = 1.dp.toPx()),
    )

    // 6) 内层第二道描边：让边缘像把背景弯了一下
    val inset = 2.dp.toPx()
    if (w > inset * 2 && h > inset * 2) {
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.10f * boost),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.07f * boost),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2, h - inset * 2),
            cornerRadius = CornerRadius(radius - inset, radius - inset),
            style = Stroke(width = 0.8.dp.toPx()),
        )
    }
}
