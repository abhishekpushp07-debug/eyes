@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.compose.foundation.lazy.layout

/** Newer than the desktop version used here. It only prepares rows ahead of a fling. */
class LazyLayoutCacheWindow(val aheadFraction: Float, val behindFraction: Float)
