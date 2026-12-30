package com.cfm.tx.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.ui.glass.GlassMaterial
import com.cfm.tx.browser.ui.glass.liquidGlass
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.data.LinkItem
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/**
 * 新标签页（主页）：搜索框 + 常用站点磁贴 + 收藏 + 最近访问。
 * 磁贴长按可删；右下加号可添加。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewTabPage(
    shortcuts: List<LinkItem>,
    bookmarks: List<LinkItem>,
    history: List<LinkItem>,
    onOpen: (String) -> Unit,
    onSearch: (String) -> Unit,
    onAddShortcut: (String) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onManageBookmarks: () -> Unit,
    onManageHistory: () -> Unit,
    wallpaper: String = "",
    onCustomize: () -> Unit = {},
    showSearch: Boolean = true,
    showShortcuts: Boolean = true,
    showRecent: Boolean = true,
    showBookmarks: Boolean = true,
) {
    var query by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var newUrl by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    fun submit() {
        val q = query.trim()
        if (q.isEmpty()) return
        keyboard?.hide()
        onSearch(q)
        query = ""
    }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        WallpaperImage(wallpaper, Modifier.fillMaxSize())
        if (wallpaper.isNotBlank()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                C.bg.copy(alpha = if (C.light) 0.55f else 0.72f),
                                C.bg.copy(alpha = if (C.light) 0.92f else 0.96f),
                            ),
                        ),
                    ),
            )
        }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
    ) {
        // 搜索
        if (showSearch) item {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlass(GlassMaterial.Liquid, 24.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Search, null, tint = C.text3, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = T.body.copy(fontSize = 15.sp),
                    cursorBrush = SolidColor(C.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text("搜索或输入网址", style = T.body.copy(color = C.text3))
                            }
                            inner()
                        }
                    },
                )
                if (query.isNotEmpty()) {
                    Icon(
                        Icons.Outlined.Close,
                        "清空",
                        tint = C.text3,
                        modifier = Modifier.size(15.dp).press { query = "" },
                    )
                }
            }
        }

        // 常用站点
        if (showShortcuts) {
            item { SectionLabel("常用站点 · 长按可删除", Modifier.padding(top = 14.dp)) }

        val cells = (shortcuts.map { ShortcutCell.Item(it) } + ShortcutCell.Add)
        items(cells.chunked(4), key = { row -> "row-" + (row.firstOrNull()?.key ?: "x") }) { row ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { cell ->
                    Box(Modifier.weight(1f)) {
                        when (cell) {
                            is ShortcutCell.Item -> ShortcutTile(
                                item = cell.item,
                                onClick = { onOpen(cell.item.url) },
                                onLongClick = { onRemoveShortcut(cell.item.url) },
                            )

                            ShortcutCell.Add -> AddTile { adding = true; newUrl = "" }
                        }
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        }

        // 收藏
        if (showBookmarks && bookmarks.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("书签", Modifier.weight(1f))
                    Text("管理", style = T.foot.copy(color = C.accent), modifier = Modifier.press { onManageBookmarks() })
                }
            }
            items(bookmarks.take(6), key = { "b-" + it.url }) { b ->
                LinkRow(b, leadingIcon = Icons.Outlined.Star, tint = C.orange, onClick = { onOpen(b.url) })
            }
        }

        // 历史
        if (showRecent && history.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("最近访问的网站", Modifier.weight(1f))
                    Text("历史记录", style = T.foot.copy(color = C.accent), modifier = Modifier.press { onManageHistory() })
                }
            }
            items(history.take(8), key = { "h-" + it.url }) { h ->
                LinkRow(h, leadingIcon = Icons.Outlined.History, tint = C.text3, onClick = { onOpen(h.url) })
            }
        }

        if (bookmarks.isEmpty() && history.isEmpty() && shortcuts.isEmpty()) {
            item {
                EmptyState(Icons.Outlined.Bookmarks, "新标签页还是空的", "用菜单里的「收藏本页」把常看的站点存下来")
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GhostButton("书签", icon = Icons.Outlined.Bookmarks, onClick = onManageBookmarks)
                GhostButton("自定义", icon = Icons.Outlined.Tune, onClick = onCustomize)
                GhostButton("历史记录", icon = Icons.Outlined.History, onClick = onManageHistory)
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
    }

    // 添加常用站点
    if (adding) {
        Sheet(onDismiss = { adding = false }) {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                Text("添加到主屏幕", style = T.h3)
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .liquidGlass(GlassMaterial.Hybrid, 22.dp)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicTextField(
                        value = newUrl,
                        onValueChange = { newUrl = it },
                        singleLine = true,
                        textStyle = T.sub.copy(color = C.text),
                        cursorBrush = SolidColor(C.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (newUrl.isNotBlank()) {
                                onAddShortcut(newUrl.trim())
                                adding = false
                            }
                        }),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (newUrl.isEmpty()) {
                                    Text("粘贴网址，比如 github.com", style = T.sub.copy(color = C.text3))
                                }
                                inner()
                            }
                        },
                    )
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("添加", modifier = Modifier.fillMaxWidth()) {
                    if (newUrl.isNotBlank()) {
                        onAddShortcut(newUrl.trim())
                        adding = false
                    }
                }
            }
        }
    }
}

private sealed interface ShortcutCell {
    val key: String

    data class Item(val item: LinkItem) : ShortcutCell {
        override val key: String get() = item.url
    }

    data object Add : ShortcutCell {
        override val key: String get() = "__add__"
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutTile(item: LinkItem, onClick: () -> Unit, onLongClick: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val letter = item.title.take(1).ifBlank { "?" }
    val palette = listOf(C.accent, C.purple, C.teal, C.green, C.orange)
    val color = palette[(item.url.hashCode().let { if (it < 0) -it else it }) % palette.size]

    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .liquidGlass(GlassMaterial.Hybrid, 16.dp)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    Haptics.play(ctx, Haptics.Tap.Light)
                    onClick()
                },
                onLongClick = {
                    Haptics.play(ctx, Haptics.Tap.Long)
                    onLongClick()
                },
            )
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(letter, style = T.h3.copy(color = color, fontSize = 16.sp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            item.title,
            style = T.foot.copy(color = C.text2, textAlign = TextAlign.Center),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .liquidGlass(GlassMaterial.Hybrid, 16.dp)
            .press(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(C.glassSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Add, null, tint = C.text3, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("添加", style = T.foot.copy(color = C.text3), maxLines = 1)
    }
}

@Composable
private fun LinkRow(
    item: LinkItem,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(Modifier.padding(bottom = 6.dp)) {
        GlassCard(onClick = onClick, fill = C.glassSoft, radius = 14.dp) {
            Row(
                Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(leadingIcon, null, tint = tint, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        item.url.substringAfter("://").substringBefore('/'),
                        style = T.foot,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
