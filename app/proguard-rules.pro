# --- youtubedl-android (yt-dlp + ffmpeg + aria2c) ---------------------
# Reflective bindings + native JNI surface. The native libs look up
# specific Java methods by name, so we must not let R8 rename anything.
-keep class com.yausername.** { *; }
-keepclassmembers class com.yausername.** { *; }
-dontwarn com.yausername.**

# --- Room --------------------------------------------------------------
# Generated _Impl classes resolve fields via direct getter/setter; they
# also reflect on annotations. Cheaper to keep the world than to debug
# a missing field at runtime.
-keep class androidx.room.** { *; }
-keepclassmembers class androidx.room.** { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }
-keep @androidx.room.Database class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# --- Media3 / ExoPlayer ------------------------------------------------
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# --- App data layer ----------------------------------------------------
# The Video / StateManifest / ManifestVideo classes are referenced by
# Room (column names), kotlinx.serialization (field names), and the
# manifest restore code (constructor parameters). Keep them whole.
-keep class com.ytdlp.downloader.data.** { *; }
-keepclassmembers class com.ytdlp.downloader.data.** { *; }

# --- kotlinx.serialization ---------------------------------------------
# The library's own consumer rules cover most of this, but for our own
# @Serializable classes we explicitly preserve the generated $serializer
# companions and Companion.serializer() lookups.
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.ytdlp.downloader.**$$serializer { *; }
-keepclassmembers class com.ytdlp.downloader.** {
    *** Companion;
}
-keepclasseswithmembers class com.ytdlp.downloader.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class kotlinx.serialization.** { *; }
-dontwarn kotlinx.serialization.**

# --- Coil --------------------------------------------------------------
# Coil 2.x uses reflection for image decoders only when fetching uncommon
# types we don't ship (SVG etc). Suppress warnings, the consumer rules
# in the AAR keep the runtime path.
-dontwarn coil.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# --- Compose -----------------------------------------------------------
# Compose ships strong consumer rules; keep this section minimal to avoid
# fighting the toolchain. The runtime needs reflective access to the
# generated ComposableSingletons and to keep @Stable / @Immutable
# annotations around for the runtime to read.
-keep class androidx.compose.runtime.ComposableLambdaImpl { *; }
-keepclassmembers class **ComposableSingletons$* { *; }

# material-icons-extended exposes every icon as a top-level property
# whose getter is a lambda. R8 has historically miscounted those as
# unused; keep the whole set since it's only referenced lazily.
-keep class androidx.compose.material.icons.** { *; }
-dontwarn androidx.compose.material.icons.**

# --- Kotlin / Coroutines ----------------------------------------------
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.android.AndroidDispatcherFactory {}

# Keep stack traces useful in crash reports.
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
