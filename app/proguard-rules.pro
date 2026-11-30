# R8 minification & compression rules for Son Note
-keepattributes SourceFile,LineNumberTable,*Annotation*
-renamesourcefileattribute S
-repackageclasses 'o'
-allowaccessmodification

-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
