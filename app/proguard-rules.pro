# DMS R8 / ProGuard Rules

# Preserve Room database, generated _Impl classes, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class io.github.c2k27.dms.core.storage.DmsDatabase_Impl { *; }

# Preserve DataStore Preferences & Protobuf lite messages
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve AndroidKeyStore & JCA cryptographic classes
-keep class android.security.keystore.** { *; }
-keep class javax.crypto.** { *; }

# Preserve BiometricPrompt callbacks and fragment components
-keep class androidx.biometric.** { *; }

# Preserve WorkManager workers instantiated by reflection
-keep class io.github.c2k27.dms.core.monitor.SecurityMonitorWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve Android components declared in AndroidManifest.xml
-keep class io.github.c2k27.dms.DmsApplication { *; }
-keep class io.github.c2k27.dms.MainActivity { *; }
-keep class io.github.c2k27.dms.core.monitor.DmsSignalReceiver { *; }
-keep class io.github.c2k27.dms.core.monitor.DmsMonitoringService { *; }
-keep class io.github.c2k27.dms.core.protection.DmsDeviceAdminReceiver { *; }
-keep class io.github.c2k27.dms.core.protection.DmsLockdownTileService { *; }

# SystemProperties is accessed via guarded reflection in DeviceSecurityAssessor
-dontwarn android.os.SystemProperties
