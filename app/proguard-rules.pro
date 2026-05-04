# Keep yt-dlp / ffmpeg / aria2c reflective bindings.
-keep class com.yausername.** { *; }
-dontwarn com.yausername.**

# Room generated code.
-keep class androidx.room.** { *; }

# Media3.
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
