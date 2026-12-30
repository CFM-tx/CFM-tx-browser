package com.cfm.tx.browser.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.ui.theme.C

/**
 * 下拉刷新的指示器：手指往下拉时跟着转，拉过阈值松手就转圈等刷新。
 * 只画一个圆底 + 刷新箭头，不抢手势，手势由网页容器自己接管。
 */
@Composable
fun PullIndicator(progress: Float, refreshing: Boolean, modifier: Modifier = Modifier) {
    if (progress <= 0f && !refreshing) return

    val spin by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "spinValue",
    )

    Box(
        modifier = modifier
            .size(34.dp)
            .background(if (C.light) Color(0xF2FFFFFF) else Color(0xF21A1D22), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Refresh,
            contentDescription = if (refreshing) "正在刷新" else "松手刷新",
            tint = if (C.light) C.accent else Color(0xFFEAF1FF),
            modifier = Modifier
                .size(19.dp)
                .rotate(if (refreshing) spin else progress * 360f),
        )
    }
}
