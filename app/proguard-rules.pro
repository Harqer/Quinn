-dontwarn kotlin.IgnorableReturnValue
-dontwarn kotlin.MustUseReturnValues
-dontwarn kotlin.time.Instant$Companion
-dontwarn kotlin.time.Instant

# Hilt Keep Rules (just in case they aren't bundled)
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.components.ActivityComponent

# Gson Keep Rules for Models
-keep class com.musically.studio.network.** { *; }
-keep class com.musically.studio.ui.models.** { *; }
-keep class io.github.jan.supabase.** { *; }

# Media3 Keep Rules
-keep class androidx.media3.** { *; }
