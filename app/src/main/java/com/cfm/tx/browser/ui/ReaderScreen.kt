package com.cfm.tx.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/** 阅读模式：正文抽出来单独看，字号可调，不受站点排版和浮层干扰 */
@Composable
fun ReaderScreen(
    title: String,
    url: String,
    text: String,
    onBack: () -> Unit,
) {
    var size by remember { mutableStateOf(17f) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(
            title = "阅读模式",
            subtitle = url.substringAfter("://").substringBefore('/'),
            onBack = onBack,
            trailing = {
                Text("A-", style = T.sub.copy(color = C.text2), modifier = Modifier.press {
                    size = (size - 1f).coerceAtLeast(13f)
                })
                Spacer(Modifier.width(14.dp))
                Text("A+", style = T.sub.copy(color = C.accent), modifier = Modifier.press {
                    size = (size + 1f).coerceAtMost(26f)
                })
            },
        )

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .glass(radius = 20.dp, fill = C.glassSoft)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
        ) {
            Text(title.ifBlank { "无标题" }, style = T.h2, lineHeight = 30.sp)
            Spacer(Modifier.height(12.dp))
            if (text.isBlank()) {
                Text(
                    "这一页没取到正文，可能是纯图或还没渲染完。回网页刷新一下再试。",
                    style = T.sub.copy(color = C.text3, lineHeight = 22.sp),
                )
            } else {
                Text(
                    text,
                    style = T.sub.copy(color = C.text, fontSize = size.sp, lineHeight = (size * 1.65f).sp),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** 下载管理：读系统 DownloadManager 的任务，进度实时刷 */
@Composable
fun DownloadsScreen(onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val dm = remember { ctx.getSystemService(android.app.DownloadManager::class.java) }
    var rows by remember { mutableStateOf(listOf<DownloadRow>()) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            rows = queryDownloads(dm)
            kotlinx.coroutines.delay(1000)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar("下载", subtitle = "存到 Download/HIMI", onBack = onBack)

        if (rows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("还没有下载任务", style = T.sub.copy(color = C.text3))
            }
            return@Column
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            rows.forEach { row ->
                GlassCard {
                    Column(Modifier.padding(14.dp)) {
                        Text(row.title, style = T.sub.copy(color = C.text), maxLines = 2)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            row.statusText,
                            style = T.foot.copy(
                                color = if (row.status == android.app.DownloadManager.STATUS_SUCCESSFUL) C.green else C.text3,
                            ),
                        )
                        if (row.status == android.app.DownloadManager.STATUS_RUNNING && row.total > 0) {
                            Spacer(Modifier.height(8.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .background(C.glassStrong, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)),
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((row.done.toFloat() / row.total).coerceIn(0f, 1f))
                                        .height(4.dp)
                                        .background(C.accent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)),
                                )
                            }
                        }
                        if (row.status == android.app.DownloadManager.STATUS_SUCCESSFUL) {
                            Spacer(Modifier.height(10.dp))
                            GhostButton("打开") {
                                runCatching {
                                    ctx.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW).apply {
                                            setDataAndType(row.uri, row.mime)
                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

data class DownloadRow(
    val id: Long,
    val title: String,
    val status: Int,
    val done: Long,
    val total: Long,
    val mime: String,
    val uri: android.net.Uri?,
    val statusText: String,
)

private fun queryDownloads(dm: android.app.DownloadManager): List<DownloadRow> {
    val out = mutableListOf<DownloadRow>()
    val cursor = dm.query(android.app.DownloadManager.Query()) ?: return out
    cursor.use { c ->
        while (c.moveToNext()) {
            val id = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_ID))
            val title = c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TITLE)).orEmpty()
            val status = c.getInt(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_STATUS))
            val done = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val mime = c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_MEDIA_TYPE)).orEmpty()
            val label = c.getString(c.getColumnIndexOrThrow(android.app.DownloadManager.COLUMN_LOCAL_URI)).orEmpty()
            out.add(
                DownloadRow(
                    id = id,
                    title = title,
                    status = status,
                    done = done,
                    total = total,
                    mime = mime.ifBlank { "application/octet-stream" },
                    uri = dm.getUriForDownloadedFile(id),
                    statusText = when (status) {
                        android.app.DownloadManager.STATUS_PENDING -> "排队中"
                        android.app.DownloadManager.STATUS_RUNNING ->
                            "${fmtSize(done)} / ${if (total > 0) fmtSize(total) else "未知大小"}"

                        android.app.DownloadManager.STATUS_PAUSED -> "已暂停"
                        android.app.DownloadManager.STATUS_SUCCESSFUL -> "已完成 · ${fmtSize(total)} · $label"
                        else -> "失败（码 $status）"
                    },
                ),
            )
        }
    }
    return out.reversed()
}

private fun fmtSize(bytes: Long): String = when {
    bytes <= 0 -> "0 B"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.0f KB".format(bytes / 1024f)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / 1024f / 1024f)
    else -> "%.2f GB".format(bytes / 1024f / 1024f / 1024f)
}
