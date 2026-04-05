# ZenFlow ProGuard rules
-keep class com.zenflow.app.** { *; }
-keepclassmembers class com.zenflow.app.NativeBridge {
    native <methods>;
}
