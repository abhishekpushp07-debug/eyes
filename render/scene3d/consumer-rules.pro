# JNI resolves classes and methods by name. Preserve the handles and native entry points.
-keepclasseswithmembernames,includedescriptorclasses class com.google.android.filament.** {
    native <methods>;
}
