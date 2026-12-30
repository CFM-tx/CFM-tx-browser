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

            // 更新源
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 20.dp, fill = C.glass)
                    .padding(16.dp),
            ) {
                Text("更新源", style = T.h3)
                Spacer(Modifier.height(10.dp))
                KeyValueRow("局域网", com.cfm.tx.browser.update.Updater.LAN_FEED)
                KeyValueRow("Git", com.cfm.tx.browser.update.Updater.GIT_FEED)
                KeyValueRow("镜像", com.cfm.tx.browser.update.Updater.GIT_MIRROR)
                Spacer(Modifier.height(8.dp))
                Text(
                    "地址只在这里显示，普通设置页不暴露。渠道选择在「关于 → 更新来源」。",
                    style = T.foot.copy(lineHeight = 17.sp),
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
