package com.cfm.tx.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.update.UpdateInfo
import com.cfm.tx.browser.update.Updater
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import kotlinx.coroutines.launch
import java.io.File
import com.cfm.tx.browser.logW

/** 更新面板：版本说明 + 下载进度 + 交给系统安装器 */
@Composable
fun UpdateSheet(info: UpdateInfo, currentVersion: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .glass(radius = 24.dp, fill = C.glass)
            .padding(20.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("发现新版本 ${info.versionName}", style = T.h2)
        Spacer(Modifier.height(4.dp))
        Text(
            "当前 $currentVersion · 新包 ${(info.size / 1024f / 1024f).let { "%.1f MB".format(it) }}" +
                (if (info.channel.isNotBlank()) " · 来自${info.channel}" else ""),
            style = T.foot,
        )
        if (info.notes.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(info.notes, style = T.sub.copy(color = C.text2, lineHeight = 20.sp))
        }

        info.changelog.forEach { group ->
            Spacer(Modifier.height(12.dp))
            Text(group.title, style = T.h3)
            Spacer(Modifier.height(4.dp))
            group.items.forEach { item ->
                Text("· $item", style = T.sub.copy(color = C.text2, lineHeight = 19.sp))
            }
        }

        error?.let {
            Spacer(Modifier.height(10.dp))
            Text(it, style = T.sub.copy(color = C.red, lineHeight = 18.sp))
        }

        Spacer(Modifier.height(16.dp))
        if (downloading) {
            Spacer(Modifier.height(6.dp))
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(C.glassStrong, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)),
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(6.dp)
                        .background(C.accent, androidx.compose.foundation.shape.RoundedCornerShape(3.dp)),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("下载中 ${(progress * 100).toInt()}%", style = T.foot.copy(color = C.accent))
        }

        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PrimaryButton(
                text = when {
                    apk != null -> "安装"
                    downloading -> "下载中…"
                    else -> "立即更新"
                },
                modifier = Modifier.weight(1f),
                enabled = !downloading,
                onClick = {
                    val ready = apk
                    if (ready != null) {
                        Updater.install(ctx, ready)
                        return@PrimaryButton
                    }
                    downloading = true
                    error = null
                    scope.launch {
                        try {
                            val file = Updater.download(ctx, info) { done, total ->
                                progress = if (total > 0) done.toFloat() / total else 0f
                            }
                            apk = file
                        } catch (e: Exception) {
                            logW("更新下载", e)
                            error = e.message ?: "下载失败"
                        } finally {
                            downloading = false
                        }
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            GhostButton("稍后", onClick = onDismiss)
        }
    }
}
