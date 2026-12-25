package com.studyspark.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

data class SavedVideo(
    val type: String,
    val url: String,
    val title: String,
    val youtubeId: String = "",
    val favorite: Boolean = false
)

object VideoStore {
    private fun prefs(context: Context) =
        context.getSharedPreferences("study", Context.MODE_PRIVATE)

    fun all(context: Context): List<SavedVideo> {
        val raw = prefs(context).getString("videos", "[]") ?: "[]"
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                SavedVideo(
                    obj.optString("type"),
                    obj.optString("url"),
                    obj.optString("title"),
                    obj.optString("youtubeId"),
                    obj.optBoolean("favorite", false)
                )
            }
        } catch (_: Exception) { emptyList() }
    }

    private fun persist(context: Context, videos: List<SavedVideo>, index: Int) {
        val array = JSONArray()
        videos.forEach { video ->
            array.put(
                JSONObject()
                    .put("type", video.type)
                    .put("url", video.url)
                    .put("title", video.title)
                    .put("youtubeId", video.youtubeId)
                    .put("favorite", video.favorite)
            )
        }
        prefs(context).edit()
            .putString("videos", array.toString())
            .putInt("selected", index.coerceIn(0, (videos.size - 1).coerceAtLeast(0)))
            .apply()
        StudyWidget.refresh(context)
    }

    fun selectedIndex(context: Context) = prefs(context).getInt("selected", 0)

    fun selected(context: Context): SavedVideo? {
        val videos = all(context)
        return videos.getOrNull(selectedIndex(context))
    }

    fun add(context: Context, video: SavedVideo) {
        val videos = all(context).toMutableList()
        val previous = videos.indexOfFirst { it.url == video.url }
        if (previous >= 0) {
            videos[previous] = video.copy(favorite = videos[previous].favorite)
        } else {
            videos.add(video)
        }
        persist(context, videos, if (previous >= 0) previous else videos.lastIndex)
    }

    fun select(context: Context, index: Int) {
        if (index in all(context).indices) {
            prefs(context).edit().putInt("selected", index).apply()
            StudyWidget.refresh(context)
        }
    }

    fun rename(context: Context, index: Int, newTitle: String) {
        val videos = all(context).toMutableList()
        if (index !in videos.indices || newTitle.isBlank()) return
        videos[index] = videos[index].copy(title = newTitle.trim())
        persist(context, videos, selectedIndex(context))
    }

    fun toggleFavorite(context: Context, index: Int) {
        val videos = all(context).toMutableList()
        if (index !in videos.indices) return
        videos[index] = videos[index].copy(favorite = !videos[index].favorite)
        persist(context, videos, selectedIndex(context))
    }

    fun remove(context: Context, index: Int) {
        val videos = all(context).toMutableList()
        if (index !in videos.indices) return
        videos.removeAt(index)
        val old = selectedIndex(context)
        val nextIndex = when {
            videos.isEmpty() -> 0
            old > index -> old - 1
            else -> old.coerceAtMost(videos.lastIndex)
        }
        persist(context, videos, nextIndex)
    }

    fun next(context: Context) {
        val count = all(context).size
        if (count > 0) select(context, (selectedIndex(context) + 1) % count)
    }

    fun random(context: Context) {
        val count = all(context).size
        if (count == 0) return
        val next = if (count == 1) 0 else {
            val current = selectedIndex(context)
            val offset = Random.nextInt(1, count)
            (current + offset) % count
        }
        select(context, next)
    }
}
