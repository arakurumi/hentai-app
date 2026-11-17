# ---- Kotlin / serialization ------------------------------------------------
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kurumi.hentai.**$$serializer { *; }
-keepclassmembers class com.kurumi.hentai.** {
    *** Companion;
}
-keepclasseswithmembers class com.kurumi.hentai.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---- Retrofit ---------------------------------------------------------------
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-if interface * { @retrofit2.http.* public *** *(...); }
-keep,allowoptimization,allowshrinking,allowobfuscation class <3>

# ---- Room ------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep class com.kurumi.hentai.data.local.** { *; }
-dontwarn androidx.room.paging.**

# ---- OkHttp / Media3 -------------------------------------------------------
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
