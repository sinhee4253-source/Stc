package com.studyspark.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.TextView
import android.widget.VideoView
import android.widget.Toast

/**
 * Movable video surface above the home screen. NOT inside the Android AppWidget.
 * Displayed only after explicit overlay permission; closes via X or notification.
 */
class FloatingPlayerService : Service() {
    private var manager: WindowManager? = null
    private var window: LinearLayout? = null
    private var params: WindowManager.LayoutParams? = null
    private var videoView: VideoView? = null
    private var webView: WebView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Study Spark 영상 재생", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, FloatingPlayerService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Study Spark 영상 재생 중")
            .setContentText("작은 창에서 영상을 재생하고 있어요.")
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "닫기", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(42, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(42, notif)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { stopSelf(); return START_NOT_STICKY }
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY }
        showWindow()
        return START_NOT_STICKY
    }

    private fun showWindow() {
        clearWindow()
        val selected = VideoStore.selected(this) ?: run { stopSelf(); return }
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        manager = wm
        val width = (resources.displayMetrics.widthPixels * .84f).toInt()
        val headerHeight = (48 * resources.displayMetrics.density).toInt()
        val videoHeight = width * 9 / 16
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101828.toInt())
            elevation = 16f * resources.displayMetrics.density
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val name = TextView(this).apply {
            text = selected.title
            textSize = 13f
            maxLines = 1
            setTextColor(Color.WHITE)
            setPadding(14, 4, 4, 4)
            layoutParams = LinearLayout.LayoutParams(0, headerHeight, 1f)
            gravity = Gravity.CENTER_VERTICAL
        }
        val close = Button(this).apply {
            text = "✕"
            setAllCaps(false)
            setOnClickListener { stopSelf() }
        }
        header.addView(name)
        if (selected.type == "youtube") {
            val youtube = Button(this).apply {
                text = "YouTube"
                setAllCaps(false)
                setOnClickListener {
                    try {
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(selected.url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: Exception) {
                        Toast.makeText(this@FloatingPlayerService, "YouTube 앱을 열 수 없어요.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            header.addView(youtube)
        }
        header.addView(close)
        wrapper.addView(header)

        if (selected.type == "local") {
            val video = VideoView(this)
            video.setBackgroundColor(Color.BLACK)
            video.layoutParams = LinearLayout.LayoutParams(width, videoHeight)
            videoView = video
            wrapper.addView(video)
            val controls = MediaController(this)
            video.setMediaController(controls)
            controls.setAnchorView(video)
            video.setOnPreparedListener { player ->
                player.isLooping = false
                video.start()
            }
            video.setOnErrorListener { _, _, _ ->
                Toast.makeText(this, "이 영상은 재생할 수 없어요.", Toast.LENGTH_LONG).show()
                true
            }
            try { video.setVideoURI(Uri.parse(selected.url)) }
            catch (_: Exception) {
                Toast.makeText(this, "영상 파일을 불러올 수 없어요.", Toast.LENGTH_LONG).show()
            }
        } else {
            val web = WebView(this)
            webView = web
            web.settings.javaScriptEnabled = true
            web.settings.domStorageEnabled = true
            web.settings.mediaPlaybackRequiresUserGesture = false
            web.webChromeClient = WebChromeClient()
            web.webViewClient = WebViewClient()
            web.setBackgroundColor(Color.BLACK)
            wrapper.addView(web, LinearLayout.LayoutParams(width, videoHeight))
            val id = selected.youtubeId
            if (id.matches(Regex("[A-Za-z0-9_-]{11}"))) {
                // YouTube's official WebView guidance requires a Referer tied to the
                // actual installed application ID, not a fabricated website origin.
                // This does not override per-video embed restrictions.
                val playerUrl = "https://www.youtube.com/embed/$id?playsinline=1&controls=1&autoplay=1"
                web.loadUrl(playerUrl, mapOf("Referer" to "https://$packageName/"))
            }
        }

        val lp = WindowManager.LayoutParams(
            width,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (90 * resources.displayMetrics.density).toInt()
        }
        var startX = 0f
        var startY = 0f
        var initialY = 0
        header.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX; startY = event.rawY; initialY = lp.y; true
                }
                MotionEvent.ACTION_MOVE -> {
                    lp.y = (initialY + event.rawY - startY).toInt().coerceAtLeast(0)
                    try { wm.updateViewLayout(wrapper, lp) } catch (_: Exception) {}
                    true
                }
                else -> true
            }
        }
        try {
            wm.addView(wrapper, lp)
            window = wrapper
            params = lp
            isShowing = true
        } catch (_: Exception) {
            clearWindow()
            stopSelf()
            return
        }
        videoView?.requestFocus()
        videoView?.start()
    }

    private fun clearWindow() {
        videoView?.stopPlayback()
        videoView = null
        webView?.apply { loadUrl("about:blank"); stopLoading(); destroy() }
        webView = null
        window?.let { view ->
            try { manager?.removeView(view) } catch (_: Exception) {}
        }
        window = null
        isShowing = false
    }

    override fun onDestroy() {
        clearWindow()
        super.onDestroy()
    }

    companion object {
        @Volatile var isShowing = false
            private set
        const val ACTION_STOP = "com.studyspark.app.STOP_OVERLAY"
        private const val CHANNEL = "study_spark_floating"
    }
}
