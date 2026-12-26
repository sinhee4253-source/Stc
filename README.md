# Study Spark 0.4 — Android

Study-motivation video library and home-screen widget for Android.

## Add videos directly from the YouTube app

1. Open a video or Short in the YouTube app.
2. Tap **Share (공유)**.
3. Select **Study Spark** in Android's share sheet (tap **More (더보기)** if needed).
4. Study Spark automatically saves the shared YouTube link and sets it as the current widget video.

Alternatively use **클립보드 링크 붙여넣기** or paste a URL manually. YouTube videos are opened in the YouTube app; Study Spark does not download them.

Other features: local video picker, 4×2 resizable thumbnail widget, favorites, title editing, removing items from the app list, random/next video selection, 10/25/50-minute focus timer. Local files are selected from the device, not uploaded. The widget opens the current video on tap; it doesn't play the video inline. The timer is activity-based and is not a background alarm.

## Install

In GitHub Actions, open the most recent successful **Build Android APK** workflow. Download the **StudySpark-debug-apk** artifact and extract `app-debug.apk`. Open the APK on an Android phone and allow installation from that source if prompted.

This is an unsigned release / personal signed debug build for testing, not a Play Store app; physical-device functionality has not been verified.
