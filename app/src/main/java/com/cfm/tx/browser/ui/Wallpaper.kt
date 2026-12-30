package com.cfm.tx.browser.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 起始页壁纸：把选中的图片解码出来铺满。
 * 只读 content:// Uri，拿不到就什么都不画（回落到纯色底），不阻塞界面。
 */
@Composable
fun WallpaperImage(uri: String, modifier: Modifier = Modifier) {
    if (uri.isBlank()) return
    val ctx = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
                    BitmapFactory.decodeStream(input)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it, null, contentScale = ContentScale.Crop, modifier = modifier) }
}
