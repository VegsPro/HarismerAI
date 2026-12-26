-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keep class com.harismer.ai.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
