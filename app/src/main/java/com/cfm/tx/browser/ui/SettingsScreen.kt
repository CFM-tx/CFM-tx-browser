package com.cfm.tx.browser.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.app.role.RoleManager
import android.webkit.WebSettings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.BuildConfig
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.data.SearchEngine
import com.cfm.tx.browser.ui.q.QBanner
import com.cfm.tx.browser.ui.q.QDivider
import com.cfm.tx.browser.ui.q.QGroup
import com.cfm.tx.browser.ui.q.QPage
import com.cfm.tx.browser.ui.q.QPressable
import com.cfm.tx.browser.ui.q.QRow
import com.cfm.tx.browser.ui.q.QSection
import com.cfm.tx.browser.ui.q.QSwitchRow
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import kotlinx.coroutines.launch

/**
 * 设置：一屏列表入口，点进去是各自的小页。
 * 版式照系统设置/夸克那一路：白底、行 + 箭头 + 开关、组间留白，不做卡片描边。
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onOpenData: () -> Unit = {},
    onOpenHome: () -> Unit = {},
    onOpenDev: () -> Unit = {},
    onOpenDownloads: () -> Unit = {},
) {
    var page by remember { mutableIntStateOf(0) }

    BackHandler(enabled = page != 0) { page = 0 }

    AnimatedContent(
        targetState = page,
        transitionSpec = {
            if (targetState > initialState) {
                (slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { -it / 6 } + fadeOut(tween(160)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(180))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 6 } + fadeOut(tween(160)))
            }
        },
        label = "settingsPage",
    ) { p ->
        when (p) {
            0 -> SettingsHub(
                onBack = onBack,
                onPage = { page = it },
                onOpenHome = onOpenHome,
                onOpenData = onOpenData,
                onOpenDownloads = onOpenDownloads,
                onOpenDev = onOpenDev,
            )
            1 -> SearchPage(onBack = { page = 0 })
            2 -> LookPage(onBack = { page = 0 })
            3 -> DownloadPage(onBack = { page = 0 }, onOpenDownloads = onOpenDownloads)
            4 -> VideoPage(onBack = { page = 0 })
            5 -> PrivacyPage(onBack = { page = 0 }, onOpenData = onOpenData)
            6 -> AiPage(onBack = { page = 0 })
            7 -> AboutPage(onBack = { page = 0 }, onCheckUpdate = onCheckUpdate, onOpenDev = onOpenDev)
            else -> SettingsHub(
                onBack = onBack,
                onPage = { page = it },
                onOpenHome = onOpenHome,
                onOpenData = onOpenData,
                onOpenDownloads = onOpenDownloads,
                onOpenDev = onOpenDev,
            )
        }
    }
}

// ---------------- 默认浏览器判定 ----------------

/** 系统层面看 HiMi 是不是已经拿到默认浏览器身份：29+ 查 RoleManager 角色，低版本比 VIEW http 的解析结果；两路任一为真都算 */
fun isDefaultBrowser(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val rm = runCatching { ctx.getSystemService(RoleManager::class.java) }.getOrNull()
        if (rm != null && runCatching { rm.isRoleAvailable(RoleManager.ROLE_BROWSER) }.getOrDefault(false)) {
            if (runCatching { rm.isRoleHeld(RoleManager.ROLE_BROWSER) }.getOrDefault(false)) return true
        }
    }
    val probe = Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com"))
        .addCategory(Intent.CATEGORY_BROWSABLE)
    val res = runCatching {
        ctx.packageManager.resolveActivity(probe, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull() ?: return false
    val pkg = res.activityInfo?.packageName ?: return false
    return pkg == ctx.packageName
}

/** 跟随 ON_RESUME 复核：用户去系统设置把默认浏览器改回来/改走，回到这一页立刻反映 */
@Composable
private fun rememberIsDefaultBrowser(): Boolean {
    val ctx = LocalContext.current
    var def by remember { mutableStateOf(isDefaultBrowser(ctx)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) def = isDefaultBrowser(ctx)
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return def
}

// ---------------- 主页 ----------------

@Composable
private fun SettingsHub(
    onBack: () -> Unit,
    onPage: (Int) -> Unit,
    onOpenHome: () -> Unit,
    onOpenData: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenDev: () -> Unit,
) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store

    // 已经是默认浏览器就不再提示（从系统设置页返回时会重新核对一次）
    val isDefault = rememberIsDefaultBrowser()

    QPage(title = "设置", onBack = onBack) {
        if (!isDefault) {
            QBanner(
                icon = Icons.Outlined.OpenInBrowser,
                title = "把 HiMi 设为默认浏览器",
                subtitle = "点链接直接用 HiMi 打开",
                action = "去设置",
                onAction = {
                    val app = ctx.browserApp
                    val intent = Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { app.startActivity(intent) }
                        .onFailure { ctx.toastText("这台设备没有默认应用设置页") }
                },
            )
        }

        QGroup {
            QRow(Icons.Outlined.Search, "搜索与浏览", value = store.engine.value.label) { onPage(1) }
            QDivider()
            QRow(Icons.Outlined.Palette, "显示与样式") { onPage(2) }
            QDivider()
            QRow(Icons.Outlined.Download, "下载", value = store.downloadDir.value) { onPage(3) }
            QDivider()
            QRow(Icons.Outlined.PlayCircle, "视频与播放") { onPage(4) }
            QDivider()
            QRow(Icons.Outlined.AutoAwesome, "AI 助手") { onPage(6) }
        }

        QGroup {
            QRow(Icons.Outlined.Lock, "隐私与安全") { onPage(5) }
            QDivider()
            QRow(Icons.Outlined.Home, "新标签页") { onOpenHome() }
        }

        QGroup {
            QRow(
                Icons.Outlined.Info,
                "关于 HiMi",
                value = "v${BuildConfig.VERSION_NAME}",
            ) { onPage(7) }
        }

        Spacer(Modifier.height(26.dp))
        Text(
            "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 系统 WebView",
            style = T.foot.copy(color = C.text3),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

// ---------------- 搜索与浏览 ----------------

@Composable
private fun SearchPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    QPage(title = "搜索与浏览", onBack = onBack) {
        QGroup {
            SearchEngine.entries.forEachIndexed { i, e ->
                if (i > 0) QDivider()
                QRow(
                    icon = null,
                    title = e.label,
                    value = if (store.engine.value == e) "当前" else null,
                    arrow = false,
                ) { store.setEngine(e) }
            }
        }
        QSection("页面")
        QGroup {
            QSwitchRow("桌面版网站", null, checked = store.desktopUa.value) {
                store.setDesktopUa(it)
                ctx.browserApp.tabs.applyUserAgent()
            }
            QDivider()
            QSwitchRow("网页强制深色", "亮色网页反色显示，与界面明暗无关", checked = store.forceDark.value) {
                store.setForceDark(it)
                ctx.browserApp.tabs.applyDarkMode()
                ctx.toastText(if (it) "网页反色已开" else "网页反色已关")
            }
            QDivider()
            QRow(
                icon = null,
                title = "页面缩放",
                value = "${store.pageZoom.value}%",
            ) {
                val steps = listOf(75, 100, 125, 150, 200)
                val next = steps[(steps.indexOf(store.pageZoom.value).takeIf { it >= 0 }?.plus(1) ?: 0) % steps.size]
                store.setPageZoom(next)
                ctx.browserApp.tabs.applyZoom(next)
            }
        }
    }
}

// ---------------- 显示与样式 ----------------

@Composable
private fun LookPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    val modes = listOf("跟随系统", "深色", "浅色")
    QPage(title = "显示与样式", onBack = onBack) {
        QGroup {
            QRow(icon = null, title = "外观", value = modes.getOrElse(store.themeMode.value) { "跟随系统" }) {
                val next = (store.themeMode.value + 1) % 3
                store.setThemeMode(next)
                ctx.browserApp.applyTheme()
            }
        }
        QSection("触感")
        QGroup {
            val levels = listOf("关", "轻", "标准", "明显")
            QRow(icon = null, title = "点击震动", value = levels.getOrElse(store.hapticLevel.value) { "标准" }) {
                val next = (store.hapticLevel.value + 1) % 4
                store.setHapticLevel(next)
                Haptics.level = next
            }
        }
    }
}

// ---------------- 下载 ----------------

@Composable
private fun DownloadPage(onBack: () -> Unit, onOpenDownloads: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    val dirs = listOf("HIMI", "Download", "HIMI/视频")
    QPage(title = "下载", onBack = onBack) {
        QGroup {
            QRow(
                icon = null,
                title = "下载目录",
                subtitle = null,
                value = store.downloadDir.value,
            ) {
                val next = dirs[(dirs.indexOf(store.downloadDir.value).takeIf { it >= 0 }?.plus(1) ?: 0) % dirs.size]
                store.setDownloadDir(next)
            }
            QDivider()
            QRow(icon = null, title = "查看下载内容", arrow = true) { onOpenDownloads() }
        }
        QSection("说明")
        Text(
            "视频直链可一键下载，m3u8 按原始分片保存、不转码。",
            style = T.foot.copy(color = C.text3, lineHeight = 17.sp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

// ---------------- 视频与播放 ----------------

@Composable
private fun VideoPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    QPage(title = "视频与播放", onBack = onBack) {
        QGroup {
            QSwitchRow(
                "优先用内置播放器",
                "一开播就切到内置播放器",
                checked = store.preferBuiltin.value,
            ) { store.setPreferBuiltin(it) }
            QDivider()
            QSwitchRow("播放时保持常亮", null, checked = store.keepAwake.value) {
                store.setKeepAwake(it)
            }
        }
        QSection("手势")
        Text(
            "左右双击快退/快进 10 秒，中间双击暂停。",
            style = T.foot.copy(color = C.text3, lineHeight = 17.sp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

// ---------------- 隐私与安全 ----------------

@Composable
private fun PrivacyPage(onBack: () -> Unit, onOpenData: () -> Unit) {
    QPage(title = "隐私与安全", onBack = onBack) {
        QGroup {
            QRow(null, "删除浏览数据", "历史记录 · Cookie · 缓存 · 标签页") { onOpenData() }
        }
        QSection("权限")
        Text(
            "只申请联网、网络状态、震动、安装更新包四项权限。",
            style = T.foot.copy(color = C.text3, lineHeight = 17.sp),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
    }
}

// ---------------- AI 助手 ----------------

@Composable
private fun AiPage(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val ai = app.ai
    val aiClient = app.aiClient
    val scope = rememberCoroutineScope()

    var baseInput by remember { mutableStateOf(ai.baseUrl.value) }
    var modelInput by remember { mutableStateOf(ai.model.value) }
    var keyInput by remember { mutableStateOf(ai.key) }
    var keyVisible by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var ok by remember { mutableStateOf(false) }

    QPage(title = "AI 助手", onBack = onBack) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
            QField("接口地址", baseInput, "https://api.openai.com/v1") { baseInput = it }
            Spacer(Modifier.height(14.dp))
            QField("模型名", modelInput, "gpt-4o-mini") { modelInput = it }
            Spacer(Modifier.height(14.dp))
            QField("API Key", keyInput, "sk-…", mask = !keyVisible) { keyInput = it }
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (keyVisible) Icons.Outlined.Lock else Icons.Outlined.Lock,
                    null,
                    tint = C.text3,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                QPressable(onClick = { keyVisible = !keyVisible }) {
                    Text(
                        if (keyVisible) "隐藏 Key" else "显示 Key",
                        style = T.sub.copy(color = C.accent),
                        modifier = Modifier.padding(vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QPressable(onClick = {
                    ai.save(baseInput, modelInput, keyInput)
                    saved = true
                    msg = null
                }) {
                    Text(
                        "保存",
                        style = T.sub.copy(color = androidx.compose.ui.graphics.Color.White),
                        modifier = Modifier
                            .background(C.accent, RoundedCornerShape(10.dp))
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                    )
                }
                QPressable(enabled = !testing, onClick = {
                    testing = true
                    msg = null
                    scope.launch {
                        ai.save(baseInput, modelInput, keyInput)
                        val r = runCatching { aiClient.ask("你是连通性测试", "只回两个字：连上") }
                        testing = false
                        ok = r.isSuccess
                        msg = r.fold(
                            onSuccess = { "连上了，模型回了：${it.take(30)}" },
                            onFailure = { "连不上：${it.message.orEmpty().take(80)}" },
                        )
                    }
                }) {
                    Text(
                        if (testing) "测试中…" else "测试连接",
                        style = T.sub.copy(color = C.text),
                        modifier = Modifier
                            .background(if (C.light) androidx.compose.ui.graphics.Color(0xFFEFF0F3) else androidx.compose.ui.graphics.Color(0xFF1E2126), RoundedCornerShape(10.dp))
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                    )
                }
            }
            if (saved && msg == null) {
                Spacer(Modifier.height(10.dp))
                Text("已保存", style = T.foot.copy(color = C.green))
            }
            msg?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, style = T.foot.copy(color = if (ok) C.green else C.orange, lineHeight = 17.sp))
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Key 只存在本机 SharedPreferences，不进日志、不上传；内置预设只是默认值，可以换成任何兼容 OpenAI 接口的服务。",
                style = T.foot.copy(color = C.text3, lineHeight = 17.sp),
            )
        }
    }
}

@Composable
private fun QField(label: String, value: String, hint: String, mask: Boolean = false, onValue: (String) -> Unit) {
    Column {
        Text(label, style = T.foot.copy(color = C.text3))
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (C.light) androidx.compose.ui.graphics.Color(0xFFEFF0F3) else androidx.compose.ui.graphics.Color(0xFF17191D))
                .padding(horizontal = 12.dp, vertical = 12.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                singleLine = true,
                textStyle = T.body.copy(fontSize = 14.sp, color = C.text),
                cursorBrush = SolidColor(C.accent),
                visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (mask) KeyboardType.Password else KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
                decorationBox = { inner ->
                    if (value.isEmpty()) {
                        Text(hint, style = T.sub.copy(fontSize = 14.sp, color = C.text3.copy(alpha = 0.6f)))
                    }
                    inner()
                },
            )
        }
    }
}

// ---------------- 关于 ----------------

@Composable
private fun AboutPage(onBack: () -> Unit, onCheckUpdate: () -> Unit, onOpenDev: () -> Unit) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    var showMig by remember { mutableStateOf(false) }
    var showLic by remember { mutableStateOf(false) }

    QPage(title = "关于", onBack = onBack) {
        var taps by remember { mutableIntStateOf(0) }
        var lastTap by remember { mutableLongStateOf(0L) }
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 18.dp),
        ) {
            Text(
                "HiMi",
                style = T.title.copy(fontSize = 42.sp, fontWeight = FontWeight.Bold, color = C.text),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (store.devUnlocked.value) "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 开发者入口已开"
                else if (taps in 4..6) "再点 ${7 - taps} 次"
                else "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = T.sub.copy(fontSize = 13.5.sp, color = C.text2),
                modifier = Modifier.press {
                    val now = System.currentTimeMillis()
                    taps = if (now - lastTap > 1500L) 1 else taps + 1
                    lastTap = now
                    if (taps >= 7) {
                        taps = 0
                        store.setDevUnlocked(true)
                        ctx.toastText("开发者选项已打开")
                    }
                },
            )
        }

        QGroup {
            QRow(Icons.Outlined.Update, "版本检查更新", arrow = false) { onCheckUpdate() }
            QDivider()
            QRow(Icons.Outlined.Share, "分享给好友", arrow = false) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "HiMi 浏览器 ${BuildConfig.VERSION_NAME}，自用轻量浏览器")
                ctx.startActivity(Intent.createChooser(send, "分享"))
            }
        }

        QSection("内核")
        QGroup {
            QRow(
                null,
                "内核版本",
                subtitle = "GeckoView 迁移准备中，当前仍为系统 WebView",
                value = "System WebView " + WebSettings.getDefaultUserAgent(ctx).substringAfter("Chrome/").substringBefore(' '),
                arrow = false,
                static = true,
            )
            QDivider()
            QRow(
                Icons.Outlined.Science,
                "内核迁移",
                subtitle = "GeckoView 适配进度、体积与通道约束",
            ) { showMig = true }
            QDivider()
            QRow(
                Icons.Outlined.Article,
                "开源许可",
                subtitle = "第三方组件、许可证与来源声明",
            ) { showLic = true }
        }

        if (store.devUnlocked.value) {
            QSection("开发者")
            QGroup {
                QRow(null, "开发者选项") { onOpenDev() }
            }
        }

        Spacer(Modifier.height(120.dp))
    }

    if (showMig) {
        AboutInfoDialog(
            title = "GeckoView 迁移进度",
            body = MIGRATION_NOTICE,
            onDismiss = { showMig = false },
        )
    }
    if (showLic) {
        AboutInfoDialog(
            title = "开源许可与声明",
            body = LICENSE_NOTICE,
            onDismiss = { showLic = false },
        )
    }
}

/** 关于页通用说明弹窗：可滚动长文本，避免小屏截断。 */
@Composable
private fun AboutInfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = T.body) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(body, style = T.sub.copy(color = C.text2))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("知道了") }
        },
    )
}

