# JNI resolves classes and methods by name. Preserve the handles and native entry points.
-keepclasseswithmembernames,includedescriptorclasses class com.google.android.filament.** {
    native <methods>;
}
# JNI looks up the history class by name. The AAR already preserves its annotated fields.
-keepnames class com.google.android.filament.Renderer$FrameInfo
