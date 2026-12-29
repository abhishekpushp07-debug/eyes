@file:Suppress("unused", "UNUSED_PARAMETER")

package java.security

class MessageDigest private constructor() {
    fun digest(bytes: ByteArray): ByteArray = standIn()

    companion object {
        fun getInstance(name: String): MessageDigest = standIn()
    }
}
