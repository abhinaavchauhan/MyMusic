# Proguard and R8 optimization rules for MyMusic

# Strip verbose, debug, and info logs in release builds for privacy and binary cleanliness
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# AndroidX Media3 (ExoPlayer & Session)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# AndroidX Room
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Entity class * { *; }

# Models used in Room persistence
-keep class com.example.mymusic.models.** { *; }

# Glide & Palette
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule { <init>(...); }
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
-dontwarn com.bumptech.glide.**

# Lottie Animation
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**

# Google Material Components
-keep class com.google.android.material.** { *; }
-dontwarn com.google.android.material.**
