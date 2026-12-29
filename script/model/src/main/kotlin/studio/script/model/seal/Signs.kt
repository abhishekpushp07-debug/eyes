package studio.script.model.seal

/**
 * The thirty-two signs in which a person reads and types a mark or an invitation. I, L, O and U are missing because
 * they are misread; I and L are taken for 1 and O for 0, so a slip that everybody makes costs nothing.
 */
internal object Signs {
    private const val ALL = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val MASK = 0x1f

    fun valueOf(sign: Char): Int = ALL.indexOf(sign)

    /** Only what stands between the signs is dropped. Any other character stays and is refused by the caller. */
    fun clean(raw: String): String =
        buildString {
            for (char in raw) {
                when (val sign = char.uppercaseChar()) {
                    ' ', '-', '\u2010', '\u2011', '\u2013', '\u00a0' -> Unit
                    'O' -> append('0')
                    'I', 'L' -> append('1')
                    else -> append(sign)
                }
            }
        }

    fun known(text: String): Boolean = text.all { it in ALL }

    /** The low five bits of each byte are one sign, so [random] must hold at least [length] bytes. */
    fun write(
        random: ByteArray,
        length: Int,
    ): String {
        require(random.size >= length)
        return String(CharArray(length) { ALL[random[it].toInt() and MASK] })
    }

    fun grouped(text: String): String = text.chunked(GROUP).joinToString("-")

    /**
     * One more sign for [text]: the remainder of a polynomial over the field of thirty-two elements. Every place has
     * another weight, so one wrong sign, or any two that changed places, always give another result.
     */
    fun check(text: String): Char {
        val sum = text.fold(EMPTY) { sum, sign -> next(sum) xor valueOf(sign) }
        return ALL[next(sum)]
    }

    private fun next(sum: Int): Int = (sum shl STEP).let { if (it > MASK) it xor FIELD else it }

    private const val GROUP = 4
    private const val EMPTY = 0
    private const val STEP = 1
    private const val FIELD = 0x25
}
