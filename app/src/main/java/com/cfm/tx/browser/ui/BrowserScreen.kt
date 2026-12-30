package com.cfm.tx.browser.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.material.icons.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cfm.tx.browser.MainActivity
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.player.VideoPlayerScreen
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import com.cfm.tx.browser.ui.glass.GlassMaterial
import com.cfm.tx.browser.ui.glass.liquidGlass
import com.cfm.tx.browser.web.EdgeSwipeFrame
import com.cfm.tx.browser.web.Finder
import com.cfm.tx.browser.web.HitInfo
import com.cfm.tx.browser.web.Tab
import com.cfm.tx.browser.web.enqueueDownload
import com.cfm.tx.browser.web.isMediaUrl
import com.cfm.tx.browser.web.normalizeInput
import com.cfm.tx.browser.web.pageText
import com.cfm.tx.browser.web.promoteVideo
import com.cfm.tx.browser.web.restoreVideo
import kotlinx.coroutines.launch

/** 侧滑过程中的预览状态 */
private data class SwipeUi(val back: Boolean, val progress: Float, val thumb: Bitmap?)

@Composable
fun BrowserScreen() {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val controller = app.tabs
    val store = app.store
    val keyboard = LocalSoftwareKeyboardController.current
    val act = ctx as? Activity

    var addressText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showData by remember { mutableStateOf(false) }
    var showHome by remember { mutableStateOf(false) }
    var showDev by remember { mutableStateOf(false) }
    var showZoom by remember { mutableStateOf(false) }
    var libraryTab by remember { mutableIntStateOf(-1) }
    var showAi by remember { mutableStateOf(false) }
    var showMedia by remember { mutableStateOf(false) }
    var pull by remember { mutableFloatStateOf(0f) }
    var refreshing by remember { mutableStateOf(false) }
    // 刷新一开始 loading 会变 true，等它落回 false 再把指示器收起来
    val pageLoading = controller.active()?.loading == true
    LaunchedEffect(refreshing, pageLoading) {
        if (refreshing && !pageLoading) {
            kotlinx.coroutines.delay(600)
            refreshing = false
            pull = 0f
        }
    }
    val aiTask = app.aiTask
    val aiRunning by aiTask.running.collectAsState()
    val aiFinishedAt by aiTask.finishedAt.collectAsState()
    val aiLabel by aiTask.label.collectAsState()

    // 打开 AI 页面就算看过了
    LaunchedEffect(showAi) { if (showAi) aiTask.markSeen() }

    var webFull by remember { mutableStateOf(false) }
    var showDownloads by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reader by remember { mutableStateOf<Pair<String, String>?>(null) }
    var update by remember { mutableStateOf<com.cfm.tx.browser.update.UpdateInfo?>(null) }
    var tip by remember { mutableStateOf<String?>(null) }
    var hit by remember { mutableStateOf<HitInfo?>(null) }
    val swipeState = remember { mutableStateOf<SwipeUi?>(null) }

    // 网页内查找
    var findOpen by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findCount by remember { mutableIntStateOf(0) }
    var findIndex by remember { mutableIntStateOf(0) }

    var lastBackAt by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()

    val active = controller.active()
    val url = active?.url.orEmpty()
    val blank = active == null || active.blank

    LaunchedEffect(active?.id, url, editing) {
        if (!editing) addressText = url
    }

    LaunchedEffect(tip) {
        if (tip != null) {
            kotlinx.coroutines.delay(2200)
            tip = null
        }
    }

    LaunchedEffect(Unit) {
        runCatching {
            com.cfm.tx.browser.update.Updater.check(
                store.updateSource.value,
                com.cfm.tx.browser.BuildConfig.VERSION_CODE,
            )
        }.onSuccess { info -> if (info != null) update = info }
    }

    // 长按网页：链接 / 图片
    DisposableEffect(Unit) {
        controller.onLongPress = { hit = it }
        controller.onOpenVideo = { u ->
            val tab = controller.active()
            val pick = u.takeIf { it.startsWith("http") } ?: tab?.media?.lastOrNull().orEmpty()
            if (pick.isNotBlank() && store.preferBuiltin.value && playing == null && !webFull && !showMedia && !showSettings) {
                playing = pick to (tab?.displayTitle.orEmpty())
            }
        }
        onDispose {
            controller.onLongPress = null
            controller.onOpenVideo = null
        }
    }

    // 查找词变了就重新搜（等一下再搜，免得每敲一个字跑一遍 DOM）
    LaunchedEffect(findOpen, findQuery, active?.id, url) {
        if (!findOpen) return@LaunchedEffect
        val web = controller.active()?.web ?: return@LaunchedEffect
        kotlinx.coroutines.delay(220)
        if (findQuery.isBlank()) {
            Finder.clear(web)
            findCount = 0
            findIndex = 0
        } else {
            Finder.start(web, findQuery) { n ->
                findCount = n
                findIndex = 0
            }
        }
    }

    /** 统一的「返回上一级」：先关浮层，再退网页历史，再关标签，最后才是起始页 */
    fun stepBack(allowExit: Boolean): Boolean {
        when {
            webFull -> {
                scope.launch {
                    controller.active()?.web?.restoreVideo()
                    webFull = false
                }
                return true
            }
            playing != null -> { playing = null; return true }
            reader != null -> { reader = null; return true }
            showDownloads -> { showDownloads = false; return true }
            showMedia -> { showMedia = false; return true }
            showZoom -> { showZoom = false; return true }
            hit != null -> { hit = null; return true }
            update != null -> { update = null; return true }
            showAi -> { showAi = false; return true }
            libraryTab >= 0 -> { libraryTab = -1; return true }
            showDev -> { showDev = false; return true }
            showHome -> { showHome = false; return true }
            showData -> { showData = false; return true }
            showSettings -> { showSettings = false; return true }
            showMenu -> { showMenu = false; return true }
            showTabs -> { showTabs = false; return true }
            findOpen -> {
                findOpen = false
                findQuery = ""
                controller.active()?.web?.let { Finder.clear(it) }
                return true
            }
        }
        val tab = controller.active() ?: return true
        if (tab.web.canGoBack()) {
            tab.web.goBack()
            return true
        }
        if (controller.tabs.size > 1) {
            controller.closeTab(tab)
            return true
        }
        // 只剩起始页：不退出，双击才走
        if (allowExit) {
            val now = System.currentTimeMillis()
            if (now - lastBackAt < 2000) {
                act?.finish()
            } else {
                lastBackAt = now
                tip = "已经在主页，再按一次退出"
            }
        } else {
            tip = "没有可回退的页面了"
        }
        return true
    }

    BackHandler { stepBack(allowExit = true) }

    // 边缘手势要归自己：把系统返回手势从屏幕两侧窄带里让出来
    val chromeVisible = !webFull && !showSettings && !showData && !showHome && !showDev && !showAi && libraryTab < 0 &&
        playing == null && reader == null && !showDownloads
    LaunchedEffect(chromeVisible) {
        (act as? MainActivity)?.setEdgeGestureExclusion(chromeVisible)
    }

    LaunchedEffect(webFull) {
        val ctrl = act?.let { androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView) }
        if (webFull) {
            ctrl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            ctrl?.systemBarsBehavior =
                androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ctrl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            act?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(Modifier.fillMaxSize().background(if (webFull) Color.Black else C.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .then(if (webFull) Modifier else Modifier.statusBarsPadding().navigationBarsPadding())
                .imePadding(),
        ) {

            // ---------- 地址栏 ----------
            if (!webFull) Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .liquidGlass(GlassMaterial.Liquid, 22.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Search, null, tint = C.text3, modifier = Modifier.size(16.dp))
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
                        keyboardActions = KeyboardActions(onGo = {
                            val text = addressText.trim()
                            if (text.isNotEmpty()) {
                                controller.loadInActive(text)
                                editing = false
                                keyboard?.hide()
                            }
                        }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (addressText.isEmpty()) {
                                    Text("输入网址或搜索词", style = T.sub.copy(color = C.text3), maxLines = 1)
                                }
                                inner()
                            }
                        },
                    )
                    val mediaN = active?.media?.size ?: 0
                    if (mediaN > 0) {
                        Row(
                            Modifier
                                .padding(start = 6.dp)
                                .height(26.dp)
                                .glass(radius = 13.dp, fill = C.accent.copy(alpha = 0.18f))
                                .press { showMedia = true }
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.PlayCircle, null, tint = C.accent, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("$mediaN", style = T.foot.copy(color = C.accent))
                        }
                    }
                    if (addressText.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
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

            if (!webFull) Box(Modifier.fillMaxWidth().height(2.dp).background(C.glassSoft)) {
                val p = active?.progress ?: 0
                if (active?.loading == true) {
                    Box(Modifier.fillMaxWidth(p / 100f).height(2.dp).background(C.accent))
                }
            }

            // ---------- 网页内容 ----------
            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { c ->
                        EdgeSwipeFrame(c).also { frame ->
                            frame.canRefresh = {
                                val t = controller.active()
                                t != null && t.url.isNotBlank() && t.web.scrollY == 0 && !refreshing
                            }
                            frame.onRefreshPull = { p -> pull = p }
                            frame.onRefresh = {
                                val t = controller.active()
                                if (t != null) {
                                    refreshing = true
                                    pull = 1f
                                    Haptics.play(ctx, Haptics.Tap.Confirm)
                                    t.web.reload()
                                }
                            }
                            frame.canBack = { true }
                            frame.canForward = { controller.active()?.web?.canGoForward() == true }
                            frame.onStart = { back ->
                                val tab = controller.active()
                                swipeState.value = SwipeUi(back, 0f, tab?.thumb)
                            }
                            frame.onProgress = { p ->
                                swipeState.value = swipeState.value?.copy(progress = p)
                            }
                            frame.onEnd = { committed, _ ->
                                val state = swipeState.value
                                swipeState.value = null
                                val tab = controller.active()
                                if (committed && state != null && tab != null) {
                                    if (state.back) {
                                        if (tab.web.canGoBack()) tab.web.goBack()
                                        else if (controller.tabs.size > 1) controller.closeTab(tab)
                                        else tip = "没有可回退的页面了"
                                    } else if (tab.web.canGoForward()) {
                                        tab.web.goForward()
                                    }
                                }
                            }
                        }
                    },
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

                if (pull > 0f || refreshing) {
                    PullIndicator(
                        progress = pull,
                        refreshing = refreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = (8 + 46 * pull).dp),
                    )
                }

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
                        wallpaper = store.wallpaperUri.value,
                        showSearch = store.homeSearch.value,
                        showShortcuts = store.homeShortcuts.value,
                        showRecent = store.homeRecent.value,
                        showBookmarks = store.homeBookmarks.value,
                        onCustomize = { showHome = true },
                    )
                }

                val err = active?.error
                if (err != null) {
                    ErrorOverlay(
                        msg = err,
                        url = url,
                        code = active?.errorCode ?: 0,
                        onRetry = {
                            active?.error = null
                            active?.web?.reload()
                        },
                        onCopy = {
                            copyText(ctx, url)
                            tip = "链接已复制"
                        },
                        onSearch = {
                            val q = url.substringAfter("://").substringBefore('/')
                            controller.loadInActive(q)
                        },
                    )
                }

                if (findOpen && !webFull) {
                    Box(Modifier.align(Alignment.TopCenter)) {
                        FindBar(
                            query = findQuery,
                            onQuery = { findQuery = it },
                            count = findCount,
                            index = findIndex,
                            onPrev = {
                                if (findCount > 0) {
                                    findIndex = (findIndex - 1 + findCount) % findCount
                                    controller.active()?.web?.let { Finder.go(it, findIndex) }
                                }
                            },
                            onNext = {
                                if (findCount > 0) {
                                    findIndex = (findIndex + 1) % findCount
                                    controller.active()?.web?.let { Finder.go(it, findIndex) }
                                }
                            },
                            onClose = {
                                findOpen = false
                                findQuery = ""
                                findCount = 0
                                controller.active()?.web?.let { Finder.clear(it) }
                            },
                        )
                    }
                }

                // 侧滑预览：小卡片跟着手指走
                SwipeLayer(swipeState)
            }

            // ---------- 底栏：只放导航，功能都在菜单 ----------
            if (!webFull) Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .liquidGlass(GlassMaterial.Liquid, 26.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomAction(
                    Icons.Outlined.ArrowBack,
                    "后退",
                    enabled = active?.canBack == true,
                ) { active?.web?.goBack() }
                BottomAction(
                    Icons.Outlined.ArrowForward,
                    "前进",
                    enabled = active?.canForward == true,
                ) { active?.web?.goForward() }
                Box {
                    BottomAction(Icons.Outlined.Layers, "标签页") { showTabs = true }
                    if (controller.tabs.size > 1) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 2.dp, end = 2.dp)
                                .size(16.dp)
                                .background(C.accent, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${controller.tabs.size}", style = T.foot.copy(color = Color.White, fontSize = 9.sp))
                        }
                    }
                }
                BottomAction(Icons.Outlined.Home, "新标签页") {
                    if (controller.tabs.size == 1) {
                        controller.active()?.web?.loadUrl("about:blank")
                    } else {
                        controller.newTab()
                    }
                }
                BottomAction(Icons.Outlined.MoreHoriz, "菜单") { showMenu = true }
            }
        }

        tip?.let { msg ->
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 8.dp)
                    .liquidGlass(GlassMaterial.Frosted, 16.dp, solid = if (C.light) Color(0xF2FFFFFF) else Color(0xE6101014))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(msg, style = T.sub.copy(color = C.text))
            }
        }

        if (!showAi && !aiRunning && aiFinishedAt > 0L) {
            val unseen = aiTask.hasUnseen()
            if (unseen) {
                Row(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 138.dp)
                        .liquidGlass(GlassMaterial.Hybrid, 18.dp, solid = C.accent.copy(alpha = if (C.light) 0.92f else 0.88f))
                        .press { showAi = true }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${aiLabel.ifBlank { "AI 结果" }}已就绪",
                        style = T.sub.copy(color = Color.White),
                    )
                }
            }
        }

        if (!blank && !showAi && !showSettings && libraryTab < 0 && !webFull) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 74.dp)
                    .size(52.dp)
                    .liquidGlass(GlassMaterial.Hybrid, 26.dp, solid = C.accent.copy(alpha = if (C.light) 0.9f else 0.86f))
                    .press { showAi = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.AutoAwesome, "AI 助手", tint = Color.White, modifier = Modifier.size(23.dp))
            }
        }

        // ---------- 统一菜单 ----------
        if (showMenu) {
            BrowseMenu(
                hasPage = !blank,
                bookmarked = active != null && store.isBookmarked(active.url),
                desktopUa = store.desktopUa.value,
                forceDark = store.forceDark.value,
                mediaCount = active?.media?.size ?: 0,
                pageTitle = active?.displayTitle.orEmpty(),
                zoom = store.pageZoom.value,
                onDismiss = { showMenu = false },
                actions = MenuActions(
                    onNewTab = {
                        showMenu = false
                        controller.newTab()
                    },
                    onNewIncognito = {
                        showMenu = false
                        controller.newTab(incognito = true)
                        tip = "无痕标签页：不记历史，关掉即清"
                    },
                    onHistory = {
                        showMenu = false
                        libraryTab = 1
                    },
                    onDownloads = {
                        showMenu = false
                        showDownloads = true
                    },
                    onToggleBookmark = {
                        active?.let { store.toggleBookmark(it.displayTitle, it.url) }
                        showMenu = false
                    },
                    onAddShortcut = {
                        active?.let { store.addShortcut(it.displayTitle, it.url) }
                        showMenu = false
                        tip = "已添加到主屏幕"
                    },
                    onCopyLink = {
                        copyText(ctx, active?.url.orEmpty())
                        showMenu = false
                        tip = "链接已复制"
                    },
                    onShare = {
                        active?.let {
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, it.url)
                            ctx.startActivity(Intent.createChooser(send, "分享"))
                        }
                        showMenu = false
                    },
                    onFind = {
                        showMenu = false
                        findOpen = true
                    },
                    onZoom = {
                        showMenu = false
                        showZoom = true
                    },
                    onRead = {
                        showMenu = false
                        val tab = controller.active()
                        if (tab != null) {
                            scope.launch {
                                val text = tab.web.pageText(30000)
                                reader = tab.displayTitle to text
                            }
                        }
                    },
                    onReload = {
                        active?.web?.reload()
                        showMenu = false
                    },
                    onTabs = {
                        showMenu = false
                        showTabs = true
                    },
                    onMedia = {
                        showMenu = false
                        val media = controller.active()?.media.orEmpty()
                        when {
                            media.isEmpty() -> {
                                showMedia = true
                                tip = "这一页还没嗅到视频，先把页面里的播放器点开一下"
                            }
                            // 只有一个源就直接进内置播放器，不再让用户选
                            media.size == 1 -> playing = media.first() to (controller.active()?.displayTitle.orEmpty())
                            else -> showMedia = true
                        }
                    },
                    onPrint = {
                        showMenu = false
                        val tab = controller.active()
                        if (tab != null) printPage(ctx, tab.web)
                    },
                    onToggleDesktop = {
                        store.setDesktopUa(!store.desktopUa.value)
                        controller.applyUserAgent()
                        showMenu = false
                    },
                    onToggleDark = {
                        store.setForceDark(!store.forceDark.value)
                        controller.applyDarkMode()
                        showMenu = false
                    },
                    onLibrary = {
                        showMenu = false
                        libraryTab = 0
                    },
                    onAi = {
                        showMenu = false
                        showAi = true
                    },
                    onSettings = {
                        showMenu = false
                        showSettings = true
                    },
                    onCustomizeHome = {
                        showMenu = false
                        showHome = true
                    },
                ),
            )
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
                onCloseAll = {
                    controller.closeAll()
                    showTabs = false
                },
                onDismiss = { showTabs = false },
            )
        }

        // ---------- 缩放 ----------
        if (showZoom) {
            val options = listOf(75, 100, 125, 150, 200)
            Sheet(onDismiss = { showZoom = false }) {
                Text(
                    "页面缩放",
                    style = T.h3,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                )
                Column(Modifier.padding(horizontal = 18.dp, vertical = 4.dp)) {
                    options.chunked(3).forEach { rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            rowItems.forEach { p ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .glass(
                                            radius = 12.dp,
                                            fill = if (store.pageZoom.value == p) C.accent else C.glassSoft,
                                        )
                                        .press {
                                            store.setPageZoom(p)
                                            controller.applyZoom(p)
                                            showZoom = false
                                            tip = "页面缩放 $p%"
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "$p%",
                                        style = T.sub.copy(
                                            color = if (store.pageZoom.value == p) Color.White else C.text,
                                        ),
                                    )
                                }
                            }
                            if (rowItems.size < 3) {
                                repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }

        // ---------- 长按网页 ----------
        hit?.let { info ->
            Sheet(onDismiss = { hit = null }) {
                if (info.kind == "link" && !info.url.isNullOrBlank()) {
                    Text(
                        info.url ?: "",
                        style = T.foot,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    )
                    MenuRowPublic(Icons.Outlined.OpenInNew, "在新标签打开") {
                        controller.newTab(info.url)
                        hit = null
                    }
                    MenuRowPublic(Icons.Outlined.ContentCopy, "复制链接地址") {
                        copyText(ctx, info.url.orEmpty())
                        hit = null
                        tip = "链接已复制"
                    }
                    if (isMediaUrl(info.url.orEmpty())) {
                        MenuRowPublic(Icons.Outlined.PlayCircle, "用内置播放器播放") {
                            playing = info.url.orEmpty() to (active?.displayTitle.orEmpty())
                            hit = null
                        }
                    }
                    MenuRowPublic(Icons.Outlined.Download, "下载链接") {
                        val id = enqueueDownload(ctx, info.url.orEmpty(), store.downloadDir.value)
                        hit = null
                        tip = if (id != null) "已加入下载：${store.downloadDir.value}" else "这个地址下载不了"
                    }
                    MenuRowPublic(Icons.Outlined.Share, "分享链接") {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, info.url)
                        ctx.startActivity(Intent.createChooser(send, "分享"))
                        hit = null
                    }
                } else if (info.kind == "image" && !info.url.isNullOrBlank()) {
                    MenuRowPublic(Icons.Outlined.OpenInNew, "在新标签打开图片") {
                        controller.newTab(info.url)
                        hit = null
                    }
                    MenuRowPublic(Icons.Outlined.Download, "下载图片") {
                        val id = enqueueDownload(ctx, info.url.orEmpty(), store.downloadDir.value)
                        hit = null
                        tip = if (id != null) "已加入下载：${store.downloadDir.value}" else "这个地址下载不了"
                    }
                    MenuRowPublic(Icons.Outlined.ContentCopy, "复制图片地址") {
                        copyText(ctx, info.url.orEmpty())
                        hit = null
                        tip = "图片地址已复制"
                    }
                } else if (info.kind == "video" && !info.url.isNullOrBlank()) {
                    Text(
                        info.url ?: "",
                        style = T.foot,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                    )
                    MenuRowPublic(Icons.Outlined.PlayCircle, "用内置播放器播放") {
                        playing = info.url.orEmpty() to (active?.displayTitle.orEmpty())
                        hit = null
                    }
                    MenuRowPublic(Icons.Outlined.Download, "下载视频") {
                        val id = enqueueDownload(ctx, info.url.orEmpty(), store.downloadDir.value)
                        hit = null
                        tip = if (id != null) "已加入下载：${store.downloadDir.value}" else "这个地址下载不了"
                    }
                    MenuRowPublic(Icons.Outlined.ContentCopy, "复制视频地址") {
                        copyText(ctx, info.url.orEmpty())
                        hit = null
                        tip = "视频地址已复制"
                    }
                    active?.media?.takeIf { it.isNotEmpty() }?.let { list ->
                        MenuRowPublic(Icons.Outlined.ViewList, "换这一页别的源（${list.size}）") {
                            hit = null
                            showMedia = true
                        }
                    }
                } else {
                    hit = null
                }
            }
        }

        // ---------- 播放 ----------
        if (showMedia) {
            Sheet(onDismiss = { showMedia = false }) {
                val tab = controller.active()
                val list = tab?.media.orEmpty()
                MenuRowPublic(Icons.Outlined.PlayCircle, "网页内全屏（用站点自己的播放器）") {
                    showMedia = false
                    val w = tab?.web
                    if (w == null) {
                        tip = "当前没有打开的页面"
                    } else {
                        scope.launch {
                            if (w.promoteVideo()) webFull = true
                            else tip = "这一页没有可接管的视频，换个页面或直接点站点自己的播放键"
                        }
                    }
                }
                if (list.isEmpty()) {
                    Text(
                        "这一页还没嗅到视频直链，等页面里的播放器加载一下再看。",
                        style = T.sub.copy(color = C.text3),
                        modifier = Modifier.padding(18.dp),
                    )
                }
                list.forEach { m ->
                    MenuRowPublic(Icons.Outlined.PlayCircle, m.substringAfterLast('/').take(46).ifBlank { m.take(46) }) {
                        playing = m to (tab?.displayTitle.orEmpty())
                        showMedia = false
                    }
                }
            }
        }

        if (webFull) {
            controller.active()?.web?.let { w ->
                WebVideoOverlay(web = w, onExit = {
                    scope.launch {
                        w.restoreVideo()
                        webFull = false
                    }
                })
            }
        }

        playing?.let { (m, t) ->
            VideoPlayerScreen(
                url = m,
                title = t,
                pageUrl = active?.url.orEmpty(),
                onBack = { playing = null },
                onDownload = {
                    val id = enqueueDownload(ctx, m, store.downloadDir.value)
                    tip = if (id != null) "已加入下载：${store.downloadDir.value}" else "这个地址下载不了"
                },
                onFallback = {
                    playing = null
                    val w = controller.active()?.web
                    if (w != null) {
                        webFull = true
                        scope.launch {
                            if (!w.promoteVideo()) tip = "这一页没法在网页里接管播放，点站点自己的播放键"
                        }
                    }
                },
            )
        }

        reader?.let { (t, text) -> ReaderScreen(title = t, url = url, text = text, onBack = { reader = null }) }

        if (showDownloads) DownloadsScreen(onBack = { showDownloads = false })

        update?.let { info ->
            Sheet(onDismiss = { update = null }) {
                UpdateSheet(
                    info = info,
                    currentVersion = com.cfm.tx.browser.BuildConfig.VERSION_NAME,
                    onDismiss = { update = null },
                )
            }
        }

        if (showData) {
            DataScreen(onBack = { showData = false })
        }

        if (showHome) {
            HomeCustomizeScreen(onBack = { showHome = false })
        }

        if (showDev) {
            DevScreen(onBack = { showDev = false })
        }

        if (showSettings) {
            SettingsScreen(
                onBack = { showSettings = false },
                onOpenData = {
                    showSettings = false
                    showData = true
                },
                onOpenHome = {
                    showSettings = false
                    showHome = true
                },
                onOpenDev = {
                    showSettings = false
                    showDev = true
                },
                onOpenDownloads = {
                    showSettings = false
                    showDownloads = true
                },
                onCheckUpdate = {
                    showSettings = false
                    scope.launch {
                        runCatching {
                            com.cfm.tx.browser.update.Updater.check(
                                store.updateSource.value,
                                com.cfm.tx.browser.BuildConfig.VERSION_CODE,
                            )
                        }
                            .onSuccess { info ->
                                if (info != null) {
                                    update = info
                                } else {
                                    update = null
                                    tip = "已是最新版本"
                                }
                            }
                            .onFailure { tip = it.message ?: "检查更新失败" }
                    }
                },
            )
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
                onOpen = { u ->
                    controller.loadInActive(u)
                    libraryTab = -1
                },
            )
        }
    }
}

