# Keep org.json (bundled rules already cover most libraries; tests rely on it too).
-keep class org.json.** { *; }
-dontwarn org.json.**
