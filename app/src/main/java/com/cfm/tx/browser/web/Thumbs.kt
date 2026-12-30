package com.cfm.tx.browser.web

import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebView

/** 页面缩略图：给侧滑手势的预览小框用 */
object Thumbs {

    /**
     * 把 WebView 当前画面画进一张小图。用 draw(Canvas) 而不是截屏权限，
     * 页面上如果嵌的是视频层（SurfaceView）会画不到，这时上层会退化成纯色卡片。
     */
    fun capture(web: WebView, maxWidth: Int = 320): Bitmap? {
        val w = web.width
        val h = web.height
        if (w <= 0 || h <= 0) return null
        return try {
            val scale = minOf(1f, maxWidth.toFloat() / w)
            val bw = (w * scale).toInt().coerceAtLeast(1)
            val bh = (h * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(scale, scale)
            web.draw(canvas)
            bmp
        } catch (e: Throwable) {
            null
        }
    }
}
