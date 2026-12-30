@file:Suppress("unused", "UNUSED_PARAMETER")

package java.security

import java.security.spec.KeySpec

class MessageDigest private constructor() {
    fun digest(bytes: ByteArray): ByteArray = standIn()

    companion object {
        fun getInstance(name: String): MessageDigest = standIn()
    }
}

open class GeneralSecurityException : Exception()

interface Key {
    val encoded: ByteArray
}

interface PublicKey : Key

interface PrivateKey : Key

class KeyPair private constructor() {
    val public: PublicKey get() = standIn()
    val private: PrivateKey get() = standIn()
}

class KeyFactory private constructor() {
    fun generatePublic(spec: KeySpec): PublicKey = standIn()

    companion object {
        fun getInstance(name: String): KeyFactory = standIn()
    }
}

class Signature private constructor() {
    fun initSign(key: PrivateKey): Unit = standIn()

    fun initVerify(key: PublicKey): Unit = standIn()

    fun update(bytes: ByteArray): Unit = standIn()

    fun sign(): ByteArray = standIn()

    fun verify(signature: ByteArray): Boolean = standIn()

    companion object {
        fun getInstance(name: String): Signature = standIn()
    }
}
