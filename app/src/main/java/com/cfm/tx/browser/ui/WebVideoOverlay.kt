package com.cfm.tx.browser.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.webkit.WebView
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
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.cfm.tx.browser.ui.theme.C
import com.cfm.tx.browser.ui.theme.T
import com.cfm.tx.browser.web.videoPlayPause
import com.cfm.tx.browser.web.videoRate
import com.cfm.tx.browser.web.videoSeek
import com.cfm.tx.browser.web.videoState
import kotlinx.coroutines.delay

private val INLINE_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * 页面内播放的控制层：视频本体还是页面自己的 <video>（blob/MSE 也能放），
 * 这一层只负责把控制条画在全屏上，所有操作都通过 JS 打到同一个 video 元素。
 */
@Composable
fun WebVideoOverlay(
    web: WebView,
    onExit: () -> Unit,
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity

    var playing by remember { mutableStateOf(true) }
    var time by remember { mutableStateOf(0.0) }
    var duration by remember { mutableStateOf(0.0) }
    var rate by remember { mutableStateOf(1f) }
    var controls by remember { mutableStateOf(true) }
    var pending by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(web) {
        while (true) {
            web.videoState()?.let { s ->
                playing = s.playing
                time = s.time
                duration = s.duration
                rate = if (s.rate > 0f) s.rate else 1f
            }
            delay(500)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        pending?.let {
                            web.videoSeek(it)
                            time = it
                        }
                        pending = null
                    },
                    onDragCancel = { pending = null },
                    onDrag = { change, drag ->
                        change.consume()
                        if (duration > 0) {
                            val base = pending ?: time
                            val next = (base + (drag.x / size.width) * duration * 0.5).coerceIn(0.0, duration)
                            pending = next
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { controls = !controls },
                    onDoubleTap = { web.videoPlayPause() },
                )
            },
    ) {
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
                    CircleIconButton(Icons.Outlined.Close, onExit, "退出全屏")
                    Spacer(Modifier.width(10.dp))
                    Text("网页内全屏（用站点自己的播放器）", style = T.foot.copy(color = Color.White))
                    Spacer(Modifier.weight(1f))
                    CircleIconButton(Icons.Outlined.ScreenRotation, {
                        activity?.let {
                            val landscape =
                                it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                            it.requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        }
                    }, "横屏/竖屏")
                }

                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier
                            .size(64.dp)
                            .glass(radius = 32.dp, fill = Color(0x59000000))
                            .press { web.videoPlayPause() },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    pending?.let {
                        Text(
                            "${fmtTime(it)} / ${fmtTime(duration)}",
                            style = T.h2.copy(color = Color.White),
                            modifier = Modifier
                                .padding(top = 120.dp)
                                .glass(radius = 14.dp, fill = Color(0x59000000))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(fmtTime(pending ?: time), style = T.foot.copy(color = Color.White))
                        Slider(
                            value = (pending ?: time).toFloat(),
                            onValueChange = { pending = it.toDouble() },
                            onValueChangeFinished = {
                                pending?.let {
                                    web.videoSeek(it)
                                    time = it
                                }
                                pending = null
                            },
                            valueRange = 0f..(duration.takeIf { it > 0 }?.toFloat() ?: 1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = C.accent,
                                inactiveTrackColor = Color(0x33FFFFFF),
                            ),
                            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        )
                        Text(fmtTime(duration), style = T.foot.copy(color = Color.White))
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        INLINE_SPEEDS.forEach { s ->
                            val on = rate == s
                            Text(
                                if (s == 1f) "1x" else "${s}x",
                                style = T.foot.copy(color = if (on) Color.White else C.text2),
                                modifier = Modifier
                                    .glass(radius = 12.dp, fill = if (on) C.accent.copy(alpha = 0.85f) else Color(0x33FFFFFF))
                                    .press {
                                        rate = s
                                        web.videoRate(s)
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun fmtTime(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
