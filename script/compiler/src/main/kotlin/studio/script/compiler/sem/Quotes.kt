package studio.script.compiler.sem

private const val DOUBLE = "\"“”„‟"
private const val PAIR = 2
private const val ONE = 1

/** Letter for letter the same, with straight double quotes. A keyboard bends them as it likes, and they mean the same. */
internal fun String.straight(): String = String(CharArray(length) { if (this[it] in DOUBLE) '"' else this[it] })

/** What stands between the double quotes at both ends, or null. */
internal fun String.unquoted(): String? =
    takeIf { it.length >= PAIR && it.first() in DOUBLE && it.last() in DOUBLE }?.drop(ONE)?.dropLast(ONE)
