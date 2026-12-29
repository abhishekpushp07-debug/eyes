@file:Suppress("unused", "UNUSED_PARAMETER")

package java.io

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

abstract class InputStream : AutoCloseable {
    open fun read(bytes: ByteArray): Int = standIn()

    override fun close() = standIn()
}

open class ByteArrayInputStream(bytes: ByteArray, offset: Int, length: Int) : InputStream()

abstract class OutputStream : AutoCloseable {
    open fun write(byte: Int): Unit = standIn()

    open fun write(bytes: ByteArray): Unit = standIn()

    open fun write(bytes: ByteArray, offset: Int, length: Int): Unit = standIn()

    override fun close(): Unit = standIn()
}

open class ByteArrayOutputStream(size: Int = 0) : OutputStream() {
    fun size(): Int = standIn()

    fun toByteArray(): ByteArray = standIn()
}
