@file:Suppress("PackageDirectoryMismatch")

package androidx.compose.ui.graphics

import android.graphics.Bitmap

fun ImageBitmap.asAndroidBitmap(): Bitmap = Bitmap(this, 0, 0)
