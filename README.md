# Study Spark 0.3 — Android

Native Android app with home screen video thumbnail widget, YouTube links, local video selection, favorite videos, video renaming/deletion, random video selection and 10/25/50-minute focus timers.

The thumbnail widget opens the selected video in the associated video app; it cannot play a video inline. Selected local videos stay on the device and are not uploaded.

## Install

Find the latest successful **Build Android APK** run in GitHub Actions. Download the **StudySpark-debug-apk** artifact and unzip it to obtain `app-debug.apk`. Android may request permission to install from your file manager.

This is a personal debug APK, not a Play Store release. Focus countdown currently runs only while the Activity stays alive and is not a background alarm.
