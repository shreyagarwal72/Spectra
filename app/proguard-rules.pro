-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-keep class kotlin.Metadata { *; }
-keepclassmembers class ** {
    @kotlin.Metadata *;
}

-keep class kotlinx.coroutines.** { *; }
-keep class kotlin.coroutines.** { *; }
-keep class androidx.compose.runtime.** { *; }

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

-keep class com.coolappstore.spectra.** { *; }
-keep class com.aistra.hail.** { *; }
