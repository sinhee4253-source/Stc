package com.studyspark.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.widget.RemoteViews
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class StudyWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_PLAY -> {
                if (VideoStore.selected(context) == null) {
                    context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else if (!Settings.canDrawOverlays(context)) {
                    // Only the first permission grant requires opening Settings.
                    context.startActivity(Intent(context, FloatingPlayerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    try {
                        context.startForegroundService(Intent(context, FloatingPlayerService::class.java))
                    } catch (_: Exception) {
                        Toast.makeText(context, "이 기기에서 재생을 시작하지 못했어요", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            ACTION_NEXT -> {
                VideoStore.next(context)
                refresh(context)
                if (FloatingPlayerService.isShowing) {
                    context.startForegroundService(Intent(context, FloatingPlayerService::class.java))
                }
            }
            ACTION_STOP -> {
                context.stopService(Intent(context, FloatingPlayerService::class.java))
            }
        }
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val selected = VideoStore.selected(context)
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.widget)
            views.setTextViewText(R.id.widgetTitle, "STUDY SPARK · 저장된 영상 ${VideoStore.all(context).size}개")
            views.setTextViewText(R.id.widgetVideo, selected?.title ?: "공유로 영상 추가하기")
            val playIntent = Intent(context, StudyWidget::class.java).apply { action = ACTION_PLAY }
            val play = PendingIntent.getBroadcast(context, id + 100000, playIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widgetVideo, play)
            views.setOnClickPendingIntent(R.id.widgetImage, play)
            views.setOnClickPendingIntent(R.id.widgetPlay, play)
            val nextIntent = Intent(context, StudyWidget::class.java).apply { action = ACTION_NEXT }
            val next = PendingIntent.getBroadcast(context, id, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widgetNext, next)
            val stopIntent = Intent(context, StudyWidget::class.java).apply { action = ACTION_STOP }
            val stop = PendingIntent.getBroadcast(context, id + 50000, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            views.setOnClickPendingIntent(R.id.widgetStop, stop)
            views.setImageViewResource(R.id.widgetImage, android.R.drawable.ic_media_play)
            manager.updateAppWidget(id, views)
        }
        if (selected != null) {
            executor.execute {
                val bitmap = thumbnail(context.applicationContext, selected) ?: return@execute
                if (VideoStore.selected(context.applicationContext)?.url != selected.url) return@execute
                ids.forEach { id ->
                    val v = RemoteViews(context.packageName, R.layout.widget)
                    v.setImageViewBitmap(R.id.widgetImage, bitmap)
                    manager.partiallyUpdateAppWidget(id, v)
                }
            }
        }
    }
    companion object {
        private const val ACTION_PLAY = "com.studyspark.app.WIDGET_PLAY"
        private const val ACTION_NEXT = "com.studyspark.app.NEXT"
        private const val ACTION_STOP = "com.studyspark.app.WIDGET_STOP"
        private val executor = Executors.newSingleThreadExecutor()
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StudyWidget::class.java))
            StudyWidget().onUpdate(context, manager, ids)
        }
        private fun thumbnail(context: Context, video: SavedVideo): Bitmap? = try {
            if (video.type == "youtube" && video.youtubeId.isNotEmpty()) {
                val connection = URL("https://img.youtube.com/vi/" + video.youtubeId + "/hqdefault.jpg").openConnection() as HttpURLConnection
                connection.connectTimeout = 5000; connection.readTimeout = 5000
                try { connection.inputStream.use { BitmapFactory.decodeStream(it) } } finally { connection.disconnect() }
            } else {
                val retriever = MediaMetadataRetriever()
                try { retriever.setDataSource(context, Uri.parse(video.url)); retriever.getFrameAtTime(0) }
                finally { retriever.release() }
            }
        } catch (_: Exception) { null }
    }
}
