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
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.ui.glass.GlassMaterial
import com.cfm.tx.browser.ui.glass.liquidGlass
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.q.QPressable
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
    val onReload: () -> Unit = {},
    val onTabs: () -> Unit = {},
)

/**
 * 统一菜单：上半是两排常用图标（不带底色块，纯图标 + 文字），
 * 下半是当前网页与显示类条目。全应用只保留底栏与这个菜单两个入口。
 */
@Composable
fun BrowseMenu(
    hasPage: Boolean,
    bookmarked: Boolean,
    desktopUa: Boolean,
    forceDark: Boolean,
    mediaCount: Int,
    zoom: Int,
    pageTitle: String,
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
                .padding(horizontal = 10.dp, vertical = 16.dp)
                .liquidGlass(
                    GlassMaterial.Frosted,
                    26.dp,
                    solid = if (C.light) Color(0xF7FFFFFF) else C.sheet,
                ),
        ) {
            // 头部：站点图标 + 名称 + 保护状态 + 右上两个圆钮
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(42.dp)
                        .background(if (C.light) Color(0xFFEFF0F3) else Color(0x14FFFFFF), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Language,
                        null,
                        tint = C.text2,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        pageTitle.ifBlank { "HiMi 浏览器" },
                        style = T.body.copy(fontSize = 15.sp, color = C.text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("浏览隐私安全保护中", style = T.foot.copy(color = C.text3))
                }
                MenuCircle(Icons.Outlined.Add, "新建标签页") { actions.onNewTab() }
                MenuCircle(Icons.Outlined.Settings, "设置") { actions.onSettings() }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // 两排常用图标
                Column(Modifier.fillMaxWidth().padding(top = 14.dp, start = 8.dp, end = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        GridTile(Icons.Outlined.Bookmarks, "书签") { actions.onLibrary() }
                        GridTile(Icons.Outlined.Download, "下载/文件") { actions.onDownloads() }
                        GridTile(Icons.Outlined.MenuBook, "阅读模式") { actions.onRead() }
                        GridTile(Icons.Outlined.Share, "分享") { actions.onShare() }
                        GridTile(Icons.Outlined.Refresh, "刷新") { actions.onReload() }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        GridTile(Icons.Outlined.History, "历史") { actions.onHistory() }
                        GridTile(
                            if (bookmarked) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            if (bookmarked) "移除书签" else "加入书签",
                        ) { actions.onToggleBookmark() }
                        GridTile(Icons.Outlined.DesktopWindows, "多窗口") { actions.onTabs() }
                        GridTile(Icons.Outlined.DarkMode, "暗夜模式") { actions.onToggleDark() }
                        GridTile(Icons.Outlined.VisibilityOff, "无痕") { actions.onNewIncognito() }
                    }
                }

                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 16.dp)
                        .height(0.7.dp)
                        .background(if (C.light) Color(0x14000000) else Color(0x1FFFFFFF)),
                )

                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
                    Text("当前网页", style = T.foot.copy(color = C.text3), modifier = Modifier.weight(1f))
                    Text("${zoom}%", style = T.foot.copy(color = C.text3))
                }

                MenuRow(Icons.Outlined.Home, "添加到主屏幕", enabled = hasPage) { actions.onAddShortcut() }
                MenuRow(Icons.Outlined.ContentCopy, "复制链接地址", enabled = hasPage) { actions.onCopyLink() }
                MenuRow(Icons.Outlined.Search, "在网页中查找", enabled = hasPage) { actions.onFind() }
                MenuRow(
                    Icons.Outlined.PlayCircle,
                    if (mediaCount > 0) "播放视频（$mediaCount）" else "播放视频",
                    enabled = hasPage,
                ) { actions.onMedia() }
                MenuRow(Icons.Outlined.ZoomIn, "页面缩放", enabled = hasPage) { actions.onZoom() }
                MenuRow(Icons.Outlined.DesktopWindows, "桌面版网站", trailing = if (desktopUa) "开" else "关") {
                    actions.onToggleDesktop()
                }
                MenuRow(Icons.Outlined.DarkMode, "网页强制深色", trailing = if (forceDark) "开" else "关") {
                    actions.onToggleDark()
                }
                MenuRow(Icons.Outlined.Print, "打印", enabled = hasPage) { actions.onPrint() }
                MenuRow(Icons.Outlined.Bookmarks, "书签与历史记录") { actions.onLibrary() }
                MenuRow(Icons.Outlined.Home, "自定义新标签页") { actions.onCustomizeHome() }
                MenuRow(Icons.Outlined.Settings, "设置") { actions.onSettings() }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun MenuCircle(icon: ImageVector, desc: String, onClick: () -> Unit) {
    QPressable(onClick = onClick) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (C.light) Color(0xFFEFF0F3) else Color(0x14FFFFFF), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, desc, tint = C.text, modifier = Modifier.size(20.dp))
        }
    }
}

/** 图标 + 文字，不带底色块（照参考图那种轻的排法） */
@Composable
private fun GridTile(icon: ImageVector, label: String, onClick: () -> Unit) {
    QPressable(onClick = onClick) {
        Column(
            Modifier
                .width(62.dp)
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, label, tint = C.text, modifier = Modifier.size(23.dp))
            Spacer(Modifier.height(7.dp))
            Text(
                label,
                style = T.foot.copy(fontSize = 11.sp, color = C.text2),
                maxLines = 1,
            )
        }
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
    QPressable(enabled = enabled, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = if (enabled) C.text2 else C.text3.copy(alpha = 0.4f), modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(14.dp))
            Text(
                label,
                style = T.body.copy(fontSize = 14.5.sp, color = if (enabled) C.text else C.text3.copy(alpha = 0.4f)),
                modifier = Modifier.weight(1f),
            )
            if (trailing != null) Text(trailing, style = T.sub.copy(color = C.text3))
        }
    }
}
