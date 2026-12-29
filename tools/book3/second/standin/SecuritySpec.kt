@file:Suppress("unused", "UNUSED_PARAMETER")

package java.security.spec

import java.math.BigInteger

interface KeySpec

interface AlgorithmParameterSpec

class X509EncodedKeySpec(bytes: ByteArray) : KeySpec

interface ECField

class ECFieldFp private constructor() : ECField {
    val p: BigInteger get() = standIn()
}

class EllipticCurve private constructor() {
    val field: ECField get() = standIn()
    val a: BigInteger get() = standIn()
    val b: BigInteger get() = standIn()
}

class ECParameterSpec private constructor() {
    val curve: EllipticCurve get() = standIn()
}

class ECPoint private constructor() {
    val affineX: BigInteger get() = standIn()
    val affineY: BigInteger get() = standIn()
}