/** 只让这一层跟着进度重组，网页那边不动 */
@Composable
private fun SwipeLayer(state: androidx.compose.runtime.MutableState<SwipeUi?>) {
    val s = state.value ?: return
    SwipePreview(s)
}

/** 侧滑时那张预览小卡：跟着手指从屏幕边缘滑进来 */
@Composable
private fun SwipePreview(s: SwipeUi) {
    val f = s.progress.coerceIn(0f, 1f)
    val cardW = 128.dp
    val slide = cardW * (1f - f)
    Box(Modifier.fillMaxSize()) {
        // 边缘色条：拖得越多越亮
        Box(
            Modifier
                .align(if (s.back) Alignment.CenterStart else Alignment.CenterEnd)
                .width((3 + 3 * f).dp)
                .fillMaxHeight()
                .background(C.accent.copy(alpha = 0.35f + 0.45f * f)),
        )
        Column(
            Modifier
                .align(if (s.back) Alignment.CenterStart else Alignment.CenterEnd)
                .offset(x = if (s.back) -slide else slide)
                .width(cardW)
                .glass(radius = 16.dp, fill = C.glassStrong)
                .padding(6.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(C.bg),
            ) {
                s.thumb?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (s.back) Icons.Outlined.ArrowBack else Icons.Outlined.ArrowForward,
                    null,
                    tint = C.accent,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    if (s.back) "松开回退" else "松开前进",
                    style = T.foot.copy(color = C.accent),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BottomAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).press(enabled = enabled, onClick = onClick),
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
    Box(Modifier.fillMaxSize().background(C.scrim).press(onClick = onDismiss)) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 18.dp)
                .liquidGlass(GlassMaterial.Frosted, 24.dp, solid = if (C.light) Color(0xF7FFFFFF) else C.sheet)
                .padding(vertical = 10.dp),
        ) {
            content()
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
internal fun MenuRowPublic(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ErrorOverlay(
    msg: String,
    url: String,
    code: Int,
    onRetry: () -> Unit,
    onCopy: () -> Unit,
    onSearch: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(C.bg).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("打不开这个页面", style = T.h2, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(url, style = T.foot, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Text(msg, style = T.sub.copy(color = C.text2), textAlign = TextAlign.Center)
        val hint = errorHint(code, msg)
        if (hint.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                hint,
                style = T.foot.copy(color = C.text3, lineHeight = 16.sp),
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row {
            PrimaryButton("重试", onClick = onRetry)
            Spacer(Modifier.width(10.dp))
            GhostButton("复制链接地址", icon = Icons.Outlined.ContentCopy, onClick = onCopy)
        }
        Spacer(Modifier.height(10.dp))
        GhostButton("搜一下这个地址", icon = Icons.Outlined.Search, onClick = onSearch)
    }
}

/** 把内核的英文错误码翻成能看懂的原因 */
private fun errorHint(code: Int, msg: String): String = when {
    code == -6 || msg.contains("CONNECTION_REFUSED") ->
        "目标服务器拒绝了连接：站点可能已关停、限制所在地区，或被本地网络拦住了。"
    code == -2 || msg.contains("HOST_LOOKUP") ->
        "域名解析不出来：可能是拼写问题，或者这个域名在这条网络上被劫持。"
    code == -8 || msg.contains("TIMEOUT") ->
        "连接超时：站点响应太慢，或者网络当前不通。"
    code == -102 || msg.contains("CONNECT") ->
        "握手失败：证书有问题，或链路被中间设备截断。"
    code == -106 || msg.contains("INTERNET_DISCONNECTED") ->
        "手机当前没有可用网络。"
    else -> ""
}

/** 打印当前页：系统打印面板里可以直接存成 PDF */
private fun printPage(ctx: Context, web: WebView) {
    val act = ctx as? Activity ?: return
    val pm = act.getSystemService(Context.PRINT_SERVICE) as? android.print.PrintManager ?: return
    val job = web.title.orEmpty().ifBlank { "HIMI 网页" }
    runCatching {
        val adapter = web.createPrintDocumentAdapter(job)
        pm.print(job, adapter, android.print.PrintAttributes.Builder().build())
    }
}

private fun copyText(ctx: Context, text: String) {
    if (text.isBlank()) return
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("HIMI", text))
}

@Composable
private fun TabsSheet(
    tabs: List<Tab>,
    activeId: Long,
    onSelect: (Long) -> Unit,
    onClose: (Tab) -> Unit,
    onNew: () -> Unit,
    onCloseAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    var grid by remember { mutableStateOf(true) }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(44.dp)
                    .background(C.accent, CircleShape)
                    .press(onClick = onNew),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Add, "新建标签页", tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier
                    .height(30.dp)
                    .background(C.glassSoft, RoundedCornerShape(15.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("${tabs.size}", style = T.sub.copy(color = C.text2))
            }
            Spacer(Modifier.weight(1f))
            CircleIconButton(
                if (grid) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                { grid = !grid },
                if (grid) "切换为列表" else "切换为网格",
            )
            Spacer(Modifier.width(6.dp))
            CircleIconButton(Icons.Outlined.DeleteSweep, onCloseAll, "关闭全部标签页")
            Spacer(Modifier.width(6.dp))
            CircleIconButton(Icons.Outlined.Close, onDismiss, "关闭")
        }

        if (tabs.isEmpty()) {
            EmptyState(Icons.Outlined.Layers, "没有打开的标签页", "点左上角的加号开一个")
        } else if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(tabs, key = { it.id }) { tab ->
                    TabCard(tab, tab.id == activeId, onSelect, onClose)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val on = tab.id == activeId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .glass(radius = 16.dp, fill = if (on) C.glassStrong else C.glassSoft)
                            .press(onClick = { onSelect(tab.id) })
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (tab.incognito) Text("无痕 · ", style = T.foot.copy(color = C.purple))
                                Text(tab.displayTitle, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(
                                tab.url.substringAfter("://").ifBlank { "空白页" },
                                style = T.foot,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Outlined.Close,
                            "关闭标签页",
                            tint = C.text3,
                            modifier = Modifier.size(16.dp).press(onClick = { onClose(tab) }),
                        )
                    }
                }
            }
        }
    }
}

/** 网格里的一张标签页卡片：缩略图打底，标题压在底部 */
@Composable
private fun TabCard(tab: Tab, active: Boolean, onSelect: (Long) -> Unit, onClose: (Tab) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(190.dp)
            .glass(
                radius = 18.dp,
                fill = if (active) C.glassStrong else C.glassSoft,
                stroke = if (active) C.accent else C.stroke,
            )
            .press(onClick = { onSelect(tab.id) })
            .padding(10.dp),
    ) {
        tab.thumb?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(C.bg, RoundedCornerShape(12.dp)),
            )
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (tab.incognito) Text("无痕 · ", style = T.foot.copy(color = C.purple))
                Text(
                    tab.displayTitle,
                    style = T.sub.copy(color = C.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
                .background(C.scrim, CircleShape)
                .press(onClick = { onClose(tab) }),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Close, "关闭标签页", tint = Color.White, modifier = Modifier.size(14.dp))
        }
    }
}

