# Pitaka ProGuard / R8 rules

# Preserve generics, nested class metadata, annotations, and line numbers for readable crash reports
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# kotlinx.serialization (@Serializable models, generated $$serializer, and Companion accessors)
-keep @kotlinx.serialization.Serializable class com.pitaka.app.** { *; }
-keep,includedescriptorclasses class com.pitaka.app.**$$serializer { *; }
-keepclassmembers class com.pitaka.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.pitaka.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class com.pitaka.app.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

# WorkManager CoroutineWorker subclasses (instantiated via reflection)
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Room Database generated implementation and entities
-keep class com.pitaka.app.data.local.PitakaDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.pitaka.app.** { *; }
-keep @androidx.room.Dao interface com.pitaka.app.** { *; }

# Android manifest components (Application, Activity, BroadcastReceivers)
-keep class com.pitaka.app.PitakaApplication { *; }
-keep class com.pitaka.app.MainActivity { *; }
-keep class com.pitaka.app.ui.widget.PitakaQuickWidgetProvider { *; }
-keep class com.pitaka.app.data.update.ApkInstallResultReceiver { *; }
