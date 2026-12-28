# JNI looks up these classes, fields and method names directly.
-keep class com.rajatxo.coral.mpegh.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
