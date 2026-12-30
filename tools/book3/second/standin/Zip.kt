@file:Suppress("unused", "UNUSED_PARAMETER")

package java.util.zip

import java.io.InputStream
import java.io.OutputStream

class DataFormatException : Exception()

class CRC32 {
    val value: Long get() = standIn()

    fun update(bytes: ByteArray): Unit = standIn()

    fun update(bytes: ByteArray, offset: Int, length: Int): Unit = standIn()
}

open class Deflater(level: Int, raw: Boolean) {
    fun setLevel(level: Int): Unit = standIn()
}

class Inflater(raw: Boolean) {
    val remaining: Int get() = standIn()

    fun setInput(bytes: ByteArray, offset: Int, length: Int): Unit = standIn()

    fun inflate(bytes: ByteArray): Int = standIn()

    fun inflate(bytes: ByteArray, offset: Int, length: Int): Int = standIn()

    fun finished(): Boolean = standIn()

    fun end(): Unit = standIn()
}

open class GZIPInputStream(source: InputStream) : InputStream() {
    override fun read(): Int = standIn()
}

open class GZIPOutputStream(target: OutputStream) : OutputStream() {
    protected val def: Deflater get() = standIn()
}
