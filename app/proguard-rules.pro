# MusClone: jaga kelas aplikasi dari obfuscation agresif (bridge WebView,
# shortcut, dan komponen Android dirujuk lewat manifest/refleksi).
-keep class com.ruangakun.app.** { *; }
-keep class androidx.webkit.** { *; }
-dontwarn org.jetbrains.**
