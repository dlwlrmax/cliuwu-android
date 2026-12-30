# Add project specific ProGuard rules here.

# libmpv accesses Java fields/methods and callbacks through JNI names.
-keep class is.xyz.mpv.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
