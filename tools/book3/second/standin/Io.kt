@file:Suppress("unused", "UNUSED_PARAMETER")

package java.io

open class IOException(message: String? = null, cause: Throwable? = null) : Exception(message, cause)

abstract class InputStream : AutoCloseable {
    abstract fun read(): Int

    open fun read(into: ByteArray): Int = standIn()

    open fun read(into: ByteArray, offset: Int, length: Int): Int = standIn()

    open fun available(): Int = standIn()

    open fun skip(count: Long): Long = standIn()

    override fun close(): Unit = standIn()
}

open class ByteArrayInputStream(bytes: ByteArray, offset: Int, length: Int) : InputStream() {
    override fun read(): Int = standIn()
}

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
