package com.cfm.tx.browser.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.cfm.tx.browser.ui.glass.GlassMaterial
import com.cfm.tx.browser.ui.glass.liquidGlass
import androidx.compose.ui.unit.sp
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T

/** 网页内查找条：贴在页面顶部，不盖住整屏 */
@Composable
fun FindBar(
    query: String,
    onQuery: (String) -> Unit,
    count: Int,
    index: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .height(46.dp)
            .liquidGlass(GlassMaterial.Liquid, 23.dp)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, null, tint = C.text3, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = T.sub.copy(color = C.text, fontSize = 14.sp),
            cursorBrush = SolidColor(C.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onNext() }),
            modifier = Modifier.weight(1f).focusRequester(focus),
            decorationBox = { inner ->
                androidx.compose.foundation.layout.Box {
                    if (query.isEmpty()) {
                        Text("在本页查找", style = T.sub.copy(color = C.text3))
                    }
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Text(
                if (count == 0) "无结果" else "${index + 1}/$count",
                style = T.foot.copy(color = if (count == 0) C.orange else C.text2),
                modifier = Modifier.padding(horizontal = 8.dp),
            )
        }
        Icon(
            Icons.Outlined.KeyboardArrowUp,
            "上一个",
            tint = if (count > 0) C.text else C.text3.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp).press(enabled = count > 0, onClick = onPrev),
        )
        Icon(
            Icons.Outlined.KeyboardArrowDown,
            "下一个",
            tint = if (count > 0) C.text else C.text3.copy(alpha = 0.4f),
            modifier = Modifier.size(20.dp).press(enabled = count > 0, onClick = onNext),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            Icons.Outlined.Close,
            "关闭查找",
            tint = C.text3,
            modifier = Modifier.size(17.dp).press(onClick = onClose),
        )
    }
}
