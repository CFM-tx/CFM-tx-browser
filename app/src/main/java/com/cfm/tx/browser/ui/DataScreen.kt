package com.cfm.tx.browser.ui

import android.webkit.WebStorage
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 时间范围：Chrome 那五档 */
private enum class Range(val label: String, val millis: Long) {
    HOUR("过去 1 小时", 60L * 60 * 1000),
    DAY("过去 24 小时", 24L * 60 * 60 * 1000),
    WEEK("过去 7 天", 7L * 24 * 60 * 60 * 1000),
    MONTH("过去 4 周", 28L * 24 * 60 * 60 * 1000),
    ALL("全部时间", Long.MAX_VALUE),
}

/**
 * 删除浏览数据：按时间范围删，分项勾选，一次落库。
 * 勾掉「标签页」会连当前打开的页面一起关。
 */
@Composable
fun DataScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val store = app.store

    var range by remember { mutableStateOf(Range.HOUR) }
    var pickRange by remember { mutableStateOf(false) }
    var keepHistory by remember { mutableStateOf(true) }
    var keepCookies by remember { mutableStateOf(true) }
    var keepCache by remember { mutableStateOf(true) }
    var keepTabs by remember { mutableStateOf(false) }
    var keepSite by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var cacheSize by remember { mutableStateOf(0L) }

    val cutoff = remember(range) {
        if (range == Range.ALL) 0L else System.currentTimeMillis() - range.millis
    }
    val historyCount = remember(cutoff, done) {
        if (range == Range.ALL) store.history.value.size
        else store.history.value.count { it.time >= cutoff }
    }

    LaunchedEffect(done) {
        cacheSize = withContext(Dispatchers.IO) {
            var total = 0L
            runCatching { File(ctx.cacheDir.absolutePath).walkTopDown().forEach { if (it.isFile) total += it.length() } }
            total
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(title = "删除浏览数据", onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 18.dp, fill = C.glass)
                    .press { pickRange = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("时间范围", style = T.body, modifier = Modifier.weight(1f))
                Text(range.label, style = T.sub.copy(color = C.text2))
                Spacer(Modifier.size(4.dp))
                Icon(Icons.Outlined.ExpandMore, null, tint = C.text3, modifier = Modifier.size(18.dp))
            }

            Spacer(Modifier.height(14.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .glass(radius = 18.dp, fill = C.glass)
                    .padding(vertical = 4.dp),
            ) {
                DataRow(
                    Icons.Outlined.History,
                    "浏览记录",
                    when {
                        historyCount > 0 -> "$historyCount 条，来自已访问的页面"
                        done -> "已清空"
                        else -> "该范围内没有记录"
                    },
                    keepHistory,
                ) { keepHistory = !keepHistory }
                DataRow(
                    Icons.Outlined.Cookie,
                    "Cookie 和网站数据",
                    "会让大多数网站退出登录",
                    keepCookies,
                ) { keepCookies = !keepCookies }
                DataRow(
                    Icons.Outlined.Image,
                    "缓存的图片和文件",
                    if (cacheSize > 0) "${mb(cacheSize)}，删后部分站点首次打开会慢一点" else "计算中…",
                    keepCache,
                ) { keepCache = !keepCache }
                DataRow(
                    Icons.Outlined.Layers,
                    "标签页",
                    "${app.tabs.tabs.size} 个标签页，删后回到起始页",
                    keepTabs,
                ) { keepTabs = !keepTabs }
                DataRow(
                    Icons.Outlined.Tune,
                    "网站设置",
                    "站点级的缩放、桌面版等偏好",
                    keepSite,
                ) { keepSite = !keepSite }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                if (done) "已删除所选数据" else "收藏和书签不受影响，只会动上面勾中的项目。",
                style = T.foot.copy(
                    color = if (done) C.green else C.text3,
                    lineHeight = 17.sp,
                ),
            )
            Spacer(Modifier.height(16.dp))
        }

        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
            PrimaryButton(
                text = "删除数据",
                modifier = Modifier.fillMaxWidth(),
                enabled = keepHistory || keepCookies || keepCache || keepTabs || keepSite,
            ) {
                val cut = if (range == Range.ALL) 0L else System.currentTimeMillis() - range.millis
                if (keepHistory) store.clearHistorySince(cut)
                if (keepCookies) app.tabs.clearBrowsingData()
                if (keepCache) app.tabs.clearCacheOnly()
                if (keepSite) {
                    WebStorage.getInstance().deleteAllData()
                    app.tabs.applyZoom(store.pageZoom.value)
                }
                if (keepTabs) app.tabs.closeAll()
                done = true
            }
        }
    }

    if (pickRange) {
        Sheet(onDismiss = { pickRange = false }) {
            Column(Modifier.fillMaxWidth()) {
                Text("时间范围", style = T.h3, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                Range.entries.forEach { r ->
                    val on = r == range
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .press { range = r; pickRange = false }
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(r.label, style = T.body.copy(color = if (on) C.accent else C.text), modifier = Modifier.weight(1f))
                        if (on) Icon(Icons.Outlined.Check, null, tint = C.accent, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun DataRow(
    icon: ImageVector,
    title: String,
    desc: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(34.dp)
                .background(C.glassSoft, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = C.text2, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body)
            Spacer(Modifier.height(2.dp))
            Text(desc, style = T.foot, lineHeight = 16.sp)
        }
        Spacer(Modifier.size(10.dp))
        CheckMark(checked)
    }
}

@Composable
private fun CheckMark(checked: Boolean) {
    Box(
        Modifier
            .size(22.dp)
            .background(if (checked) C.accent else C.glassSoft, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Icons.Outlined.Check, null, tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(15.dp))
        else Icon(Icons.Outlined.CheckCircle, null, tint = C.text3.copy(alpha = 0.35f), modifier = Modifier.size(14.dp))
    }
}

private fun mb(bytes: Long): String = when {
    bytes <= 0 -> "0 B"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> "%.1f MB".format(bytes / 1024f / 1024f)
}
