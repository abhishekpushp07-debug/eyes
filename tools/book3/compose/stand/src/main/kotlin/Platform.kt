@file:Suppress("PackageDirectoryMismatch", "unused")

package androidx.compose.ui.platform

import android.content.Context
import android.view.View
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

private val context = Context()

val LocalContext: ProvidableCompositionLocal<Context> = staticCompositionLocalOf { context }
val LocalView: ProvidableCompositionLocal<View> = staticCompositionLocalOf { View(context) }
