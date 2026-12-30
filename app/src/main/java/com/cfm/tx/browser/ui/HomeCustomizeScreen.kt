package com.cfm.tx.browser.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/**
 * 主页自定义：换壁纸、决定起始页显示哪几块、维护常用站点。
 */
@Composable
fun HomeCustomizeScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val app = ctx.browserApp
    val store = app.store

    val scope = rememberCoroutineScope()
    var pick by remember { mutableStateOf<com.cfm.tx.browser.data.WallpaperRepo.Pick?>(null) }
    var busy by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var urlInput by remember { mutableStateOf("") }
    var titleInput by remember { mutableStateOf("") }

    // 选图：拿持久读权限，重启后壁纸还在
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            store.setWallpaper(uri.toString())
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(title = "新标签页", onBack = onBack)

        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        ) {
            // 壁纸
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(radius = 20.dp, fill = C.glass)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Image, null, tint = C.text2, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("壁纸", style = T.h3)
                    }
                    Spacer(Modifier.height(10.dp))
                    WallpaperPreview(store.wallpaperUri.value)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton(
                            text = if (store.wallpaperUri.value.isBlank()) "从相册选择" else "换一张",
                            icon = Icons.Outlined.Image,
                        ) { pickImage.launch(arrayOf("image/*")) }
                        if (store.wallpaperUri.value.isNotBlank()) {
                            GhostButton("用纯色底", icon = Icons.Outlined.Close) { store.setWallpaper("") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "图片按铺满裁切，起始页的卡片会自动压一层底色保证字看得清。",
                        style = T.foot.copy(lineHeight = 17.sp),
                    )

                    // 在线壁纸
                    Spacer(Modifier.height(14.dp))
                    Text("在线壁纸", style = T.body)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton(
                            "必应每日",
                            icon = Icons.Outlined.Image,
                            onClick = {
                                if (busy) return@GhostButton
                                busy = true
                                err = null
                                scope.launch {
                                    runCatching { com.cfm.tx.browser.data.WallpaperRepo.bingDaily() }
                                        .onSuccess { pick = it }
                                        .onFailure { err = it.message ?: "取图失败" }
                                    busy = false
                                }
                            },
                        )
                        GhostButton(
                            "随机一张",
                            icon = Icons.Outlined.Image,
                            onClick = {
                                if (busy) return@GhostButton
                                busy = true
                                err = null
                                scope.launch {
                                    runCatching { com.cfm.tx.browser.data.WallpaperRepo.random() }
                                        .onSuccess { pick = it }
                                        .onFailure { err = it.message ?: "取图失败" }
                                    busy = false
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    when {
                        busy -> LoadingDots()
                        err != null -> Text(err!!, style = T.foot.copy(color = C.red, lineHeight = 17.sp))
                        pick != null -> {
                            Text("已取到：${pick!!.label}", style = T.foot.copy(color = C.green, lineHeight = 17.sp))
                            Spacer(Modifier.height(8.dp))
                            GhostButton("设为壁纸", icon = Icons.Outlined.Image) {
                                val p = pick ?: return@GhostButton
                                busy = true
                                err = null
                                scope.launch {
                                    runCatching { com.cfm.tx.browser.data.WallpaperRepo.download(ctx, p) }
                                        .onSuccess {
                                            store.setWallpaper(it)
                                            store.setWallpaperDay(com.cfm.tx.browser.data.WallpaperRepo.today())
                                            pick = null
                                        }
                                        .onFailure { err = it.message ?: "下载失败" }
                                    busy = false
                                }
                            }
                        }
                        else -> Text(
                            "必应每日按天换一张，随机一张取通用图库；下载后存在本机，不联网也能显示。",
                            style = T.foot.copy(lineHeight = 17.sp),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ToggleRow(
                        "每天自动换",
                        "每次打开 App 时检查日期，换过就跳过",
                        store.autoWallpaper.value,
                    ) { on ->
                        store.setAutoWallpaper(on)
                        if (on && store.wallpaperDay.value != com.cfm.tx.browser.data.WallpaperRepo.today()) {
                            busy = true
                            scope.launch {
                                runCatching {
                                    val p = com.cfm.tx.browser.data.WallpaperRepo.bingDaily()
                                    val path = com.cfm.tx.browser.data.WallpaperRepo.download(ctx, p)
                                    store.setWallpaper(path)
                                    store.setWallpaperDay(com.cfm.tx.browser.data.WallpaperRepo.today())
                                }.onFailure { err = it.message ?: "自动换失败" }
                                busy = false
                            }
                        }
                    }
                }
            }

            // 显示内容
            item {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(radius = 20.dp, fill = C.glass)
                        .padding(16.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Home, null, tint = C.text2, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("起始页显示", style = T.h3)
                    }
                    Spacer(Modifier.height(8.dp))
                    ToggleRow("搜索框", null, store.homeSearch.value) {
                        store.setHomeSection("home_search", it)
                    }
                    ToggleRow("常用网站", null, store.homeShortcuts.value) {
                        store.setHomeSection("home_shortcuts", it)
                    }
                    ToggleRow("最近访问的网站", null, store.homeRecent.value) {
                        store.setHomeSection("home_recent", it)
                    }
                    ToggleRow("书签", null, store.homeBookmarks.value) {
                        store.setHomeSection("home_bookmarks", it)
                    }
                }
            }

            // 常用站点维护
            item {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glass(radius = 20.dp, fill = C.glass)
                        .padding(16.dp),
                ) {
                    Text("常用网站", style = T.h3)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HomeField("名称（可不填）", titleInput, { titleInput = it }, Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        HomeField("网址", urlInput, { urlInput = it }, Modifier.weight(1.4f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("添加", icon = Icons.Outlined.Add) {
                            val u = urlInput.trim()
                            when {
                                u.isBlank() -> ctx.toastShort("先填网址")
                                store.shortcuts.value.any {
                                    it.url == com.cfm.tx.browser.web.normalizeInput(u, store.engine.value)
                                } -> ctx.toastShort("这个网址已经在列表里")
                                else -> {
                                    val target = com.cfm.tx.browser.web.normalizeInput(u, store.engine.value)
                                    store.addShortcut(titleInput.trim(), target)
                                    urlInput = ""
                                    titleInput = ""
                                    // 磁贴组关着的话，加完直接打开，不然起始页看不到变化
                                    if (!store.homeShortcuts.value) store.setHomeSection("home_shortcuts", true)
                                    ctx.toastShort("已添加 ${target.substringAfter("://")}")
                                }
                            }
                        }
                        GhostButton("恢复默认", icon = Icons.Outlined.Home) { store.resetShortcuts() }
                    }
                }
            }

            if (store.shortcuts.value.isNotEmpty()) {
                items(store.shortcuts.value, key = { "sc-" + it.url }) { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .glass(radius = 14.dp, fill = C.glassSoft)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(item.title.ifBlank { item.url }, style = T.body, maxLines = 1)
                            Text(
                                item.url.substringAfter("://").ifBlank { item.url },
                                style = T.foot,
                                maxLines = 1,
                            )
                        }
                        Icon(
                            Icons.Outlined.Close,
                            "删除",
                            tint = C.text3,
                            modifier = Modifier.size(16.dp).press(onClick = { store.removeShortcut(item.url) }),
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun WallpaperPreview(uri: String) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .background(C.glassSoft, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (uri.isBlank()) {
            Text("当前是纯色底", style = T.foot.copy(color = C.text3))
        } else {
            WallpaperImage(uri, Modifier.fillMaxSize().background(Color.Black, RoundedCornerShape(14.dp)))
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, if (C.light) Color(0x55FFFFFF) else Color(0x66000000)),
                        ),
                    ),
            )
            Text(
                "已设置壁纸",
                style = T.foot.copy(color = Color.White),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )
        }
    }
}

@Composable
private fun HomeField(
    placeholder: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .height(42.dp)
            .background(C.glassSoft, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            textStyle = T.sub.copy(fontSize = 14.sp, color = C.text),
            cursorBrush = SolidColor(C.accent),
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = T.sub.copy(color = C.text3))
                    inner()
                }
            },
        )
    }
}
