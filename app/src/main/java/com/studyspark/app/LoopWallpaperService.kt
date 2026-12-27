package com.studyspark.app

import android.media.MediaPlayer
import android.net.Uri
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder

/**
 * Repeated exposure without interaction: show the selected local video as
 * the Android live wallpaper. Muted by design to avoid unexpected sound.
 * YouTube URLs are intentionally not converted into video media sources.
 */
class LoopWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = VideoEngine()

    inner class VideoEngine : Engine() {
        private var player: MediaPlayer? = null
        private var visible = false
        private var ready = false

        override fun onSurfaceCreated(holder: SurfaceHolder) {
            super.onSurfaceCreated(holder)
            prepare(holder)
        }

        private fun prepare(holder: SurfaceHolder) {
            releasePlayer()
            val video = VideoStore.selected(this@LoopWallpaperService)
            if (video?.type != "local") return
            try {
                val media = MediaPlayer()
                player = media
                media.setDataSource(this@LoopWallpaperService, Uri.parse(video.url))
                media.setSurface(holder.surface)
                media.isLooping = true
                media.setVolume(0f, 0f)
                media.setOnPreparedListener {
                    ready = true
                    if (visible) it.start()
                }
                media.setOnErrorListener { _, _, _ ->
                    releasePlayer()
                    true
                }
                media.prepareAsync()
            } catch (_: Exception) {
                releasePlayer()
            }
        }

        override fun onVisibilityChanged(isVisible: Boolean) {
            visible = isVisible
            try {
                if (visible && ready) player?.start()
                else player?.pause()
            } catch (_: Exception) {}
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            releasePlayer()
            super.onSurfaceDestroyed(holder)
        }

        private fun releasePlayer() {
            ready = false
            try { player?.release() } catch (_: Exception) {}
            player = null
        }

        override fun onDestroy() {
            releasePlayer()
            super.onDestroy()
        }
    }
}
