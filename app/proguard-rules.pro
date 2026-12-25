-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class io.github.c2k27.dms.core.storage.DmsDatabase_Impl { *; }

-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

-keep class android.security.keystore.** { *; }
-keep class javax.crypto.** { *; }

-keep class androidx.biometric.** { *; }

-keep class io.github.c2k27.dms.core.monitor.SecurityMonitorWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

-keep class io.github.c2k27.dms.DmsApplication { *; }
-keep class io.github.c2k27.dms.MainActivity { *; }
-keep class io.github.c2k27.dms.core.monitor.DmsSignalReceiver { *; }
-keep class io.github.c2k27.dms.core.monitor.DmsMonitoringService { *; }
-keep class io.github.c2k27.dms.core.protection.DmsDeviceAdminReceiver { *; }
-keep class io.github.c2k27.dms.core.protection.DmsLockdownTileService { *; }

-dontwarn android.os.SystemProperties
