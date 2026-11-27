-keepattributes SourceFile,LineNumberTable
-dontobfuscate

-keep class kotlin.Metadata { *; }
-keepclassmembers class ** {
    @kotlin.Metadata *;
}

-keep class kotlinx.coroutines.** { *; }
-keep class kotlin.coroutines.** { *; }
-keep class androidx.compose.runtime.** { *; }

-keep class com.coolappstore.spectra.** { *; }
-keep class com.aistra.hail.** { *; }
