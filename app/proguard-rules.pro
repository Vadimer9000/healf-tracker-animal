# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.petpulse.tracker.**$$serializer { *; }
-keepclassmembers class com.petpulse.tracker.** {
    *** Companion;
}
-keepclasseswithmembers class com.petpulse.tracker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Keep only @Serializable data classes rather than whole network/security/prefs packages
-keep @kotlinx.serialization.Serializable class com.petpulse.tracker.** { *; }

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-dontwarn dagger.hilt.internal.aggregatedroot.codegen.**
-dontwarn dagger.hilt.android.internal.lifecycle.**

# DataStore Preferences / Protobuf lite
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.datastore.**

# Room entities, databases & TypeConverters
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class com.petpulse.tracker.** { *; }
-keepclassmembers class com.petpulse.tracker.core.database.** {
    @androidx.room.TypeConverter <methods>;
}
-dontwarn androidx.room.**

# Keep models & navigation routes used by reflection/serialization; allow R8 to obfuscate API client & entitlements logic
-keep class com.petpulse.tracker.core.model.** { *; }
-keep class com.petpulse.tracker.core.navigation.** { *; }
-keep class com.petpulse.tracker.core.export.backup.** { *; }

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# WorkManager & Notification receivers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.petpulse.tracker.core.notifications.** { *; }
-dontwarn androidx.work.**

# Coil
-dontwarn coil.**

# Haze (Liquid Glass blur)
-keep class dev.chrisbanes.haze.** { *; }
-dontwarn dev.chrisbanes.haze.**

# Compose
-keepclassmembers class * extends androidx.compose.runtime.State { *; }
-dontwarn androidx.compose.**

# Preserve line numbers for readable crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
