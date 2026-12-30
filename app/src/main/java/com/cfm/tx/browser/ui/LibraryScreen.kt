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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.data.LinkItem
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/** 书签与历史的管理页：同一个界面两个页签，都能搜、都能单条删 */
@Composable
fun LibraryScreen(
    startTab: Int = 0,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val store = ctx.browserApp.store
    var tab by remember { mutableIntStateOf(startTab) }
    var query by remember { mutableStateOf("") }

    val bookmarks = store.bookmarks.value
    val history = store.history.value
    val source = if (tab == 0) bookmarks else history
    val list = remember(source, query) {
        if (query.isBlank()) source else source.filter {
            it.title.contains(query, true) || it.url.contains(query, true)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(C.bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        TopBar(
            title = if (tab == 0) "书签" else "历史记录",
            subtitle = "${source.size} 条",
            onBack = onBack,
            trailing = {
                if (tab == 1 && history.isNotEmpty()) {
                    CircleIconButton(Icons.Outlined.DeleteOutline, {
                        store.clearHistory()
                    }, "清空历史")
                }
            },
        )

        Segment(
            items = listOf("书签（${bookmarks.size}）", "历史（${history.size}）"),
            selected = tab,
            onSelect = { tab = it; query = "" },
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
        )

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .height(40.dp)
                .glass(radius = 20.dp, fill = C.glassSoft)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Search, null, tint = C.text3, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = T.sub.copy(color = C.text),
                cursorBrush = SolidColor(C.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {}),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box {
                        if (query.isEmpty()) Text("搜标题或网址", style = T.sub.copy(color = C.text3))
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

        if (list.isEmpty()) {
            EmptyState(
                if (tab == 0) Icons.Outlined.Bookmarks else Icons.Outlined.History,
                if (tab == 0) "还没有书签" else "没有历史记录",
                if (tab == 0) "在网页上用菜单里的「收藏本页」即可添加" else "浏览过的网页会出现在这里",
            )
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp)) {
                items(list, key = { it.url }) { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                            .glass(radius = 14.dp, fill = C.glassSoft)
                            .press(onClick = { onOpen(item.url) })
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (tab == 0) Icons.Outlined.Star else Icons.Outlined.History,
                            null,
                            tint = if (tab == 0) C.orange else C.text3,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, style = T.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(item.url, style = T.foot, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(
                            Icons.Outlined.Close,
                            "删除",
                            tint = C.text3,
                            modifier = Modifier.size(15.dp).press {
                                if (tab == 0) store.removeBookmark(item.url) else store.removeHistory(item.url)
                            },
                        )
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }
}
