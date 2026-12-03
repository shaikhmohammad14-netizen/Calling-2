# Room Database keep rules
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Firebase AI Logic & App Check keep rules
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

# Telecom & Android System Integration
-keep class com.example.service.** { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.worker.** { *; }
-keep class com.example.data.model.** { *; }

# libphonenumber-android
-keep class io.michaelrocks.libphonenumber.android.** { *; }
-dontwarn io.michaelrocks.libphonenumber.android.**

# WorkManager & Biometric
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class androidx.biometric.** { *; }
