package com.studyspark.app

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.Gravity
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.MediaController
import android.widget.TextView
import android.widget.VideoView

/**
 * A small floating video window over the home screen is Android PiP.
 * A standard app widget cannot host an actual VideoView.
 */
class PlayerActivity : Activity() {
    private var localPlayer: VideoView? = null
    private var youtubePlayer: WebView? = null
    private lateinit var controls: LinearLayout
    private var video: SavedVideo? = null
    private var autoFloat = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        video = VideoStore.selected(this)
        autoFloat = intent.getBooleanExtra(EXTRA_FLOAT, false)
        val selected = video ?: run { finish(); return }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF080B14.toInt())
        }
        val frame = FrameLayout(this)
        root.addView(frame, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 12, 24, 30)
            setBackgroundColor(0xFF111827.toInt())
        }
        root.addView(controls)
        setContentView(root)

        if (selected.type == "local") {
            val player = VideoView(this).apply {
                setVideoURI(Uri.parse(selected.url))
                setOnPreparedListener { media ->
                    media.isLooping = false
                    start()
                    if (autoFloat) {
                        Handler(Looper.getMainLooper()).postDelayed({
                            if (!isFinishing && !isInPictureInPictureMode) enterFloat()
                        }, 700)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    android.widget.Toast.makeText(this@PlayerActivity,
                        "이 영상은 재생할 수 없어요", android.widget.Toast.LENGTH_SHORT).show()
                    true
                }
            }
            val media = MediaController(this)
            media.setAnchorView(player)
            player.setMediaController(media)
            frame.addView(player, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ))
            localPlayer = player
        } else {
            val ytId = selected.youtubeId
            val web = WebView(this).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true
                webChromeClient = WebChromeClient()
                webViewClient = WebViewClient()
            }
            frame.addView(web, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ))
            youtubePlayer = web
            // YouTube iframe must be displayed with its own playback controls.
            // Some videos may restrict embedding; do not bypass restrictions.
            val playerUrl = "https://www.youtube.com/embed/$ytId?playsinline=1&controls=1"
            web.loadUrl(playerUrl, mapOf("Referer" to "https://www.studyspark.app/"))
        }

        fun action(label: String, onClick: () -> Unit) {
            controls.addView(Button(this).apply {
                text = label
                setAllCaps(false)
                setOnClickListener { onClick() }
            })
        }
        controls.addView(TextView(this).apply {
            text = selected.title
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        })
        action("▣ 작은 창으로 보기 (홈 화면에서도 재생)") { enterFloat() }
        if (selected.type == "youtube") {
            controls.addView(TextView(this).apply {
                text = "유튜브 플레이어에서 재생을 누른 후 작은 창으로 전환하세요.\n영상에 따라 외부 재생이 제한될 수 있어요."
                textSize = 12f
                setTextColor(0xFFE0E7FF.toInt())
                gravity = Gravity.CENTER
            })
            action("YouTube 앱에서 열기") {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(selected.url)))
            }
        }
        action("닫기") { finish() }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            setPictureInPictureParams(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
            )
        }
    }

    private fun enterFloat() {
        if (android.os.Build.VERSION.SDK_INT < 26 ||
            !packageManager.hasSystemFeature("android.software.picture_in_picture")) {
            android.widget.Toast.makeText(this, "이 기기는 작은 창을 지원하지 않아요",
                android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
            )
        } catch (_: Exception) {
            android.widget.Toast.makeText(this, "작은 창 전환에 실패했어요",
                android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        controls.visibility = if (isInPictureInPictureMode) View.GONE else View.VISIBLE
    }

    override fun onPause() {
        super.onPause()
        if (!isInPictureInPictureMode && isFinishing) localPlayer?.pause()
    }

    override fun onDestroy() {
        localPlayer?.stopPlayback()
        youtubePlayer?.apply { stopLoading(); destroy() }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_FLOAT = "start_floating"
    }
}
