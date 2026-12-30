@file:Suppress("unused")

package kotlin.io

import java.io.InputStream

const val DEFAULT_BUFFER_SIZE: Int = 8 * 1024

fun ByteArray.inputStream(): InputStream = standIn()
