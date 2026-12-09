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
-keep class app.spectra.tweaker.features.controlcenter.CcInputMonitorService { *; }
-keep class app.spectra.tweaker.features.controlcenter.CcInputMonitorService$* { *; }
-keep class app.spectra.tweaker.features.controlcenter.CcShadeSuppressService { *; }
-keep class app.spectra.tweaker.features.intentshell.IntentShellReceiver { *; }
-keep class app.spectra.tweaker.features.tiles.** { *; }
-keepnames class app.spectra.tweaker.** extends android.app.Service
-keepnames class app.spectra.tweaker.** extends android.content.BroadcastReceiver
-keepnames class app.spectra.tweaker.** extends android.app.Activity
-keepnames class com.aistra.hail.ui.** { *; }
-keep class com.aistra.hail.work.** { <init>(...); }

# Live Caption: Vosk binds to native code through JNA by name
-keep class org.vosk.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { public *; }
-dontwarn java.awt.**

# Widget settings are stored as JSON by Gson, so field and enum names must stay stable.
-keep class app.spectra.tweaker.features.widgets.WidgetConfig { *; }
-keep enum app.spectra.tweaker.features.widgets.Widget** { *; }

# libadb-android + Conscrypt (JNI + JCA provider only, instead of keeping all classes)
-keepclassmembers class io.github.muntashirakon.adb.** { native <methods>; }
-keep class org.conscrypt.NativeCrypto { *; }
-keep class org.conscrypt.OpenSSLProvider { *; }
-keepclassmembers class org.conscrypt.** { native <methods>; }
-dontwarn org.conscrypt.**
-dontwarn sun.security.x509.**
-dontwarn io.github.muntashirakon.adb.**
