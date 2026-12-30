package studio.surfaces.timeline

/** Where threads and words stand, in dp. [rail] holds the times and grows with the reader's font. */
internal data class NightColumns(
    val width: Double,
    val rail: Double,
    val count: Int,
) {
    val each: Double get() = (width - rail - EDGE) / maxOf(count, ALONE)
    val wordsWidth: Double get() = each - THREAD - WORDS - EDGE

    fun thread(column: Int): Double = rail + each * column + THREAD

    fun words(column: Int): Double = thread(column) + WORDS

    /** The column under a finger, or null over the rail. */
    fun column(x: Double): Int? = if (x < rail) null else ((x - rail) / each).toInt().coerceAtMost(count.dec())

    companion object {
        /**
         * Three stand side by side on a phone of 360 dp, more where there is more room. Who reads large letters gets
         * fewer threads with words he can read, and the other names stay one touch away.
         */
        fun fitting(
            width: Double,
            rail: Double,
            lanes: Int,
            letters: Double,
        ): NightColumns {
            val narrowest = NARROWEST * (FULL + (letters - FULL).coerceAtLeast(NONE) * HALF)
            return NightColumns(
                width,
                rail,
                ((width - rail - EDGE) / narrowest).toInt().coerceIn(ALONE, maxOf(lanes, ALONE)),
            )
        }
    }
}

private const val ALONE = 1
private const val NONE = 0.0
private const val HALF = 0.5
private const val THREAD = 10.0
private const val WORDS = 16.0
private const val EDGE = 4.0
private const val NARROWEST = 96.0
