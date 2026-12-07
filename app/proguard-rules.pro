# Flix Vision R8 / ProGuard optimization rules (code & resource shrinking for lean release builds)

# Retain Moshi KSP-generated JsonAdapters & DTO constructor signatures
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep @com.squareup.moshi.JsonQualifier @interface *
-keep class **JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}

# Retrofit service interface & generic return types
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep interface com.example.network.TmdbApiService { *; }
-keep interface com.example.network.InternetArchiveApiService { *; }

# Keep Room database & generated implementation
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer HLS & HTTP data source safety
-dontwarn androidx.media3.**
-keep class androidx.media3.exoplayer.hls.HlsMediaSource$Factory { *; }

# Coroutines fast MainDispatcher optimization & debug probe removal
-assumenosideeffects class kotlinx.coroutines.DebugKt {
    boolean getASSERTIONS_ENABLED() return false;
    boolean getDEBUG() return false;
    boolean getRECOVER_STACK_TRACES() return false;
}
-dontwarn kotlinx.coroutines.debug.**

# Suppress optional platform warnings from OkHttp / Conscrypt / Retrofit / Coil
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn retrofit2.Platform$Java8
-dontwarn kotlin.Unit

# Strip verbose / debug / info logs in release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
