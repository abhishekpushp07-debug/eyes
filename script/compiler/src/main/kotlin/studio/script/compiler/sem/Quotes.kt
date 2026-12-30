package studio.script.compiler.sem

/** The double quotes of every keyboard and writing tool. */
internal const val DOUBLE = "\"“”„‟"

/** What ends a sentence, in Hindi too. */
internal const val STOPS = ".!?…।"
private const val PAIR = 2
private const val ONE = 1

/** Letter for letter the same, with straight double quotes. A keyboard bends them as it likes, and they mean the same. */
internal fun String.straight(): String = String(CharArray(length) { if (this[it] in DOUBLE) '"' else this[it] })

/** The same with the space of the keyboard in place of any other one, which copied text brings and nobody sees. */
internal fun String.plain(): String = replace(space, " ")

/** [plain] in what is told. What stands between double quotes is said, and stays to the last space. */
internal fun String.plainAroundSpeech(): String =
    replace(speech) { if (it.value.first() in DOUBLE) it.value else it.value.plain() }

private val speech = Regex("[$DOUBLE][^$DOUBLE]*[$DOUBLE]?|[^$DOUBLE]+")
private val space = Regex("\\p{Z}")

/** What stands between the double quotes at both ends, or null. */
internal fun String.unquoted(): String? =
    takeIf { it.length >= PAIR && it.first() in DOUBLE && it.last() in DOUBLE }?.drop(ONE)?.dropLast(ONE)
