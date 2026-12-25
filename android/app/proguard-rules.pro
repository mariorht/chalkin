# =============================================================================
# Chalkin Android R8 / ProGuard rules
# =============================================================================

# Preserve generic signatures, annotations, and source/line info for stack traces
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

# --- Kotlinx Serialization ---
-keep,includedescriptorclasses class es.chalkin.app.data.remote.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class **$$serializer { *; }
-keepclassmembers class **$Companion {
    *** serializer(...);
}
-keepclasseswithmembers class * {
    public <init>(int, ..., kotlinx.serialization.internal.SerializationConstructorMarker);
}

# --- Retrofit interfaces ---
-keep interface es.chalkin.app.data.remote.ChalkinApi { *; }
-keep interface es.chalkin.app.data.RefreshApi { *; }

# --- Room entities & DAOs ---
-keep class es.chalkin.app.data.local.** { *; }

# --- WorkManager workers (instantiated reflectively) ---
-keep class es.chalkin.app.data.SyncWorker { *; }

# --- WebView JavaScript bridge (GymMapPicker) ---
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# --- Suppress harmless optional/compile-only warnings from OkHttp/Conscrypt/Tink ---
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**
-dontwarn com.google.errorprone.annotations.**
