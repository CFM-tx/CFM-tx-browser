package com.cfm.tx.browser.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import com.cfm.tx.browser.web.Tab
import com.cfm.tx.browser.web.normalizeInput

@Composable
fun BrowserScreen() {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val controller = app.tabs
    val store = app.store
    val keyboard = LocalSoftwareKeyboardController.current

    var addressText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var libraryTab by remember { mutableStateOf(-1) }   // -1 关闭，0 书签，1 历史
    var showAi by remember { mutableStateOf(false) }

    val active = controller.active()
    val url = active?.url.orEmpty()
    val blank = active == null || active.blank

    LaunchedEffect(active?.id, url, editing) {
        if (!editing) addressText = url
    }

    fun submitAddress() {
        val text = addressText.trim()
        if (text.isEmpty()) return
        controller.loadInActive(text)
        editing = false
        keyboard?.hide()
    }

    BackHandler {
        when {
            showAi -> showAi = false
            libraryTab >= 0 -> libraryTab = -1
            showSettings -> showSettings = false
            showMenu -> showMenu = false
            showTabs -> showTabs = false
            active != null && active.web.canGoBack() -> active.web.goBack()
            else -> (ctx as? Activity)?.finish()
        }
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {

            // ---------- 地址栏 ----------
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .glass(radius = 22.dp, fill = C.glassSoft)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Search,
                        null,
                        tint = C.text3,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = addressText,
                        onValueChange = {
                            addressText = it
                            editing = true
                        },
                        singleLine = true,
                        textStyle = T.sub.copy(color = C.text, fontSize = 14.sp),
                        cursorBrush = SolidColor(C.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submitAddress() }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (addressText.isEmpty()) {
                                    Text(
                                        "输入网址或搜索词",
                                        style = T.sub.copy(color = C.text3),
                                        maxLines = 1,
                                    )
                                }
                                inner()
                            }
                        },
                    )
                    if (addressText.isNotEmpty()) {
                        Icon(
                            Icons.Outlined.Close,
                            "清空",
                            tint = C.text3,
                            modifier = Modifier.size(15.dp).press {
                                addressText = ""
                                editing = true
                            },
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                CircleIconButton(
                    icon = if (active?.loading == true) Icons.Outlined.Close else Icons.Outlined.Refresh,
                    onClick = {
                        if (active?.loading == true) active.web.stopLoading()
                        else active?.let { controller.reload(it) }
                    },
                    contentDesc = "刷新",
                )
            }

            // 进度条
            Box(Modifier.fillMaxWidth().height(2.dp).background(C.glassSoft)) {
                val p = active?.progress ?: 0
                if (active?.loading == true) {
                    Box(
                        Modifier
                            .fillMaxWidth(p / 100f)
                            .height(2.dp)
                            .background(C.accent),
                    )
                }
            }

            // ---------- 网页内容 ----------
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { c -> FrameLayout(c) },
                    modifier = Modifier.fillMaxSize(),
                    update = { container ->
                        val tab = controller.active()
                        if (tab != null) {
                            val parent = tab.web.parent as? ViewGroup
                            if (parent !== container) {
                                parent?.removeView(tab.web)
                                container.removeAllViews()
                                tab.web.layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                )
                                container.addView(tab.web)
                            }
                        }
                    },
                )

                if (blank) {
                    NewTabPage(
                        shortcuts = store.shortcuts.value,
                        bookmarks = store.bookmarks.value,
                        history = store.history.value,
                        onOpen = { controller.loadInActive(it) },
                        onSearch = { controller.loadInActive(it) },
                        onAddShortcut = { store.addShortcut("", normalizeInput(it, store.engine.value)) },
                        onRemoveShortcut = { store.removeShortcut(it) },
                        onManageBookmarks = { libraryTab = 0 },
                        onManageHistory = { libraryTab = 1 },
                    )
                }

                val err = active?.error
                if (err != null) {
                    ErrorOverlay(
                        msg = err,
                        url = url,
                        onRetry = {
                            active?.error = null
                            active?.web?.reload()
                        },
                        onChrome = { if (url.isNotBlank()) openInChrome(ctx, url) },
                    )
                }
            }

            // ---------- 底部操作栏 ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomAction(Icons.Outlined.ArrowBack, "后退", enabled = active?.web?.canGoBack() == true) {
                    active?.web?.goBack()
                }
                BottomAction(Icons.Outlined.ArrowForward, "前进", enabled = active?.web?.canGoForward() == true) {
                    active?.web?.goForward()
                }
                BottomAction(Icons.Outlined.Home, "新标签") {
                    controller.newTab()
                }
                Box {
                    BottomAction(Icons.Outlined.Layers, "标签") {
                        showTabs = true
                    }
                    if (controller.tabs.size > 1) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                                .size(16.dp)
                                .background(C.accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${controller.tabs.size}",
                                style = T.foot.copy(color = Color.White, fontSize = 9.sp),
                            )
                        }
                    }
                }
                BottomAction(Icons.Outlined.MoreHoriz, "菜单") {
                    showMenu = true
                }
            }
        }

        // ---------- AI 悬浮入口 ----------
        if (!blank && !showAi && !showSettings && libraryTab < 0) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 74.dp)
                    .size(52.dp)
                    .glass(radius = 26.dp, fill = C.accent.copy(alpha = 0.92f))
                    .press { showAi = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    "AI 助手",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp),
                )
            }
        }

        // ---------- 菜单 ----------
        if (showMenu) {
            Sheet(onDismiss = { showMenu = false }) {
                val tab = controller.active()
                val canBookmark = tab != null && !tab.blank
                val bookmarked = tab != null && store.isBookmarked(tab.url)

                MenuRow(
                    icon = if (bookmarked) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                    label = if (bookmarked) "取消收藏" else "收藏本页",
                    enabled = canBookmark,
                ) {
                    tab?.let { store.toggleBookmark(it.displayTitle, it.url) }
                    showMenu = false
                }
                MenuRow(
                    icon = Icons.Outlined.DesktopWindows,
                    label = if (store.desktopUa.value) "切回手机版（当前桌面版）" else "切换桌面版",
                ) {
                    store.setDesktopUa(!store.desktopUa.value)
                    controller.applyUserAgent()
                    showMenu = false
                }
                MenuRow(
                    icon = Icons.Outlined.DarkMode,
                    label = if (store.forceDark.value) "关闭网页强制暗色" else "开启网页强制暗色",
                ) {
                    store.setForceDark(!store.forceDark.value)
                    controller.applyDarkMode()
                    showMenu = false
                }
                MenuRow(Icons.Outlined.Add, "添加到主页", enabled = canBookmark) {
                    tab?.let { store.addShortcut(it.displayTitle, it.url) }
                    showMenu = false
                }
                MenuRow(Icons.Outlined.AutoAwesome, "AI 助手（总结/翻译/提问）", enabled = canBookmark) {
                    showAi = true
                    showMenu = false
                }
                MenuRow(Icons.Outlined.Bookmarks, "书签与历史") {
                    libraryTab = 0
                    showMenu = false
                }
                MenuRow(Icons.Outlined.OpenInBrowser, "用 Chrome 打开", enabled = canBookmark) {
                    tab?.let { openInChrome(ctx, it.url) }
                    showMenu = false
                }
                MenuRow(Icons.Outlined.Share, "分享链接", enabled = canBookmark) {
                    tab?.let {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, it.url)
                        ctx.startActivity(Intent.createChooser(send, "分享"))
                    }
                    showMenu = false
                }
                MenuRow(Icons.Outlined.Settings, "设置") {
                    showMenu = false
                    showSettings = true
                }
            }
        }

        // ---------- 标签列表 ----------
        if (showTabs) {
            TabsSheet(
                tabs = controller.tabs,
                activeId = controller.active()?.id ?: -1,
                onSelect = {
                    controller.select(it)
                    showTabs = false
                },
                onClose = { controller.closeTab(it) },
                onNew = {
                    controller.newTab()
                    showTabs = false
                },
                onDismiss = { showTabs = false },
            )
        }

        // ---------- 设置 ----------
        if (showSettings) {
            SettingsScreen(onBack = { showSettings = false })
        }

        if (showAi) {
            AiScreen(
                web = active?.web,
                title = active?.displayTitle.orEmpty(),
                url = url,
                onBack = { showAi = false },
                onOpenSettings = {
                    showAi = false
                    showSettings = true
                },
            )
        }

        if (libraryTab >= 0) {
            LibraryScreen(
                startTab = libraryTab,
                onBack = { libraryTab = -1 },
                onOpen = { url ->
                    controller.loadInActive(url)
                    libraryTab = -1
                },
            )
        }
    }
}

