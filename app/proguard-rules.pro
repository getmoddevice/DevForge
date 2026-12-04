# DevForge R8 / ProGuard Configuration
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Kotlinx Serialization generated serializers
-keepattributes SourceFile,LineNumberTable
-keep class kotlinx.serialization.json.** { *; }
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.devforge.app.**$$serializer { *; }
-keepclassmembers class com.devforge.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.devforge.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room entities and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class com.devforge.app.** { *; }

# OkHttp warnings suppression for optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# MediaPipe Tasks GenAI & AndroidX Biometric
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-keep class androidx.biometric.** { *; }
-dontwarn androidx.biometric.**
