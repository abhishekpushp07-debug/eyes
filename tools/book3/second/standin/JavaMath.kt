@file:Suppress("unused", "UNUSED_PARAMETER")

package java.math

class BigDecimal private constructor() {
    fun stripTrailingZeros(): BigDecimal = standIn()

    fun signum(): Int = standIn()

    fun toPlainString(): String = standIn()
}

class BigInteger private constructor() {
    operator fun plus(other: BigInteger): BigInteger = standIn()

    operator fun minus(other: BigInteger): BigInteger = standIn()

    operator fun times(other: BigInteger): BigInteger = standIn()

    fun mod(other: BigInteger): BigInteger = standIn()

    companion object {
        val ZERO: BigInteger get() = standIn()
    }
}
