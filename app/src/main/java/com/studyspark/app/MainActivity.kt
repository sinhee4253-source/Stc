package com.studyspark.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
        heading("영상 하나 보고, 공부 한 번 시작하기.", 15f)
        heading("유튜브 앱에서 공유 → Study Spark로 바로 저장할 수 있어요.", 14f)
        heading("유튜브 영상 추가")
        linkInput = EditText(this).apply {
            hint = "유튜브 영상 또는 Shorts 링크"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            root.addView(this)
        }
        action("📋 클립보드 링크 붙여넣기") {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val pasted = clipboard.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            if (pasted.isBlank()) toast("복사한 링크가 없어요") else {
                linkInput.setText(pasted)
                toast("링크를 붙여넣었어요. 저장 버튼을 눌러 주세요")
            }
        }
        action("＋ 유튜브 영상 저장") {
            val id = youtubeId(linkInput.text.toString())
            if (id == null) {
                toast("유효한 YouTube 주소를 입력해 주세요")
            } else {
                val title = "YouTube · $id"
                VideoStore.add(this, SavedVideo("youtube", "https://www.youtube.com/watch?v=$id", title, id))
                linkInput.setText("")
                updateLibrary()
                toast("영상이 저장됐어요")
            }
        }
        action("＋ 내 휴대폰 영상 추가") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "video/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }, PICK_VIDEO)
        }
        heading("내 영상 보관함")
        heading("영상 제목을 누르면 위젯에 적용돼요. 길게 누르면 이름 수정·삭제.", 13f)
        library = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            root.addView(this)
        }
        status = heading("")
        action("▶ 지금 선택된 영상 재생") { playSelected() }
        action("❯ 다음 영상") {
            VideoStore.next(this)
            updateLibrary()
        }
        action("⤨ 무작위 영상 선택") {
            VideoStore.random(this)
            updateLibrary()
        }
        heading("앱 업데이트")
        action("🔄 새 버전 확인") { checkForUpdates(showResult = true) }
        heading("GitHub에 정식으로 올라온 APK만 확인해요. 설치 전에는 확인을 요청해요.", 13f)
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
        val candidate = Regex("https?://[^\\s]+").findAll(text)
            .map { it.value.trimEnd('.', ',', ')', ']', '!', '。') }
            .firstOrNull { youtubeId(it) != null }
            ?: text.trim()
        val id = youtubeId(candidate)
        if (id == null) {
            toast("공유된 내용에 유튜브 영상 링크가 없어요")
            return
        }
        val video = SavedVideo("youtube", "https://www.youtube.com/watch?v=$id", "YouTube · $id", id)
        VideoStore.add(this, video)
        linkInput.setText("")
        updateLibrary()
        toast("유튜브 영상을 Study Spark에 저장했어요")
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
        val selected = VideoStore.selectedIndex(this)
        if (videos.isEmpty()) {
            library.addView(TextView(this).apply {
                text = "아직 영상이 없어요. 링크나 내 영상을 추가해 주세요."
                setPadding(0, 15, 0, 15)
            })
        }
        videos.forEachIndexed { index, video ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val title = Button(this).apply {
                text = (if (index == selected) "✓ " else "") +
                    (if (video.favorite) "★ " else "") + video.title
                setAllCaps(false)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    VideoStore.select(this@MainActivity, index)
                    updateLibrary()
                }
                setOnLongClickListener {
                    showVideoOptions(index)
                    true
                }
            }
            val star = Button(this).apply {
                text = if (video.favorite) "★" else "☆"
                contentDescription = "즐겨찾기 전환"
                setOnClickListener {
                    VideoStore.toggleFavorite(this@MainActivity, index)
                    updateLibrary()
                }
            }
            row.addView(title)
            row.addView(star)
            library.addView(row)
        }
        status.text = VideoStore.selected(this)?.title?.let { "위젯 선택 영상: $it" }
            ?: "위젯에 표시할 영상을 등록해 주세요"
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
        startActivity(Intent(this, PlayerActivity::class.java))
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
