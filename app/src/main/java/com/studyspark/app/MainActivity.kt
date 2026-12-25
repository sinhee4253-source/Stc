package com.studyspark.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var info: TextView
    private lateinit var link: EditText
    private var timer: CountDownTimer? = null
    private var remaining = 25 * 60L
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 35, 28, 24)
            setBackgroundColor(0xFFF7F9FF.toInt())
        }
        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
        fun text(s: String, size: Float = 16f): TextView = TextView(this).apply {
            text = s; textSize = size; setTextColor(0xFF18223B.toInt())
            setPadding(0, 10, 0, 10); root.addView(this)
        }
        fun button(s: String, action: () -> Unit) = Button(this).apply {
            text = s; setOnClickListener { action() }; root.addView(this)
        }
        text("STUDY SPARK ✦", 27f)
        text("보고 끝내지 말고, 바로 시작하자.")
        text("유튜브 영상 등록", 20f)
        link = EditText(this).apply {
            hint = "https://www.youtube.com/watch?v=..."
            setSingleLine(true); inputType = 17; root.addView(this)
        }
        button("유튜브 영상 저장 · 위젯에 지정") {
            val id = youtubeId(link.text.toString())
            if (id == null) { toast("올바른 유튜브 영상 링크를 입력해 주세요"); return@button }
            save("youtube", "https://www.youtube.com/watch?v=" + id, "YouTube · " + id, id)
        }
        text("내 영상 등록", 20f)
        button("휴대폰에서 영상 선택") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, 42)
        }
        text("저장된 영상 · 터치하면 위젯에 지정", 20f)
        val savedList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; root.addView(this) }
        info = text("", 16f)
        fun renderList() {
            savedList.removeAllViews()
            VideoStore.all(this).forEachIndexed { index, video ->
                Button(this).apply {
                    text = (if (VideoStore.selectedIndex(this@MainActivity) == index) "✓ " else "") + video.title
                    setOnClickListener { VideoStore.select(this@MainActivity, index); updateInfo(); renderList() }
                    savedList.addView(this)
                }
            }
        }
        renderList()
        button("다음 영상으로 변경") { VideoStore.next(this); updateInfo(); renderList() }
        button("▶ 선택 영상 재생") { playSelected() }
        text("집중 타이머", 20f)
        val timerLabel = text("25:00", 26f).apply { gravity = Gravity.CENTER }
        button("25분 집중 시작 / 다시 시작") {
            timer?.cancel(); remaining = 25 * 60L
            timer = object : CountDownTimer(remaining * 1000, 1000) {
                override fun onTick(ms: Long) {
                    remaining = ms / 1000
                    timerLabel.text = "%02d:%02d".format(remaining / 60, remaining % 60)
                }
                override fun onFinish() { timerLabel.text = "완료!"; toast("25분 집중 완료") }
            }.start()
        }
        button("타이머 정지") { timer?.cancel() }
        text("홈 화면 빈 곳 길게 누르기 → 위젯 → Study Spark → 추가.", 14f)
        updateInfo()
        if (intent?.action == "PLAY_SELECTED") playSelected()
    }
    private fun youtubeId(s: String): String? {
        val uri = try { Uri.parse(s.trim()) } catch (_: Exception) { return null }
        val host = (uri.host ?: "").lowercase()
        val id = when {
            host == "youtu.be" || host == "www.youtu.be" -> uri.pathSegments.firstOrNull()
            host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com" ->
                if (uri.pathSegments.firstOrNull() == "shorts" || uri.pathSegments.firstOrNull() == "embed")
                    uri.pathSegments.getOrNull(1)
                else uri.getQueryParameter("v")
            else -> null
        }
        return id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    }
    private fun save(type: String, url: String, title: String, id: String = "") {
        VideoStore.add(this, SavedVideo(type, url, title, id))
        updateInfo(); toast("영상이 저장됐어요")
        recreate()
    }
    private fun updateInfo() {
        info.text = VideoStore.selected(this)?.title ?: "아직 등록된 영상이 없습니다"
    }
    private fun playSelected() {
        val url = VideoStore.selected(this)?.url ?: run { toast("먼저 영상을 등록해 주세요"); return }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try { startActivity(intent) } catch (_: Exception) { toast("재생 앱을 찾을 수 없어요") }
    }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    @Deprecated("Uses startActivityForResult for a small dependency-free prototype")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 42 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) { }
        var name = "내 영상"
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) name = c.getString(0) ?: name
        }
        save("local", uri.toString(), name)
    }
    override fun onDestroy() { timer?.cancel(); super.onDestroy() }
}
