package com.cfm.tx.browser.web

import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout
import kotlin.math.abs

/**
 * 网页容器：接管左右边缘的横向拖动，用来做「侧滑回退/前进 + 缩略预览」。
 *
 * 之所以自己接管，是因为系统手势返回会直接把 Activity 干掉，而 WebView 自己也不提供
 * 安卓上的边缘回退手势。这里只在屏幕最边上一条窄带里起手才认，纵向为主的滑动、
 * 页面内部的横向滚动一概放行，不会影响正常浏览。
 */
class EdgeSwipeFrame(context: Context) : FrameLayout(context) {

    /** 左边缘右滑 = 回退；不可回退时不认这条手势 */
    var canBack: () -> Boolean = { false }

    /** 右边缘左滑 = 前进 */
    var canForward: () -> Boolean = { false }

    /** 手势被接收：回退 true / 前进 false，此时可以截一张缩略图 */
    var onStart: (Boolean) -> Unit = {}

    /** 0..1 的拖动进度 */
    var onProgress: (Float) -> Unit = {}

    /** 松手：committed 表示越过阈值真的切换，否则回弹 */
    var onEnd: (Boolean, Float) -> Unit = { _, _ -> }

    /** 当前能不能下拉刷新：页面在顶部、不是空白页 */
    var canRefresh: () -> Boolean = { false }

    /** 下拉进度 0..1，用来画指示器 */
    var onRefreshPull: (Float) -> Unit = { }

    /** 松手越过阈值：触发刷新 */
    var onRefresh: () -> Unit = { }

    private val density = context.resources.displayMetrics.density
    private val edgeWidth = (22 * density).toInt().coerceAtLeast((12 * density).toInt())
    private val slop = ViewConfiguration.get(context).scaledTouchSlop

    private var dir = 0          // 1 回退 / -1 前进 / 0 未定
    private var refreshPull = false   // 是否在做下拉刷新
    private var rprog = 0f
    private var ry0 = 0f
    private var x0 = 0f
    private var y0 = 0f
    private var captured = false
    private var progress = 0f

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                x0 = ev.x
                y0 = ev.y
                ry0 = ev.y
                refreshPull = false
                rprog = 0f
                captured = false
                progress = 0f
                dir = when {
                    ev.x <= edgeWidth && canBack() -> 1
                    ev.x >= width - edgeWidth && canForward() -> -1
                    else -> 0
                }
            }

            MotionEvent.ACTION_MOVE -> {
                // 下拉刷新：手指往下、页面在顶部、不是从边缘横滑起的头
                if (!captured && dir == 0 && !refreshPull) {
                    val dy = ev.y - ry0
                    val dx = ev.x - x0
                    if (dy > slop * 2 && abs(dy) > abs(dx) * 1.4f && canRefresh()) {
                        refreshPull = true
                        captured = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        onRefreshPull(0f)
                        return true
                    }
                }
                if (dir != 0 && !captured) {
                    val dx = ev.x - x0
                    val dy = ev.y - y0
                    // 纵向为主：交给页面滚动
                    if (abs(dy) > slop && abs(dy) > abs(dx)) {
                        dir = 0
                    } else if (dir == 1 && dx > slop * 1.5f) {
                        captured = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        onStart(true)
                        return true
                    } else if (dir == -1 && -dx > slop * 1.5f) {
                        captured = true
                        parent?.requestDisallowInterceptTouchEvent(true)
                        onStart(false)
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!captured) dir = 0
            }
        }
        return false
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!captured) return super.onTouchEvent(ev)
        if (refreshPull) {
            when (ev.actionMasked) {
                MotionEvent.ACTION_MOVE -> {
                    rprog = ((ev.y - ry0) / (height * REFRESH_SPAN)).coerceIn(0f, 1f)
                    onRefreshPull(rprog)
                }

                MotionEvent.ACTION_UP -> {
                    val p = rprog
                    refreshPull = false
                    captured = false
                    rprog = 0f
                    dir = 0
                    if (p >= REFRESH_COMMIT) onRefresh() else onRefreshPull(0f)
                }

                MotionEvent.ACTION_CANCEL -> {
                    refreshPull = false
                    captured = false
                    rprog = 0f
                    dir = 0
                    onRefreshPull(0f)
                }
            }
            return true
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - x0
                val raw = if (dir == 1) dx / width else -dx / width
                progress = raw.coerceIn(0f, 1f)
                onProgress(progress)
            }

            MotionEvent.ACTION_UP -> {
                val p = progress
                captured = false
                progress = 0f
                dir = 0
                onEnd(p >= COMMIT, p)
            }

            MotionEvent.ACTION_CANCEL -> {
                captured = false
                progress = 0f
                dir = 0
                onEnd(false, 0f)
            }
        }
        return true
    }

    companion object {
        /** 拖动超过屏宽这个比例才算「确认切换」，小于就回弹 */
        const val COMMIT = 0.16f

        /** 下拉多少屏高算拉满 */
        const val REFRESH_SPAN = 0.30f

        /** 拉过这个比例松手就刷新 */
        const val REFRESH_COMMIT = 0.45f
    }
}
