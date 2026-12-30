package com.cfm.tx.browser.ui

import android.webkit.WebSettings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.api.AiError
import com.cfm.tx.browser.data.AiSettings
import kotlinx.coroutines.launch
import com.cfm.tx.browser.BuildConfig
import com.cfm.tx.browser.MainActivity
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.data.SearchEngine
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onOpenData: () -> Unit = {},
    onOpenHome: () -> Unit = {},
    onOpenDev: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val store = app.store

    var cleared by remember { mutableStateOf(false) }
    val ai = app.ai
    val aiClient = app.aiClient
    val scope = rememberCoroutineScope()
    var baseInput by remember { mutableStateOf(ai.baseUrl.value) }
    var modelInput by remember { mutableStateOf(ai.model.value) }
    var keyInput by remember { mutableStateOf(ai.key) }
    var keyVisible by remember { mutableStateOf(false) }
    var aiSaved by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testMsg by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf(false) }
    var openSections by remember { mutableStateOf(setOf("look", "search", "about")) }
    var dirInput by remember { mutableStateOf(store.downloadDir.value) }
    var dirSaved by remember { mutableStateOf(false) }
    var showDownloadsHint by remember { mutableStateOf(false) }
    var devTaps by remember { mutableStateOf(0) }
    var lastDevTap by remember { mutableStateOf(0L) }
    fun toggleSection(id: String) {
        openSections = if (id in openSections) openSections - id else openSections + id
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(title = "设置", onBack = onBack)

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
        ) {
            SectionCard(
                id = "ai",
                title = "AI 助手",
                note = "总结本页 · 翻译 · 解释代码 · 问这一页",
                icon = Icons.Outlined.AutoAwesome,
                open = "ai" in openSections,
                onToggle = { toggleSection("ai") },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "任意 OpenAI 兼容接口都能接，密钥用 Android Keystore 加密后存本机。",
                        style = T.sub.copy(color = C.text2),
                    )
                    Spacer(Modifier.height(10.dp))

                    AiSettings.PRESETS.forEach { preset ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                                .glass(radius = 12.dp, fill = C.glassSoft)
                                .press {
                                    baseInput = preset.baseUrl
                                    modelInput = preset.model
                                    aiSaved = false
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(preset.label, style = T.sub.copy(color = C.text))
                                Text(preset.note, style = T.foot, lineHeight = 15.sp)
                            }
                            if (baseInput == preset.baseUrl) {
                                Text("已选", style = T.foot.copy(color = C.accent))
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    FieldLine("Base URL", baseInput, { baseInput = it; aiSaved = false }, "https://服务地址/v1")
                    Spacer(Modifier.height(8.dp))
                    FieldLine("模型", modelInput, { modelInput = it; aiSaved = false }, "模型名，例如 deepseek-chat")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            FieldLine(
                                "密钥",
                                keyInput,
                                { keyInput = it; aiSaved = false },
                                "sk-… / 自建服务不填也可以",
                                masked = !keyVisible,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (keyVisible) "隐藏" else "显示",
                            style = T.sub.copy(color = C.accent),
                            modifier = Modifier.press { keyVisible = !keyVisible },
                        )
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(
                            text = if (aiSaved) "已保存" else "保存",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                ai.save(baseInput, modelInput, keyInput)
                                aiSaved = true
                                testMsg = null
                            },
                        )
                        GhostButton(if (testing) "测试中…" else "测试连接") {
                            if (testing) return@GhostButton
                            ai.save(baseInput, modelInput, keyInput)
                            aiSaved = true
                            testing = true
                            testMsg = null
                            scope.launch {
                                try {
                                    val reply = aiClient.ask("你是连通性测试助手。", "只回复两个字：可用")
                                    testOk = true
                                    testMsg = "通了：${reply.take(40)}"
                                } catch (e: AiError) {
                                    testOk = false
                                    testMsg = e.message
                                } catch (e: Exception) {
                                    testOk = false
                                    testMsg = e.message ?: "测试失败"
                                } finally {
                                    testing = false
                                }
                            }
                        }
                    }
                    if (ai.key.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "清除密钥",
                            style = T.sub.copy(color = C.red),
                            modifier = Modifier.press {
                                ai.clearKey()
                                keyInput = ""
                                testMsg = null
                            },
                        )
                    }
                    testMsg?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            it,
                            style = T.sub.copy(color = if (testOk) C.green else C.red, lineHeight = 18.sp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            SectionCard(
                id = "search",
                title = "搜索引擎",
                note = "地址栏输入的不是网址时用它搜",
                icon = Icons.Outlined.Search,
                open = "search" in openSections,
                onToggle = { toggleSection("search") },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Spacer(Modifier.height(2.dp))
                    val engines = SearchEngine.entries
                    Segment(
                        items = engines.map { it.label },
                        selected = engines.indexOf(store.engine.value).coerceAtLeast(0),
                        onSelect = { store.setEngine(engines[it]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("地址栏认不出是网址时，用这一家搜索。", style = T.foot)
                }
            }

            // 外观
            Spacer(Modifier.height(14.dp))
            SectionCard(
                id = "look",
                title = "外观",
                note = "深浅色 · 页面显示",
                icon = Icons.Outlined.DarkMode,
                open = "look" in openSections,
                onToggle = { toggleSection("look") },
            ) {
                Column(Modifier.padding(16.dp)) {
                    Segment(
                        items = listOf("跟随系统", "浅色", "深色"),
                        selected = store.themeMode.value.coerceIn(0, 2),
                        onSelect = { mode ->
                            store.setThemeMode(mode)
                            app.applyTheme()
                            (ctx as? MainActivity)?.applyBarIcons()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text("页面缩放", style = T.body)
                    Spacer(Modifier.height(3.dp))
                    Text("只放大缩小文字，不改站点排版", style = T.foot)
                    Spacer(Modifier.height(8.dp))
                    val zooms = listOf(75, 100, 125, 150, 200)
                    Segment(
                        items = zooms.map { "$it%" },
                        selected = zooms.indexOf(store.pageZoom.value).let { if (it < 0) 1 else it },
                        onSelect = { i ->
                            store.setPageZoom(zooms[i])
                            app.tabs.applyZoom(zooms[i])
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(16.dp))
                    ToggleRow(
                        title = "桌面版网页",
                        desc = "用桌面 Chrome 的 UA 请求，站点会给电脑版页面；部分站点在平板上更好用",
                        checked = store.desktopUa.value,
                    ) {
                        store.setDesktopUa(it)
                        app.tabs.applyUserAgent()
                    }
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = "网页强制深色",
                        desc = "对没有深色模式的站点做自动反色，夜间看不刺眼",
                        checked = store.forceDark.value,
                    ) {
                        store.setForceDark(it)
                        app.tabs.applyDarkMode()
                    }
                }
            }

            // 下载
            Spacer(Modifier.height(14.dp))
            SectionCard(
                id = "download",
                title = "下载内容",
                note = "保存目录 · 文件管理",
                icon = Icons.Outlined.Download,
                open = "download" in openSections,
                onToggle = { toggleSection("download") },
            ) {
                Column(Modifier.padding(16.dp)) {
                    FieldLine("下载子目录", dirInput, { dirInput = it; dirSaved = false }, "HIMI")
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "文件落在公共下载目录里：「Download/${store.downloadDir.value}」，改完对新下载生效。",
                        style = T.foot.copy(lineHeight = 16.sp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton(if (dirSaved) "已保存" else "保存目录") {
                            store.setDownloadDir(dirInput)
                            dirInput = store.downloadDir.value
                            dirSaved = true
                        }
                        GhostButton("查看下载内容", icon = Icons.Outlined.Download) {
                            showDownloadsHint = !showDownloadsHint
                        }
                    }
                    if (showDownloadsHint) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "底栏「菜单 → 下载」里能看进度、打开文件、清任务、看保存路径。",
                            style = T.foot.copy(color = C.accent, lineHeight = 16.sp),
                        )
                    }
                }
            }

            // 新标签页（壁纸、显示内容、常用网站）
            Spacer(Modifier.height(14.dp))
            JumpCard(
                title = "新标签页",
                note = "壁纸 · 显示内容 · 常用网站",
                icon = Icons.Outlined.Home,
                onClick = onOpenHome,
            )

            // 数据（本页只留入口，细节进独立页）
            Spacer(Modifier.height(14.dp))
            JumpCard(
                title = "删除浏览数据",
                note = "历史 · Cookie · 缓存 · 标签页",
                icon = Icons.Outlined.DeleteOutline,
                onClick = onOpenData,
            )

            // 关于（版本、内核、更新都在这里，不暴露具体地址）
            Spacer(Modifier.height(14.dp))
            SectionCard(
                id = "about",
                title = "关于",
                note = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · 系统 WebView 内核",
                icon = Icons.Outlined.Info,
                open = "about" in openSections,
                onToggle = {
                    val now = System.currentTimeMillis()
                    devTaps = if (now - lastDevTap > 1500L) 1 else devTaps + 1
                    lastDevTap = now
                    if (devTaps >= 7) {
                        devTaps = 0
                        onOpenDev()
                    } else {
                        toggleSection("about")
                    }
                },
            ) {
                Column(Modifier.padding(16.dp)) {
                    KeyValueRow("版本", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    KeyValueRow("内核", "系统 WebView")
                    Spacer(Modifier.height(14.dp))

                    if (devTaps in 4..6) {
                        Text(
                            "再点 ${7 - devTaps} 次进入开发者选项",
                            style = T.foot.copy(color = C.accent, lineHeight = 17.sp),
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Text("更新来源", style = T.body)
                    Spacer(Modifier.height(8.dp))
                    val channels = com.cfm.tx.browser.update.UpdateChannel.entries
                    Segment(
                        items = channels.map { it.label },
                        selected = channels.indexOf(com.cfm.tx.browser.update.UpdateChannel.of(store.updateSource.value)),
                        onSelect = { store.setUpdateSource(channels[it].id) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        com.cfm.tx.browser.update.UpdateChannel.of(store.updateSource.value).desc,
                        style = T.foot.copy(lineHeight = 17.sp),
                    )
                    Spacer(Modifier.height(10.dp))
                    GhostButton("检查更新", icon = Icons.Outlined.Update, onClick = onCheckUpdate)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "内核由系统的 Android System WebView 提供，跟着系统和商店更新。站点提示“浏览器不受支持”多半是内核版本旧，去应用商店更新 Android System WebView 即可。",
                        style = T.foot.copy(lineHeight = 17.sp),
                    )
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(36.dp)
            .defaultMinSize(minWidth = 96.dp)
            .background(
                if (selected) C.text else C.glassSoft,
                RoundedCornerShape(18.dp),
            )
            .border(0.6.dp, if (selected) C.text else C.stroke, RoundedCornerShape(18.dp))
            .press(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = T.sub.copy(color = if (selected) C.bg else C.text2))
    }
}

@Composable
fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .press(tap = com.cfm.tx.browser.ui.Haptics.Tap.Toggle) { onChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.body)
            Spacer(Modifier.height(2.dp))
            Text(desc, style = T.foot, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(12.dp))
        Box(
            Modifier
                .size(width = 46.dp, height = 28.dp)
                .background(
                    if (checked) C.accent else C.text3.copy(alpha = 0.30f),
                    CircleShape,
                )
                .border(
                    0.6.dp,
                    if (checked) Color.Transparent else C.strokeStrong,
                    CircleShape,
                ),
        ) {
            Box(
                Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(3.dp)
                    .size(22.dp)
                    .background(Color.White, CircleShape),
            )
        }
    }
}

/** 单行输入：标签 + 玻璃输入框 */
@Composable
private fun FieldLine(
    label: String,
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    masked: Boolean = false,
) {
    Column {
        Text(label, style = T.foot)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .glass(radius = 20.dp, fill = C.glassSoft)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                singleLine = true,
                textStyle = T.mono.copy(color = C.text, fontSize = 12.sp),
                cursorBrush = SolidColor(C.accent),
                visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = if (masked) KeyboardType.Password else KeyboardType.Uri),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (value.isEmpty()) {
                            Text(placeholder, style = T.foot.copy(color = C.text3), maxLines = 1)
                        }
                        inner()
                    }
                },
            )
        }
    }
}

/** 可折叠分组卡：标题一行 + 展开后的内容，设置项多了也不乱 */
@Composable
private fun SectionCard(
    id: String,
    title: String,
    note: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    open: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit,
) {
    GlassCard {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .press(onClick = onToggle)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, tint = if (open) C.accent else C.text3, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = T.h3)
                    if (note.isNotBlank()) {
                        Text(note, style = T.foot, maxLines = 1)
                    }
                }
                Icon(
                    if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    if (open) "收起" else "展开",
                    tint = C.text3,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (open) content()
        }
    }
}

/** 只做跳转的卡片，样式与 SectionCard 一致，但不展开 */
@Composable
private fun JumpCard(
    title: String,
    note: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(radius = 20.dp, fill = C.glass)
            .press(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = C.text2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = T.h3)
            Spacer(Modifier.height(2.dp))
            Text(note, style = T.foot)
        }
        Icon(Icons.Outlined.ChevronRight, null, tint = C.text3, modifier = Modifier.size(20.dp))
    }
}
