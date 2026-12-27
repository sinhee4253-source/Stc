package com.studyspark.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.ComponentName
import android.app.WallpaperManager
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CountDownTimer
import android.provider.OpenableColumns
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var linkInput: EditText
    private lateinit var library: LinearLayout
    private lateinit var countLabel: TextView
    private lateinit var searchInput: EditText
    private var onlyFavorites = false
    private lateinit var timerDisplay: TextView
    private var timer: CountDownTimer? = null
    private var remainingSeconds = 25 * 60L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 32, 28, 28)
            setBackgroundColor(0xFFF7F9FF.toInt())
        }
        setContentView(ScrollView(this).apply { addView(root) })

        fun heading(value: String, size: Float = 18f): TextView =
            TextView(this).apply {
                text = value
                textSize = size
                setTextColor(0xFF172540.toInt())
                setPadding(0, 12, 0, 8)
                root.addView(this)
            }

        fun action(value: String, onTap: () -> Unit): Button =
            Button(this).apply {
                text = value
                setAllCaps(false)
                setOnClickListener { onTap() }
                root.addView(this)
            }

        heading("STUDY SPARK ✦", 27f)
        heading("위젯 한 번, 바로 공부 시작", 15f)
        countLabel = heading("저장된 영상 0개", 20f)
        heading("1. 영상 담기", 21f)
        action("▶ 유튜브에서 영상 찾기") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=study+motivation")))
            } catch (_: Exception) {
                toast("유튜브를 열 수 없어요")
            }
        }
        heading("유튜브에서 영상의 공유 → Study Spark를 누르면 자동 저장돼요.", 14f)
        action("📋 복사한 유튜브 링크 바로 저장") {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val pasted = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (!saveYouTubeText(pasted)) toast("먼저 유튜브에서 공유 → 링크 복사를 해 주세요")
        }
        action("＋ 휴대폰에 저장된 영상 선택") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, PICK_VIDEO)
        }
        heading("직접 링크 입력 (선택 사항)", 14f)
        linkInput = EditText(this).apply {
            hint = "유튜브 URL 붙여넣기"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            root.addView(this)
        }
        action("링크 저장") {
            if (saveYouTubeText(linkInput.text.toString())) linkInput.setText("")
            else toast("유튜브 영상 링크를 확인해 주세요")
        }

        heading("2. 내 영상 보관함", 21f)
        searchInput = EditText(this).apply {
            hint = "저장한 영상 검색"
            setSingleLine(true)
            root.addView(this)
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    if (::library.isInitialized) updateLibrary()
                }
                override fun afterTextChanged(s: android.text.Editable?) {}
            })
        }
        action("★ 즐겨찾기만 보기 / 전체 보기") {
            onlyFavorites = !onlyFavorites
            updateLibrary()
        }
        heading("제목을 누르면 위젯에 지정, 길게 누르면 이름 변경·삭제", 13f)
        library = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            root.addView(this)
        }
        status = heading("")
        action("▶ 선택한 영상 작은 창으로 즉시 재생") {
            if (VideoStore.selected(this) == null) toast("영상을 먼저 저장해 주세요")
            else {
                currentFocus?.clearFocus()
                val input = getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                input.hideSoftInputFromWindow(window.decorView.windowToken, 0)
                startActivity(Intent(this, FloatingPlayerActivity::class.java))
            }
        }
        action("❯ 위젯의 다음 영상") {
            VideoStore.next(this); updateLibrary()
        }
        action("⤨ 무작위 영상 선택") {
            VideoStore.random(this); updateLibrary()
        }
        heading("3. 앱 업데이트", 18f)
        action("🔄 새 버전 확인") { checkForUpdates(showResult = true) }
        heading("업데이트는 확인 후 설치할 수 있어요.", 13f)
        heading("4. 누르지 않아도 보이는 반복 영상", 18f)
        heading("휴대폰 영상을 선택하고 아래 버튼을 누르면 홈 화면 배경에서 소리 없이 반복 재생돼요. 유튜브 링크는 배경 영상으로 직접 사용할 수 없어요.", 13f)
        action("▣ 선택한 영상으로 라이브 배경화면 설정") {
            val video = VideoStore.selected(this)
            if (video == null || video.type != "local") {
                toast("배경화면에 사용할 휴대폰 영상을 먼저 선택해 주세요")
            } else {
                try {
                    startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                        putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            ComponentName(this@MainActivity, LoopWallpaperService::class.java))
                    })
                } catch (_: Exception) { toast("이 기기에서 라이브 배경화면 설정을 열 수 없어요") }
            }
        }
        heading("집중 타이머")
        timerDisplay = heading("25:00", 29f).apply { gravity = Gravity.CENTER }
        action("10분 집중") { startTimer(10) }
        action("25분 집중") { startTimer(25) }
        action("50분 집중") { startTimer(50) }
        action("일시정지") {
            timer?.cancel()
            toast("타이머가 일시정지됐어요")
        }
        action("이어하기") { resumeTimer() }
        heading("홈 화면을 길게 누른 뒤 → 위젯 → Study Spark를 추가해 봐.", 14f)
        updateLibrary()
        checkForUpdates(showResult = false)
        if (intent?.action == "PLAY_SELECTED") playSelected()
        else handleSharedIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedIntent(intent)
    }

    private fun handleSharedIntent(received: Intent?) {
        if (received?.action != Intent.ACTION_SEND || received.type != "text/plain") return
        val text = received.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        if (!saveYouTubeText(text)) toast("유튜브 영상 링크를 찾지 못했어요")
        setIntent(Intent(this, MainActivity::class.java))
    }

    private fun saveYouTubeText(text: String): Boolean {
        val candidate = Regex("https?://[^\\s]+").findAll(text)
            .map { it.value.trimEnd('.', ',', ')', ']', '!', '。') }
            .firstOrNull { youtubeId(it) != null } ?: text.trim()
        val id = youtubeId(candidate) ?: return false
        val url = "https://www.youtube.com/watch?v=$id"
        val alreadySaved = VideoStore.all(this).any { it.url == url }
        VideoStore.add(this, SavedVideo("youtube", url, "YouTube · $id", id))
        fetchVideoTitle(url)
        if (::library.isInitialized) updateLibrary()
        toast(if (alreadySaved) "기존 영상이 선택됐어요" else "영상 저장 완료! 총 ${VideoStore.all(this).size}개")
        return true
    }

    /** Optional public oEmbed metadata: saved links still work if YouTube declines. */
    private fun fetchVideoTitle(url: String) {
        UPDATE_EXECUTOR.execute {
            try {
                val request = "https://www.youtube.com/oembed?format=json&url=" +
                    java.net.URLEncoder.encode(url, "UTF-8")
                val connection = URL(request).openConnection() as HttpURLConnection
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.setRequestProperty("User-Agent", "StudySpark/0.9")
                try {
                    if (connection.responseCode == 200) {
                        val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                        val title = json.optString("title").take(100).trim()
                        if (title.isNotEmpty()) {
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    val index = VideoStore.all(this).indexOfFirst { it.url == url }
                                    if (index >= 0 && VideoStore.all(this)[index].title.startsWith("YouTube · ")) {
                                        VideoStore.rename(this, index, title)
                                        updateLibrary()
                                    }
                                }
                            }
                        }
                    }
                } finally { connection.disconnect() }
            } catch (_: Exception) { /* manual rename remains available */ }
        }
    }

    /** This only checks the official GitHub Releases endpoint; no self-install permissions. */
    private fun checkForUpdates(showResult: Boolean) {
        UPDATE_EXECUTOR.execute {
            var message: String? = null
            var newVersion: String? = null
            var releaseNotes = ""
            var downloadUrl: String? = null
            try {
                val conn = URL(UPDATE_API).openConnection() as HttpURLConnection
                conn.connectTimeout = 7000
                conn.readTimeout = 7000
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.setRequestProperty("User-Agent", "StudySpark-Android")
                val code = conn.responseCode
                if (code == 200) {
                    val json = conn.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                    newVersion = json.optString("tag_name").removePrefix("v")
                    releaseNotes = json.optString("body", "")
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                                val url = asset.optString("browser_download_url")
                                if (url.startsWith("https://github.com/sinhee4253-source/Stc/releases/download/")) {
                                    downloadUrl = url
                                    break
                                }
                            }
                        }
                    }
                    if (downloadUrl == null) message = "새 릴리스에 APK 설치 파일이 없어요."
                } else if (code == 404) {
                    message = "아직 공개된 업데이트가 없어요."
                } else {
                    message = "업데이트 서버 응답: $code"
                }
                conn.disconnect()
            } catch (_: Exception) {
                message = "인터넷 연결을 확인하고 다시 시도해 주세요."
            }

            val newer = newVersion != null && isNewer(newVersion!!, currentVersion())
            val finalUrl = downloadUrl
            val version = newVersion ?: ""
            val notes = releaseNotes
            val result = message
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (newer && finalUrl != null) {
                    AlertDialog.Builder(this)
                        .setTitle("Study Spark $version 업데이트")
                        .setMessage(
                            "현재 버전: ${currentVersion()}\\n새 버전: $version\\n\\n" +
                            notes.take(700) +
                            "\\n\\nAPK가 다운로드되면 휴대폰에서 직접 설치해 주세요. " +
                            "기존 버전과 서명 키가 다르면 덮어쓰기가 안 될 수 있어요."
                        )
                        .setNegativeButton("나중에", null)
                        .setPositiveButton("APK 다운로드") { _, _ ->
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)))
                            } catch (_: Exception) {
                                toast("다운로드 페이지를 열 수 없어요")
                            }
                        }
                        .show()
                } else if (showResult) {
                    AlertDialog.Builder(this)
                        .setTitle("업데이트 확인")
                        .setMessage(
                            result ?: if (newer) "새 버전이 있지만 APK 다운로드 링크를 찾지 못했어요."
                            else "최신 버전이에요. (현재 ${currentVersion()})"
                        )
                        .setPositiveButton("확인", null).show()
                }
            }
        }
    }

    private fun currentVersion(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "0"
    } catch (_: Exception) { "0" }

    private fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split(".").map { it.toIntOrNull() ?: 0 }
        val b = current.split(".").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun updateLibrary() {
        library.removeAllViews()
        val videos = VideoStore.all(this)
        val favorites = videos.count { it.favorite }
        countLabel.text = "저장된 영상 ${videos.size}개 · 즐겨찾기 ${favorites}개"
        val selected = VideoStore.selectedIndex(this)
        val term = searchInput.text.toString().trim()
        val visible = videos.withIndex().filter { (_, video) ->
            (!onlyFavorites || video.favorite) &&
                (term.isEmpty() || video.title.contains(term, ignoreCase = true) ||
                    video.youtubeId.contains(term, ignoreCase = true))
        }
        if (visible.isEmpty()) {
            library.addView(TextView(this).apply {
                text = if (videos.isEmpty()) "아직 저장한 영상이 없어요. 유튜브에서 공유해 보세요."
                       else "표시할 영상이 없어요. 검색어나 즐겨찾기 필터를 확인해 주세요."
                setPadding(0, 15, 0, 15)
            })
        }
        visible.forEach { (index, video) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val title = Button(this).apply {
                text = (if (index == selected) "✓ " else "") +
                    (if (video.favorite) "★ " else "") +
                    (if (video.type == "youtube") "▶ " else "▣ ") + video.title
                setAllCaps(false)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    VideoStore.select(this@MainActivity, index)
                    updateLibrary()
                }
                setOnLongClickListener { showVideoOptions(index); true }
            }
            val star = Button(this).apply {
                text = if (video.favorite) "★" else "☆"
                contentDescription = "즐겨찾기 변경"
                setOnClickListener {
                    VideoStore.toggleFavorite(this@MainActivity, index)
                    updateLibrary()
                }
            }
            row.addView(title)
            row.addView(star)
            library.addView(row)
        }
        status.text = VideoStore.selected(this)?.title?.let { "위젯 영상: $it" }
            ?: "위젯에 표시할 영상이 없어요"
    }

    private fun showVideoOptions(index: Int) {
        val video = VideoStore.all(this).getOrNull(index) ?: return
        AlertDialog.Builder(this)
            .setTitle(video.title)
            .setItems(arrayOf("이름 바꾸기", "영상 삭제", "취소")) { _, which ->
                when (which) {
                    0 -> {
                        val field = EditText(this).apply {
                            setText(video.title)
                            setSingleLine(true)
                        }
                        AlertDialog.Builder(this)
                            .setTitle("영상 이름 바꾸기")
                            .setView(field)
                            .setNegativeButton("취소", null)
                            .setPositiveButton("저장") { _, _ ->
                                VideoStore.rename(this, index, field.text.toString())
                                updateLibrary()
                            }.show()
                    }
                    1 -> AlertDialog.Builder(this)
                        .setTitle("이 영상을 목록에서 삭제할까요?")
                        .setMessage("휴대폰에 저장된 원본 영상은 삭제되지 않아요.")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("삭제") { _, _ ->
                            VideoStore.remove(this, index)
                            updateLibrary()
                        }.show()
                }
            }.show()
    }

    private fun startTimer(minutes: Int) {
        timer?.cancel()
        remainingSeconds = minutes * 60L
        timerDisplay.text = "%02d:00".format(minutes)
        resumeTimer()
    }

    private fun resumeTimer() {
        timer?.cancel()
        if (remainingSeconds <= 0) return
        timer = object : CountDownTimer(remainingSeconds * 1000, 1000) {
            override fun onTick(ms: Long) {
                remainingSeconds = (ms + 999) / 1000
                timerDisplay.text = "%02d:%02d".format(
                    remainingSeconds / 60, remainingSeconds % 60
                )
            }
            override fun onFinish() {
                remainingSeconds = 0
                timerDisplay.text = "집중 완료!"
                toast("집중 시간이 끝났어요")
            }
        }.start()
    }

    private fun youtubeId(input: String): String? {
        val uri = try { Uri.parse(input.trim()) } catch (_: Exception) { return null }
        val host = (uri.host ?: "").lowercase()
        val id = when {
            host == "youtu.be" || host == "www.youtu.be" -> uri.pathSegments.firstOrNull()
            host == "youtube.com" || host == "www.youtube.com" || host == "m.youtube.com" ->
                if (uri.pathSegments.firstOrNull() in listOf("shorts", "embed", "live"))
                    uri.pathSegments.getOrNull(1) else uri.getQueryParameter("v")
            else -> null
        }
        return id?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    }

    private fun playSelected() {
        if (VideoStore.selected(this) == null) {
            toast("먼저 영상을 등록해 주세요")
            return
        }
        startActivity(Intent(this, FloatingPlayerActivity::class.java))
    }

    private fun toast(value: String) =
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show()

    @Deprecated("Uses Android document picker without external dependencies")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK_VIDEO || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) { }
        var title = "내 영상"
        contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) title = cursor.getString(0) ?: title
        }
        VideoStore.add(this, SavedVideo("local", uri.toString(), title))
        updateLibrary()
        toast("내 영상을 등록했어요")
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val PICK_VIDEO = 42
        private const val UPDATE_API = "https://api.github.com/repos/sinhee4253-source/Stc/releases/latest"
        private val UPDATE_EXECUTOR = Executors.newSingleThreadExecutor()
    }
}
