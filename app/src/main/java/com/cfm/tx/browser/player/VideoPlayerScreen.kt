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
fun VideoPlayerScreen(url: String, title: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? android.app.Activity

    // 直链多半要求带 Referer/UA/Cookie：缺一样就会被站点当成盗链
    val httpFactory = remember(url) {
        val headers = HashMap<String, String>()
        val cookie = CookieManager.getInstance().getCookie(url)
        if (!cookie.isNullOrBlank()) headers["Cookie"] = cookie
        runCatching {
            val u = android.net.Uri.parse(url)
            headers["Referer"] = "${u.scheme}://${u.host}/"
            headers["Origin"] = "${u.scheme}://${u.host}"
        }
        DefaultHttpDataSource.Factory()
            .setUserAgent(WebSettings.getDefaultUserAgent(ctx))
            .setDefaultRequestProperties(headers)
            .setAllowCrossProtocolRedirects(true)
    }

    val player = remember(url) {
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
        onDispose {
            val ctrl = activity?.let { androidx.core.view.WindowCompat.getInsetsController(it.window, it.window.decorView) }
            ctrl?.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableStateOf(1f) }
    var controls by remember { mutableStateOf(true) }
    var seekPreview by remember { mutableStateOf<Long?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    DisposableEffect(url) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
            }

            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_READY) {
                    duration = player.duration.coerceAtLeast(0)
                }
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                errorText = when (error.errorCode) {
                    androidx.media3.common.PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "站点拒绝了这次请求（可能带防盗链），可以回网页里直接播放"

                    androidx.media3.common.PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
                        "这个格式播放器不认，换一个源试试"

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
                        onDoubleTap = { togglePlay() },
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
                    errorText?.let {
                        Text(
                            it,
                            style = T.sub.copy(color = Color(0xFFFF9F0A), lineHeight = 20.sp),
                            modifier = Modifier
                                .padding(horizontal = 28.dp, vertical = 90.dp)
                                .glass(radius = 16.dp, fill = Color(0x88000000))
                                .padding(16.dp),
                        )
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
                                        }
                                        .padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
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
