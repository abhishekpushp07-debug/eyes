@file:Suppress("unused", "UNUSED_PARAMETER")

package kotlin.text

import java.math.BigDecimal
import java.nio.charset.Charset
import java.util.Locale

object Charsets {
    val US_ASCII: Charset get() = standIn()
}

fun String(chars: CharArray): String = standIn()

fun String(bytes: ByteArray, charset: Charset): String = standIn()

fun String(bytes: ByteArray, offset: Int, length: Int, charset: Charset): String = standIn()

fun String.codePointAt(index: Int): Int = standIn()

fun String.codePointCount(from: Int, end: Int): Int = standIn()

fun String.toBigDecimal(): BigDecimal = standIn()

fun String.lowercase(locale: Locale): String = standIn()

fun StringBuilder.codePointBefore(index: Int): Int = standIn()

fun StringBuilder.appendCodePoint(point: Int): StringBuilder = standIn()
