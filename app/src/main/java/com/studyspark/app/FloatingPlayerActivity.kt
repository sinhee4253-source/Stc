package com.studyspark.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast

/** Widget launch trampoline: ask once for overlay access, then return to the launcher. */
class FloatingPlayerActivity : Activity() {
    private var asked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (VideoStore.selected(this) == null) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        if (Settings.canDrawOverlays(this)) {
            startPlayer()
        } else {
            asked = true
            Toast.makeText(this, "홈 화면에서 영상을 보려면 '다른 앱 위에 표시'를 허용해 주세요.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
    }

    override fun onResume() {
        super.onResume()
        if (asked && Settings.canDrawOverlays(this)) {
            asked = false
            startPlayer()
        }
    }

    private fun startPlayer() {
        try {
            val intent = Intent(this, FloatingPlayerService::class.java)
            startForegroundService(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "작은 재생창을 실행할 수 없어요.", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
