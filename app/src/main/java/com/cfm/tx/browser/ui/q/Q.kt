package com.cfm.tx.browser.ui.q

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.Haptics
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/**
 * 极简列表式界面构件（设置、关于这类页统一用它）。
 * 只做「标题 + 若干行」：行高 56dp、左 22dp 图标、右侧箭头或开关，组之间靠留白分隔，
 * 不画卡片描边。点击时整行轻微回弹并带一次触感，开关用位移+颜色过渡。
 */
@Composable
fun QPressable(
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val ctx = LocalContext.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 900f),
        label = "qpress",
    )
    Box(
        modifier
            .scale(scale)
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, interactionSource = source, indication = null) {
                Haptics.play(ctx, Haptics.Tap.Light)
                onClick()
            },
    ) { content() }
}

/** 页面骨架：底色 + 顶部居中标题 + 返回箭头 */
@Composable
fun QPage(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            QPressable(
                onClick = onBack,
                modifier = Modifier.align(Alignment.CenterStart).padding(start = 6.dp),
            ) {
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        "返回",
                        tint = C.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Text(
                title,
                style = T.body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = C.text),
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) { content() }
    }
}

@Composable
fun QGroup(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) { content() }
}

@Composable
fun QDivider(inset: Int = 56) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = inset.dp, end = 20.dp)
            .height(0.7.dp)
            .background(if (C.light) Color(0x14000000) else Color(0x1FFFFFFF)),
    )
}

@Composable
fun QRow(
    icon: ImageVector?,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    arrow: Boolean = true,
    enabled: Boolean = true,
    tint: Color = C.text,
    /** 只展示信息、点了不该有任何反应的行走这里，避免做成没结果的死入口 */
    static: Boolean = false,
    onClick: () -> Unit = {},
) {
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = T.body.copy(fontSize = 15.5.sp, color = C.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        subtitle,
                        style = T.sub.copy(fontSize = 12.5.sp, color = C.text3),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (value != null) {
                Text(value, style = T.sub.copy(fontSize = 13.sp, color = C.text3))
                Spacer(Modifier.width(4.dp))
            }
            if (arrow) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    null,
                    tint = C.text3.copy(alpha = 0.7f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    if (static) Box(Modifier.fillMaxWidth()) { body() }
    else QPressable(enabled = enabled, onClick = onClick, modifier = Modifier.fillMaxWidth()) { body() }
}

@Composable
fun QSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onToggle: (Boolean) -> Unit,
) {
    QPressable(enabled = enabled, onClick = { onToggle(!checked) }, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = T.body.copy(fontSize = 15.5.sp, color = C.text))
                if (subtitle != null) {
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle, style = T.sub.copy(fontSize = 12.5.sp, color = C.text3), lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.width(14.dp))
            QSwitch(checked = checked, onToggle = { onToggle(!checked) })
        }
    }
}

/** 44×26 开关：底色渐变 + 白点位移，靠动画过渡，不跳变 */
@Composable
fun QSwitch(checked: Boolean, onToggle: () -> Unit) {
    val ctx = LocalContext.current
    val knob by animateDpAsState(if (checked) 21.dp else 3.dp, spring(dampingRatio = 0.72f, stiffness = 700f), label = "knob")
    Box(
        Modifier
            .size(width = 44.dp, height = 26.dp)
            .background(
                if (checked) C.accent else (if (C.light) Color(0xFFD8D9DE) else Color(0xFF3A3D44)),
                RoundedCornerShape(13.dp),
            )
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                Haptics.play(ctx, Haptics.Tap.Toggle)
                onToggle()
            },
    ) {
        Box(
            Modifier
                .padding(start = knob, top = 3.dp)
                .size(20.dp)
                .background(Color.White, RoundedCornerShape(10.dp)),
        )
    }
}

@Composable
fun QSection(text: String) {
    Text(
        text,
        style = T.foot.copy(fontSize = 12.sp, color = C.text3),
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp),
    )
}

/** 顶部提示条：图标（或关闭叉）+ 标题副标题 + 右侧按钮 */
@Composable
fun QBanner(
    icon: ImageVector,
    title: String,
    subtitle: String,
    action: String,
    onClose: (() -> Unit)? = null,
    onAction: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .background(if (C.light) Color(0xFFEFF0F3) else Color(0xFF17191D), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (onClose != null) {
            QPressable(onClick = onClose) {
                Icon(Icons.Outlined.Close, "关闭", tint = C.text3, modifier = Modifier.size(16.dp))
            }
        } else {
            Icon(icon, null, tint = C.text, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body.copy(fontSize = 14.5.sp, color = C.text))
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = T.foot.copy(fontSize = 11.5.sp, color = C.text3))
        }
        QPressable(onClick = onAction) {
            Text(
                action,
                style = T.sub.copy(fontSize = 13.sp, color = Color.White),
                modifier = Modifier
                    .background(C.accent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}
