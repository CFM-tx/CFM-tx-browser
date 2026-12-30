package com.cfm.tx.browser.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/** 半透明玻璃卡：填充 12% 白 + 0.6dp 发丝描边 + 20dp 圆角 */
fun Modifier.glass(
    radius: Dp = 20.dp,
    fill: Color = C.glass,
    stroke: Color = C.stroke,
): Modifier = this
    .clip(RoundedCornerShape(radius))
    .background(fill)
    .border(BorderStroke(0.6.dp, stroke), RoundedCornerShape(radius))

/** 按下回弹 + 无涟漪，替代 Material 默认按钮反馈 */
@Composable
fun Modifier.press(
    enabled: Boolean = true,
    tap: Haptics.Tap = Haptics.Tap.Light,
    onClick: () -> Unit,
): Modifier {
    val ctx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = tween(140),
        label = "press",
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClick = {
                Haptics.play(ctx, tap)
                onClick()
            },
        )
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    radius: Dp = 20.dp,
    fill: Color = C.glass,
    content: @Composable ColumnScope.() -> Unit,
) {
    val base = modifier.fillMaxWidth().glass(radius = radius, fill = fill)
    Column(
        modifier = if (onClick != null) base.press(onClick = onClick) else base,
        content = content,
    )
}

@Composable
fun PrimaryButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (enabled) C.accent else C.glassStrong)
            .press(enabled = enabled, tap = Haptics.Tap.Confirm, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = C.text, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, style = T.h3.copy(color = Color.White), maxLines = 1)
    }
}

@Composable
fun GhostButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(C.glassSoft)
            .border(BorderStroke(0.6.dp, C.stroke), RoundedCornerShape(20.dp))
            .press(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = C.text2, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = T.sub.copy(color = C.text))
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, onClick: () -> Unit, contentDesc: String? = null) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(C.glassSoft)
            .border(BorderStroke(0.6.dp, C.stroke), CircleShape)
            .press(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDesc, tint = C.text, modifier = Modifier.size(18.dp))
    }
}

/** iOS 式分段控件：容器半透明，选中项白底黑字 */
@Composable
fun Segment(items: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(36.dp)
            .glass(radius = 18.dp, fill = C.glassSoft),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(30.dp)
                    .padding(horizontal = 3.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(if (on) C.text else Color.Transparent)
                    .press(tap = Haptics.Tap.Toggle) { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = T.sub.copy(color = if (on) C.bg else C.text2),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun TopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable (RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            CircleIconButton(Icons.Outlined.ArrowBack, onBack, "返回")
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.h2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Text(subtitle, style = T.foot, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Row(verticalAlignment = Alignment.CenterVertically, content = trailing)
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = T.foot,
        modifier = modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
fun ErrorCard(message: String, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().glass(radius = 18.dp, fill = Color(0x1FFF453A)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.WarningAmber, null, tint = C.red, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("没拿到数据", style = T.h3.copy(color = C.red))
        }
        Spacer(Modifier.height(6.dp))
        Text(message, style = T.sub.copy(color = C.text2))
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            GhostButton("重试", icon = Icons.Outlined.Refresh, onClick = onRetry)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, desc: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(64.dp).clip(CircleShape).background(C.glassSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = C.text3, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = T.h3.copy(color = C.text2))
        Spacer(Modifier.height(6.dp))
        Text(desc, style = T.sub.copy(color = C.text3))
    }
}

/** 骨架屏：加载时不出现空白与转圈 */
@Composable
fun SkeletonBlock(height: Dp, modifier: Modifier = Modifier, radius: Dp = 14.dp) {
    val transition = rememberInfiniteTransition(label = "skel")
    val alpha by transition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.16f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha",
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(radius))
            .background(Color.White.copy(alpha = alpha)),
    )
}

@Composable
fun SkeletonList(rows: Int = 5) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        repeat(rows) { i ->
            Spacer(Modifier.height(10.dp))
            SkeletonBlock(height = if (i % 3 == 0) 64.dp else 52.dp)
        }
    }
}

@Composable
fun StatCell(label: String, value: String, modifier: Modifier = Modifier, tint: Color = C.text) {
    Column(modifier) {
        Text(value, style = T.h3.copy(color = tint))
        Spacer(Modifier.height(2.dp))
        Text(label, style = T.foot)
    }
}

/** 单行信息：左边标签，右边值，用于文件/提交的元信息 */
@Composable
fun KeyValueRow(key: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(key, style = T.sub.copy(color = C.text3), modifier = Modifier.width(76.dp))
        Text(value, style = T.sub.copy(color = C.text2), modifier = Modifier.weight(1f))
    }
}

@Composable
fun LoadingDots() {
    val transition = rememberInfiniteTransition(label = "dots")
    Row(verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val a by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(600, delayMillis = i * 150),
                    RepeatMode.Reverse,
                ),
                label = "dot$i",
            )
            Box(
                Modifier
                    .padding(horizontal = 2.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(C.accent.copy(alpha = a)),
            )
        }
    }
}

/** 带说明的开关行：标题 + 一行说明 + 右侧开关，点整行也能切 */
@Composable
fun ToggleRow(title: String, desc: String? = null, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(tap = Haptics.Tap.Toggle) { onToggle(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body.copy(fontSize = 15.sp))
            if (desc != null) {
                Spacer(Modifier.height(3.dp))
                Text(desc, style = T.foot.copy(lineHeight = 16.sp), maxLines = 2)
            }
        }
        Spacer(Modifier.width(12.dp))
        SmallSwitch(checked = checked)
    }
}


/** 开关本体（不改尺寸，只做底色与白点位移） */
@Composable
private fun SmallSwitch(checked: Boolean) {
    val x by androidx.compose.animation.core.animateDpAsState(
        if (checked) 21.dp else 3.dp,
        androidx.compose.animation.core.spring(dampingRatio = 0.72f, stiffness = 700f),
        label = "smallSwitch",
    )
    Box(
        Modifier
            .size(width = 44.dp, height = 26.dp)
            .background(
                if (checked) C.accent else C.strokeStrong,
                RoundedCornerShape(13.dp),
            ),
    ) {
        Box(
            Modifier
                .padding(start = x, top = 3.dp)
                .size(20.dp)
                .background(Color.White, RoundedCornerShape(10.dp)),
        )
    }
}

/** 一句短提示：只在需要告诉用户「生效了没有」的地方用 */
fun android.content.Context.toastShort(msg: String) {
    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
}
