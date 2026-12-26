# Keep attributes for OkHttp, Coroutines, and Compose runtime reflection
-keepattributes Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep AndroidX / Coil decoders
-keep class coil.** { *; }
-keep class android.graphics.ImageDecoder { *; }

# Keep data models
-keep class app.xenon.android.data.** { *; }
