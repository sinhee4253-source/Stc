package com.studyspark.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class SavedVideo(val type: String, val url: String, val title: String, val youtubeId: String = "")

object VideoStore {
    private fun prefs(context: Context) = context.getSharedPreferences("study", Context.MODE_PRIVATE)
    fun all(context: Context): List<SavedVideo> {
        val raw = prefs(context).getString("videos", "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SavedVideo(o.optString("type"), o.optString("url"), o.optString("title"), o.optString("youtubeId"))
            }
        } catch (_: Exception) { emptyList() }
    }
    fun selectedIndex(context: Context): Int = prefs(context).getInt("selected", 0)
    fun selected(context: Context): SavedVideo? {
        val items = all(context)
        return items.getOrNull(selectedIndex(context).coerceIn(0, (items.size - 1).coerceAtLeast(0)))
    }
    fun add(context: Context, video: SavedVideo) {
        val list = all(context).toMutableList()
        val existing = list.indexOfFirst { it.url == video.url }
        if (existing >= 0) list[existing] = video else list.add(video)
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("type", it.type).put("url", it.url).put("title", it.title).put("youtubeId", it.youtubeId)) }
        prefs(context).edit().putString("videos", arr.toString()).putInt("selected", if (existing >= 0) existing else list.lastIndex).apply()
        StudyWidget.refresh(context)
    }
    fun select(context: Context, index: Int) {
        if (index !in all(context).indices) return
        prefs(context).edit().putInt("selected", index).apply()
        StudyWidget.refresh(context)
    }
    fun next(context: Context) {
        val size = all(context).size
        if (size > 0) select(context, (selectedIndex(context) + 1) % size)
    }
}
