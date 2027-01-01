package com.dots.year

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

class DotsWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = DotsEngine()

    private inner class DotsEngine : Engine() {
        private var surfaceWidth = 0
        private var surfaceHeight = 0
        private var receiverRegistered = false

        private val refreshReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                drawFrame()
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(WallpaperHelper.ACTION_REFRESH_LIVE_WALLPAPER)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(refreshReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                registerReceiver(refreshReceiver, filter)
            }
            receiverRegistered = true
        }

        override fun onSurfaceChanged(
            holder: SurfaceHolder,
            format: Int,
            width: Int,
            height: Int
        ) {
            super.onSurfaceChanged(holder, format, width, height)
            surfaceWidth = width
            surfaceHeight = height
            drawFrame()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            super.onVisibilityChanged(visible)
            if (visible) {
                drawFrame()
            }
        }

        override fun onDestroy() {
            if (receiverRegistered) {
                runCatching { unregisterReceiver(refreshReceiver) }
                receiverRegistered = false
            }
            super.onDestroy()
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            if (surfaceWidth <= 0 || surfaceHeight <= 0) return
            var canvas = null as android.graphics.Canvas?
            try {
                canvas = holder.lockCanvas() ?: return
                val stats = YearStats.today()
                val showCaption = Prefs.lockShowCaption(this@DotsWallpaperService)
                val savedCaption = Prefs.captionMode(this@DotsWallpaperService)
                val captionMode = if (showCaption) {
                    if (savedCaption == CaptionMode.DOTS_ONLY) CaptionMode.COUNT else savedCaption
                } else {
                    CaptionMode.DOTS_ONLY
                }
                val config = RenderConfig(
                    fillMode = Prefs.fillMode(this@DotsWallpaperService),
                    layout = Prefs.layout(this@DotsWallpaperService),
                    dotScale = Prefs.dotScale(this@DotsWallpaperService),
                    markDate = Prefs.markDate(this@DotsWallpaperService),
                    showCaption = showCaption,
                    captionMode = captionMode,
                    topPaddingFraction = Prefs.lockTopFraction(this@DotsWallpaperService),
                    bottomPaddingFraction = 0.14f,
                    horizontalPaddingFraction = 0.095f,
                    drawBackground = true
                )
                DotGridRenderer.draw(
                    canvas = canvas,
                    width = surfaceWidth.toFloat(),
                    height = surfaceHeight.toFloat(),
                    stats = stats,
                    config = config
                )
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }
    }
}
