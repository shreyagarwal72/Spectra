-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-keep class kotlin.Metadata { *; }
-keepclassmembers class ** {
    @kotlin.Metadata *;
}

# Keep WorkManager, Room, and AndroidX Startup classes instantiated via reflection
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); *; }
-keep class * extends androidx.work.ListenableWorker { <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * extends androidx.work.InputMerger { <init>(); }
-keep class androidx.work.** { *; }
-keep class androidx.startup.** { *; }
-dontwarn androidx.work.impl.**

# Keep JavascriptInterface bridges (AI Image Upscaler)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Shizuku, Dhizuku & HiddenApiBypass
-keep class rikka.shizuku.** { *; }
-keep class com.rosan.dhizuku.** { *; }
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn android.app.ActivityThread
-dontwarn rikka.shizuku.**
-dontwarn com.rosan.dhizuku.**
-dontwarn org.lsposed.hiddenapibypass.**

# Specific reflection keeps for Spectra components instead of whole-package wildcard
-keep class app.spectra.tweaker.shizuku.** { *; }
-keep class app.spectra.tweaker.features.intentshell.IntentShellReceiver { *; }
-keep class app.spectra.tweaker.features.tiles.** { *; }
-keepnames class app.spectra.tweaker.** extends android.app.Service
-keepnames class app.spectra.tweaker.** extends android.content.BroadcastReceiver
-keepnames class app.spectra.tweaker.** extends android.app.Activity
-keep class com.aistra.hail.** { *; }

# Live Caption: Vosk binds to native code through JNA by name
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-dontwarn java.awt.**

# Widget settings are stored as JSON by Gson, so field and enum names must stay stable.
-keep class app.spectra.tweaker.features.widgets.WidgetConfig { *; }
-keep enum app.spectra.tweaker.features.widgets.Widget** { *; }

# libadb-android + Conscrypt (reflection / optional platform classes)
-keep class io.github.muntashirakon.adb.** { *; }
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn sun.security.x509.**
-dontwarn io.github.muntashirakon.adb.**