private const val MIGRATION_NOTICE =
    "本版本仍使用系统 WebView（Chromium）内核，GeckoView 尚未默认启用，因此不是内核替换版。\n\n" +
    "已完成：\n" +
    "· 盘点全部 WebView 调用面（标签、下载、视频、AI 桥、书签、设置等）\n" +
    "· 评估 GeckoView 稳定版的 ABI 体积与 minSdk（26）\n" +
    "· 形成 BrowserEngine 抽象与分阶段迁移方案（见仓库 docs/geckoview-migration.md）\n\n" +
    "仍在适配：\n" +
    "· 异步 GeckoResult 与 JS 桥 MessageDelegate\n" +
    "· 下载、Cookie、打印、长按菜单、新窗口、截图、视频嗅探等\n" +
    "· 暂无真机/模拟器运行验证，需先做 arm64-only 最小可用版\n\n" +
    "体积与通道约束：arm64 仅 libxul.so 约 149MB，全 ABI 更大；现有 Git raw 更新通道对单文件有大小限制，需先解决 ABI 分包、压缩或改用 Release 附件分发。"

private const val LICENSE_NOTICE =
    "HiMi 浏览器为个人自用项目，未声明开源许可证。本次迁移准备未移植 AxTVBrowser、TV Bro 等第三方代码；如后续引入，将在本页与 THIRD_PARTY_NOTICES.md 逐项保留版权、许可证、来源与修改说明。\n\n" +
    "本版本实际打包的第三方组件（均为 Apache License 2.0，完整清单见 THIRD_PARTY_NOTICES.md）：\n" +
    "· AndroidX Core、Lifecycle、Activity、Browser、WebKit、Media3\n" +
    "· Jetpack Compose、Material 3、Material Icons Extended\n" +
    "· OkHttp 4.12.0、Kotlinx Coroutines、Kotlin 标准库\n\n" +
    "GeckoView 目前仅完成调研，未在本版打包；正式引入后将在此补充其许可证（MPL 2.0）、来源与版本。"

private fun android.content.Context.toastText(msg: String) {
    android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
}
