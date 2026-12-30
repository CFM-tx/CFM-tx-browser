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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/** 菜单里所有动作：界面层只管收集状态，菜单自己不做业务 */
class MenuActions(
    val onNewTab: () -> Unit = {},
    val onNewIncognito: () -> Unit = {},
    val onHistory: () -> Unit = {},
    val onDownloads: () -> Unit = {},
    val onToggleBookmark: () -> Unit = {},
    val onAddShortcut: () -> Unit = {},
    val onCopyLink: () -> Unit = {},
    val onShare: () -> Unit = {},
    val onFind: () -> Unit = {},
    val onZoom: () -> Unit = {},
    val onRead: () -> Unit = {},
    val onMedia: () -> Unit = {},
    val onPrint: () -> Unit = {},
    val onToggleDesktop: () -> Unit = {},
    val onToggleDark: () -> Unit = {},
    val onLibrary: () -> Unit = {},
    val onAi: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onCustomizeHome: () -> Unit = {},
)

/**
 * 统一菜单：顶部四个常用入口 + 三组功能。
 * 全应用只保留「底栏导航」和「这个菜单」两个入口，避免功能散落各处。
 */
@Composable
fun BrowseMenu(
    hasPage: Boolean,
    bookmarked: Boolean,
    desktopUa: Boolean,
    forceDark: Boolean,
    mediaCount: Int,
    zoom: Int,
    actions: MenuActions,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(C.scrim)
            .press(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .glass(radius = 24.dp, fill = C.sheet),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
            ) {
                // 常用四宫格
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    QuickTile(Icons.Outlined.Add, "新建标签页") { actions.onNewTab() }
                    QuickTile(Icons.Outlined.VisibilityOff, "无痕标签页") { actions.onNewIncognito() }
                    QuickTile(Icons.Outlined.History, "历史记录") { actions.onHistory() }
                    QuickTile(Icons.Outlined.Download, "下载内容") { actions.onDownloads() }
                }

                GroupLabel("当前网页")
                MenuRow(
                    icon = if (bookmarked) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    label = if (bookmarked) "移除书签" else "添加书签",
                    enabled = hasPage,
                ) { actions.onToggleBookmark() }
                MenuRow(Icons.Outlined.Add, "添加到主屏幕", enabled = hasPage) { actions.onAddShortcut() }
                MenuRow(Icons.Outlined.ContentCopy, "复制链接地址", enabled = hasPage) { actions.onCopyLink() }
                MenuRow(Icons.Outlined.Share, "分享", enabled = hasPage) { actions.onShare() }
                MenuRow(Icons.Outlined.Search, "在网页中查找", enabled = hasPage) { actions.onFind() }
                MenuRow(Icons.Outlined.MenuBook, "阅读模式", enabled = hasPage) { actions.onRead() }
                MenuRow(
                    Icons.Outlined.PlayCircle,
                    if (mediaCount > 0) "播放视频（$mediaCount）" else "播放视频",
                    enabled = hasPage,
                ) { actions.onMedia() }
                MenuRow(Icons.Outlined.Print, "打印", enabled = hasPage) { actions.onPrint() }

                GroupLabel("显示")
                MenuRow(
                    Icons.Outlined.ZoomIn,
                    "页面缩放",
                    trailing = "$zoom%",
                ) { actions.onZoom() }
                MenuRow(
                    Icons.Outlined.DesktopWindows,
                    if (desktopUa) "桌面版网站（已开）" else "桌面版网站",
                    trailing = if (desktopUa) "开" else "关",
                ) { actions.onToggleDesktop() }
                MenuRow(
                    Icons.Outlined.DarkMode,
                    if (forceDark) "网页强制深色（已开）" else "网页强制深色",
                    trailing = if (forceDark) "开" else "关",
                ) { actions.onToggleDark() }

                GroupLabel("应用")
                MenuRow(Icons.Outlined.Bookmarks, "书签与历史记录") { actions.onLibrary() }
                MenuRow(Icons.Outlined.Home, "自定义新标签页") { actions.onCustomizeHome() }
                MenuRow(Icons.Outlined.AutoAwesome, "AI 助手", enabled = hasPage) { actions.onAi() }
                MenuRow(Icons.Outlined.Settings, "设置") { actions.onSettings() }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text,
        style = T.foot.copy(color = C.text3),
        modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 2.dp),
    )
}

@Composable
private fun QuickTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = 2.dp)
            .press(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).glass(radius = 14.dp, fill = C.glassSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = C.text, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = T.foot.copy(color = C.text2))
    }
}

@Composable
private fun MenuRow(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            null,
            tint = if (enabled) C.text else C.text3.copy(alpha = 0.4f),
            modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(14.dp))
        Text(
            label,
            style = T.body.copy(color = if (enabled) C.text else C.text3.copy(alpha = 0.4f)),
            modifier = Modifier.weight(1f),
        )
        if (trailing != null) {
            Text(trailing, style = T.sub.copy(color = C.text3))
        }
    }
}
