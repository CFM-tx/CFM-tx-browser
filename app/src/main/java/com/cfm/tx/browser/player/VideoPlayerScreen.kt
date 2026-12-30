package com.cfm.tx.browser.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import android.webkit.CookieManager
import android.webkit.WebSettings
import androidx.media3.common.MediaItem
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cfm.tx.browser.ui.CircleIconButton
import com.cfm.tx.browser.ui.glass
import com.cfm.tx.browser.browserApp
import com.cfm.tx.browser.ui.press
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import kotlinx.coroutines.delay

private val SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * 内置播放器：把网页里嗅到的视频直链交给 Media3（ExoPlayer）播放，
 * 不依赖站点自带的播放器壳，长按倍速、横屏全屏都是本机的。
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    url: String,
    title: String,
    pageUrl: String = "",
    onBack: () -> Unit,
    onFallback: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val activity = ctx as? android.app.Activity

    // 直链多半要求带 Referer/UA/Cookie：缺一样就会被站点当成盗链。
    // 三种组合依次重试：整页地址 → 站点根 → 只带 UA/Cookie。
    var headerMode by remember(url) { mutableStateOf(0) }

    val httpFactory = remember(url, pageUrl, headerMode) {
        val headers = HashMap<String, String>()
        val mediaHost = android.net.Uri.parse(url).host.orEmpty()
        val pageHost = android.net.Uri.parse(pageUrl).host.orEmpty()

        // Cookie 两个域都带上，站点的会话常常挂在页面域下
        val cookie = listOf(pageUrl, url)
            .mapNotNull { u -> CookieManager.getInstance().getCookie(u)?.takeIf { it.isNotBlank() } }
            .distinct()
            .joinToString("; ")
        if (cookie.isNotBlank()) headers["Cookie"] = cookie

        val pageOrigin = runCatching {
            val u = android.net.Uri.parse(pageUrl.ifBlank { url })
            "${u.scheme}://${u.host}"
        }.getOrNull().orEmpty()

        when (headerMode) {
            // 参照网页地址本身，最贴近浏览器的真实请求
            0 -> if (pageUrl.isNotBlank()) {
                headers["Referer"] = pageUrl
                headers["Origin"] = pageOrigin
            } else if (mediaHost.isNotBlank()) {
                headers["Referer"] = "https://$mediaHost/"
                headers["Origin"] = "https://$mediaHost"
            }
            // 只留站点根，很多站只校验主域
            1 -> {
                val ref = pageOrigin.ifBlank { if (mediaHost.isNotBlank()) "https://$mediaHost" else "" }
                if (ref.isNotBlank()) {
                    headers["Referer"] = "$ref/"
                    headers["Origin"] = ref
                }
            }
            // 干脆不带 Referer，少数站反而放行
            else -> Unit
        }
        if (pageHost.isNotBlank() && pageHost != mediaHost && headerMode == 0) {
            headers["X-Requested-With"] = "com.android.browser"
        }

        DefaultHttpDataSource.Factory()
            .setUserAgent(WebSettings.getDefaultUserAgent(ctx))
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)
    }

    val player = remember(url, headerMode) {
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(ctx, httpFactory),
        )
        ExoPlayer.Builder(ctx)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                setMediaItem(MediaItem.fromUri(url))
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(player) {
        onDispose { runCatching { player.release() } }
    }

    // 记着看到哪儿、倍速多少，下次同一个地址接着看
    val posKey = remember(url) { "pos_" + url.hashCode().toUInt().toString(16) }
    val prefs = remember { ctx.getSharedPreferences("player-pos", android.content.Context.MODE_PRIVATE) }

    var zoomFill by remember { mutableStateOf(false) }

    // 进播放页就全屏：隐藏系统栏并横过来
    LaunchedEffect(Unit) {
        val ctrl = activity?.let { androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView) }
        ctrl?.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        ctrl?.systemBarsBehavior =
            androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    DisposableEffect(Unit) {
        // 播放时别让屏幕自己灭（可在设置里关）
        if (ctx.browserApp.store.keepAwake.value) {
            activity?.window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity?.window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val ctrl = activity?.let { androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView) }
            ctrl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableStateOf(prefs.getFloat("speed", 1f)) }
    var controls by remember { mutableStateOf(true) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var resumeTip by remember { mutableStateOf<String?>(null) }


    DisposableEffect(url, headerMode) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0)
                    errorText = null
                    if (speed != 1f) player.setPlaybackSpeed(speed)
                    val saved = prefs.getLong(posKey, 0L)
                    if (saved > 5_000L && duration > saved + 10_000L) {
                        player.seekTo(saved)
                        position = saved
                        resumeTip = "接着上次看到 ${fmt(saved)} 播放"
                    }
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                val badHttp = error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ||
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE
                if (badHttp && headerMode < 2) {
                    // 自动换一种请求方式再试，用户不用动
                    errorText = "站点拒绝了这次请求，正在换一种方式重试（${headerMode + 2}/3）"
                    headerMode += 1
                    return
                }
                errorText = when {
                    badHttp -> "站点拒绝了这次请求（带了防盗链），可以回网页里直接播放"
                    error.errorCode == androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                        "这个格式播放器不认，回网页里播放更稳"
                    else -> "播放失败：${error.errorCodeName}"
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    DisposableEffect(player) {
        onDispose { runCatching { prefs.edit().putLong(posKey, player.currentPosition).apply() } }
    }

    LaunchedEffect(resumeTip) {
        if (resumeTip != null) {
            delay(2600)
            resumeTip = null
        }
    }

    LaunchedEffect(playing) {
        while (playing) {
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.coerceAtLeast(0)
            delay(400)
        }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { c ->
                PlayerView(c).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            update = { view ->
                view.resizeMode = if (zoomFill) AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                else AspectRatioFrameLayout.RESIZE_MODE_FIT
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controls = !controls },
                        onDoubleTap = { at ->
                            val third = size.width / 3f
                            when {
                                at.x < third -> {
                                    player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0))
                                    position = player.currentPosition
                                }
                                at.x > third * 2 -> {
                                    val target = (player.currentPosition + 10_000L)
                                        .let { if (duration > 0) it.coerceAtMost(duration) else it }
                                    player.seekTo(target)
                                    position = target
                                }
                                else -> togglePlay()
                            }
                        },
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { seekPreview = position },
                        onDragEnd = {
                            seekPreview?.let { target ->
                                player.seekTo(target)
                                position = target
                            }
                            seekPreview = null
                        },
                        onDragCancel = { seekPreview = null },
                        onDrag = { change, drag ->
                            change.consume()
                            val total = duration.takeIf { it > 0 } ?: return@detectDragGestures
                            val delta = (drag.x / size.width) * total * 0.6f
                            seekPreview = ((seekPreview ?: position) + delta.toLong()).coerceIn(0, total)
                        },
                    )
                },
        )

        if (controls) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleIconButton(Icons.Outlined.Close, onBack, "关闭播放器")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title.ifBlank { "视频" }, style = T.h3, maxLines = 1)
                        Text(url.substringAfter("://").take(60), style = T.foot, maxLines = 1)
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .size(64.dp)
                            .glass(radius = 32.dp, fill = Color(0x66000000))
                            .press { togglePlay() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            if (playing) "暂停" else "播放",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    seekPreview?.let { preview ->
                        Text(
                            "${fmt(preview)} / ${fmt(duration)}",
                            style = T.h2.copy(color = Color.White),
                            modifier = Modifier
                                .padding(top = 120.dp)
                                .glass(radius = 14.dp, fill = Color(0x66000000))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    resumeTip?.let {
                        Text(
                            it,
                            style = T.foot.copy(color = Color.White),
                            modifier = Modifier
                                .padding(top = 20.dp)
                                .glass(radius = 12.dp, fill = Color(0x88000000))
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                    errorText?.let { msg ->
                        Column(
                            Modifier
                                .padding(horizontal = 28.dp, vertical = 90.dp)
                                .glass(radius = 16.dp, fill = Color(0x88000000))
                                .padding(16.dp),
                        ) {
                            Text(
                                msg,
                                style = T.sub.copy(color = Color(0xFFFF9F0A), lineHeight = 20.sp),
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Text(
                                    "再试一次",
                                    style = T.sub.copy(color = Color.White),
                                    modifier = Modifier
                                        .glass(radius = 18.dp, fill = Color(0x33FFFFFF))
                                        .press {
                                            headerMode = 0
                                            runCatching {
                                                player.prepare()
                                                player.play()
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                                if (onFallback != null) {
                                    Text(
                                        "回网页里播放",
                                        style = T.sub.copy(color = Color.White),
                                        modifier = Modifier
                                            .glass(radius = 18.dp, fill = Color(0x33FFFFFF))
                                            .press { onFallback() }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmt(seekPreview ?: position), style = T.foot.copy(color = Color.White))
                        Slider(
                            value = (seekPreview ?: position).toFloat(),
                            onValueChange = {
                                seekPreview = it.toLong()
                            },
                            onValueChangeFinished = {
                                seekPreview?.let {
                                    player.seekTo(it)
                                    position = it
                                }
                                seekPreview = null
                            },
                            valueRange = 0f..(duration.takeIf { it > 0 }?.toFloat() ?: 1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = C.accent,
                                inactiveTrackColor = Color(0x33FFFFFF),
                            ),
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        Text(fmt(duration), style = T.foot.copy(color = Color.White))
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Speed, null, tint = C.text2, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SPEEDS.forEach { s ->
                                val on = speed == s
                                Text(
                                    if (s == 1f) "1x" else "${s}x",
                                    style = T.foot.copy(color = if (on) Color.White else C.text2),
                                    modifier = Modifier
                                        .glass(radius = 12.dp, fill = if (on) C.accent.copy(alpha = 0.85f) else Color(0x33FFFFFF))
                                        .press {
                                            speed = s
                                            player.setPlaybackSpeed(s)
                                            prefs.edit().putFloat("speed", s).apply()
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (onDownload != null) {
                            CircleIconButton(Icons.Outlined.Download, { onDownload() }, "下载这个视频")
                            Spacer(Modifier.width(6.dp))
                        }
                        CircleIconButton(Icons.Outlined.CropFree, { zoomFill = !zoomFill }, if (zoomFill) "适应画面" else "铺满画面")
                        Spacer(Modifier.width(6.dp))
                        CircleIconButton(Icons.Outlined.ScreenRotation, {
                            activity?.let {
                                val now = it.resources.configuration.orientation
                                it.requestedOrientation = if (now == android.content.res.Configuration.ORIENTATION_LANDSCAPE) {
                                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            }
                        }, "横屏/竖屏")
                    }
                }
            }
        }
    }
}

private fun fmt(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
