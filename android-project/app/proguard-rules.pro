# Keep Kotlin metadata and Compose classes
-keepattributes *Annotation*
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# Keep DataStore protobuf / preferences helpers
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# Preserve line numbers for accurate crash traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
