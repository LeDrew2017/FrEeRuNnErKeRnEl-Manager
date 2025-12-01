-keep class com.freerunner.kernelmanager.KernelManagerApp { *; }

-keep class com.freerunner.kernelmanager.models.** { *; }

-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

-keepclasseswithmembernames class * {
    native <methods>;
}

-keepclassmembers class * extends androidx.fragment.app.Fragment {
    public <init>(...);
}

-keep class com.topjohnwu.superuser.** { *; }
-keepclassmembers class * extends com.topjohnwu.superuser.** { *; }

-keep class com.github.mikephil.charting.** { *; }

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
}

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Fix for Gson crashing on Save Profile
-keepattributes Signature
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Protect your Profile models so Gson can read/write them
-keep class com.freerunner.kernelmanager.models.** { *; }
-keep class com.freerunner.kernelmanager.models.profile.** { *; }
