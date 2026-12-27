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


## v0.7 install compatibility

v0.7 uses applicationId `com.studyspark.app.fresh` so it can install alongside previously signed `com.studyspark.app` builds. Existing videos remain in the old app and are not automatically imported. Do not uninstall the old app before recording any links you need. Future updates to this new package require the same signing certificate; the workflow currently caches its debug signing keystore on a best-effort basis. Device installation and upgrade tests are still needed.


## Home-screen overlay player (0.8.1)

Tapping the Study Spark widget launches a small, movable floating video window above the home screen. On first use grant the Android “Display over other apps” permission. Locally selected videos play with sound; YouTube embeds need a tap and may refuse playback. The window is **not an actual playing widget** because Android AppWidget RemoteViews cannot host a live video surface. The overlay shows a foreground notification and has a close (X) control.

0.8.1 uses a distinct application ID `com.studyspark.app.overlay` because the previously built 0.7 and 0.8 debug APKs had different signing certificates. Existing installations may coexist, but saved videos are not automatically transferred. This is a temporary compatibility measure; future in-place updates require properly managed persistent signing keys.
