@file:Suppress("unused", "UNUSED_PARAMETER")

package kotlin.text

import java.math.BigDecimal
import java.util.Locale

fun String.codePointAt(index: Int): Int = standIn()

fun String.codePointCount(from: Int, end: Int): Int = standIn()

fun String.toBigDecimal(): BigDecimal = standIn()

fun String.lowercase(locale: Locale): String = standIn()

fun StringBuilder.codePointBefore(index: Int): Int = standIn()

fun StringBuilder.appendCodePoint(point: Int): StringBuilder = standIn()
