package androidx.compose.ui.graphics

import android.graphics.Bitmap

fun Bitmap.asImageBitmap(): ImageBitmap = image.toComposeImageBitmap()

fun ImageBitmap.asAndroidBitmap(): Bitmap = Bitmap(toAwtImage())
