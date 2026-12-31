# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

-keepclassmembers class com.example.engine.DevShieldBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.engine.DevShieldBridge { *; }
-keep class com.example.engine.GeminiKeyStore { *; }
-keep class com.example.engine.GeminiDirectClient { *; }
-keep class com.example.engine.QuizAiSolver { *; }
-keep class com.example.engine.WebAiAssistant { *; }
-keep class com.example.engine.BuiltInTorEngine { *; }
-keep class com.example.firebase.** { *; }
-keep class com.example.data.local.** { *; }

# Keep embedded Tor JNI & control library classes
-keep class org.torproject.jni.** { *; }
-keep class net.freehaven.tor.control.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# Preserve annotations and Kotlin metadata for Firebase / Room / Compose reflection
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-keep class com.google.firebase.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**

