@file:Suppress("unused", "UNUSED_PARAMETER")

package javax.crypto.spec

import java.security.spec.AlgorithmParameterSpec
import java.security.spec.KeySpec
import javax.crypto.SecretKey

class PBEKeySpec(password: CharArray, salt: ByteArray, rounds: Int, bits: Int) : KeySpec

class SecretKeySpec(override val encoded: ByteArray, algorithm: String) : SecretKey

class GCMParameterSpec(bits: Int, nonce: ByteArray) : AlgorithmParameterSpec