@Composable
private fun BottomAction(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .press(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            label,
            tint = if (enabled) C.text else C.text3.copy(alpha = 0.4f),
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
fun Sheet(onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .press(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .glass(radius = 24.dp, fill = Color(0xF0121216))
                .padding(vertical = 10.dp),
        ) {
            content()
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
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
        )
    }
}

@Composable
private fun ErrorOverlay(msg: String, url: String, onRetry: () -> Unit, onChrome: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("打不开这个页面", style = T.h2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(url, style = T.foot, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(msg, style = T.sub.copy(color = C.text2), textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row {
            PrimaryButton("重试", onClick = onRetry)
            Spacer(Modifier.width(10.dp))
            GhostButton("换 Chrome 打开", icon = Icons.Outlined.OpenInBrowser, onClick = onChrome)
        }
    }
}

@Composable
private fun TabsSheet(
    tabs: List<Tab>,
    activeId: Long,
    onSelect: (Long) -> Unit,
    onClose: (Tab) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).press(onClick = onDismiss)) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
                .glass(radius = 24.dp, fill = Color(0xF0121216))
                .padding(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("标签（${tabs.size}）", style = T.h3, modifier = Modifier.weight(1f))
                GhostButton("新建", icon = Icons.Outlined.Home, onClick = onNew)
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(Modifier.fillMaxWidth().height(320.dp)) {
                items(tabs, key = { it.id }) { tab ->
                    val on = tab.id == activeId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .glass(radius = 14.dp, fill = if (on) C.glassStrong else C.glassSoft)
                            .press { onSelect(tab.id) }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tab.displayTitle, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                tab.url.substringAfter("://").ifBlank { "空白页" },
                                style = T.foot,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.Close,
                            "关闭标签",
                            tint = C.text3,
                            modifier = Modifier.size(16.dp).press { onClose(tab) },
                        )
                    }
                }
            }
        }
    }
}

fun openInChrome(ctx: android.content.Context, url: String) {
    try {
        val intent = CustomTabsIntent.Builder().setShowTitle(true).build()
        intent.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.launchUrl(ctx, Uri.parse(url))
    } catch (e: Exception) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e2: Exception) {
            // 没有可用的外部浏览器
        }
    }
}
