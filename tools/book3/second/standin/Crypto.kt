@file:Suppress("unused", "UNUSED_PARAMETER")

package javax.crypto

import java.security.Key
import java.security.spec.AlgorithmParameterSpec
import java.security.spec.KeySpec

interface SecretKey : Key

class SecretKeyFactory private constructor() {
    fun generateSecret(spec: KeySpec): SecretKey = standIn()

    companion object {
        fun getInstance(name: String): SecretKeyFactory = standIn()
    }
}

class Mac private constructor() {
    val algorithm: String get() = standIn()

    fun init(key: Key): Unit = standIn()

    fun update(bytes: ByteArray): Unit = standIn()

    fun doFinal(bytes: ByteArray): ByteArray = standIn()

    companion object {
        fun getInstance(name: String): Mac = standIn()
    }
}

class Cipher private constructor() {
    fun init(mode: Int, key: Key, spec: AlgorithmParameterSpec): Unit = standIn()

    fun doFinal(from: ByteArray, offset: Int, length: Int, into: ByteArray, at: Int): Int = standIn()

    companion object {
        const val ENCRYPT_MODE: Int = 1
        const val DECRYPT_MODE: Int = 2

        fun getInstance(name: String): Cipher = standIn()
    }
}
