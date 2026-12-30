@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.compose.ui.window

import android.view.Window

/** On the desk a dialog has no window of its own, so nobody is one. */
interface DialogWindowProvider {
    val window: Window
}
