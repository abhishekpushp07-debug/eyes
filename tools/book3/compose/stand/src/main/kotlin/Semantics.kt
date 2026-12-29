@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.compose.ui.semantics

/** Only Android has resource ids. */
var SemanticsPropertyReceiver.testTagsAsResourceId: Boolean
    get() = false
    set(_) = Unit
