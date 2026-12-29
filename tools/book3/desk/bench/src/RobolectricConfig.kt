package org.robolectric.annotation

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
public annotation class Config(val sdk: IntArray = [], val qualifiers: String = "") {
    public companion object { public const val NEWEST_SDK: Int = -4 }
}

@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
public annotation class GraphicsMode(val value: Mode) {
    public enum class Mode { LEGACY, NATIVE }
}
