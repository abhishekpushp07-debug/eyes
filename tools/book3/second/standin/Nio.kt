@file:Suppress("unused", "UNUSED_PARAMETER")

package java.nio

class ByteOrder private constructor() {
    companion object {
        val LITTLE_ENDIAN: ByteOrder get() = standIn()
    }
}

class ByteBuffer private constructor() {
    val int: Int get() = standIn()

    fun order(order: ByteOrder): ByteBuffer = standIn()

    fun put(bytes: ByteArray): ByteBuffer = standIn()

    fun put(index: Int, value: Byte): ByteBuffer = standIn()

    fun putInt(value: Int): ByteBuffer = standIn()

    fun putLong(index: Int, value: Long): ByteBuffer = standIn()

    fun array(): ByteArray = standIn()

    companion object {
        fun allocate(size: Int): ByteBuffer = standIn()

        fun wrap(bytes: ByteArray, offset: Int, length: Int): ByteBuffer = standIn()
    }
}
