package com.cfm.tx.browser.ui

import android.os.Build
import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.AnnotatedString
import com.cfm.tx.browser.BuildConfig
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/**
 * 开发者选项：常规设置里不出现，只有在「关于」卡片上连点 7 次才会打开。
 * 这里放的都是不该打扰普通使用的东西：触感强度、内核信息、更新源地址。
 */
@Composable
fun DevScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val store = app.store
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(title = "开发者选项", subtitle = "在「关于」上连点 7 次进入", onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            // 触感反馈
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 20.dp, fill = C.glass)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Vibration, null, tint = C.text2, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("触感反馈", style = T.h3)
                }
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    "点击震动",
                    "按下按钮、行、磁贴时的短震动，全 App 统一",
                    store.hapticLevel.value > 0,
                ) { on ->
                    store.setHapticLevel(if (on) 2 else 0)
                    Haptics.level = store.hapticLevel.value
                    if (on) Haptics.play(ctx, Haptics.Tap.Confirm)
                }
                if (store.hapticLevel.value > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text("强度", style = T.body)
                    Spacer(Modifier.height(8.dp))
                    val labels = listOf("轻", "标准", "明显")
                    Segment(
                        items = labels,
                        selected = (store.hapticLevel.value - 1).coerceIn(0, 2),
                        onSelect = { idx ->
                            store.setHapticLevel(idx + 1)
                            Haptics.level = store.hapticLevel.value
                            Haptics.play(ctx, Haptics.Tap.Toggle)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton("试一下") { Haptics.play(ctx, Haptics.Tap.Confirm) }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "分档：轻按 9ms、切换 12ms、确认 16ms、长按 22ms、错误 30ms；强度档只做整体缩放。",
                    style = T.foot.copy(lineHeight = 17.sp),
                )
            }

            // 设备与内核
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 20.dp, fill = C.glass)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Build, null, tint = C.text2, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("设备与内核", style = T.h3)
                }
                Spacer(Modifier.height(10.dp))
                KeyValueRow("版本", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                KeyValueRow("构建", BuildConfig.BUILD_TYPE)
                KeyValueRow("设备", "${Build.MANUFACTURER} ${Build.MODEL}")
                KeyValueRow("系统", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                KeyValueRow(
                    "WebView",
                    runCatching { WebSettings.getDefaultUserAgent(ctx).substringAfter("Chrome/").substringBefore(' ') }
                        .getOrDefault("-"),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "内核由系统的 Android System WebView 提供，版本跟着系统和商店走，App 内改不了。",
                    style = T.foot.copy(lineHeight = 17.sp),
                )
            }

            // 本地日志
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 20.dp, fill = C.glass)
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("本地日志", style = T.h3, modifier = Modifier.weight(1f))
                    Text(com.cfm.tx.browser.AppLog.sizeText(), style = T.foot.copy(color = C.text3))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "只写在手机本地（files/logs，每 3 天自动清空一次），不上传任何地方。",
                    style = T.foot.copy(lineHeight = 17.sp, color = C.text3),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    com.cfm.tx.browser.AppLog.tail(24),
                    style = T.monoSmall.copy(lineHeight = 16.sp),
                )
                Spacer(Modifier.height(10.dp))
                Row {
                    GhostButton("复制最近 200 行") {
                        clipboard.setText(AnnotatedString(com.cfm.tx.browser.AppLog.tail(200)))
                    }
                    Spacer(Modifier.width(10.dp))
                    GhostButton("清空日志") { com.cfm.tx.browser.AppLog.clear() }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
