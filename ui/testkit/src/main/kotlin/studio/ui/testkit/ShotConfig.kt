package studio.ui.testkit

private const val MIN_DP = 1
private const val STANDARD_FONT = 1f
private const val SMALL_WIDTH = 360
private const val SMALL_HEIGHT = 640
private const val SMALLEST_HEIGHT = 568
private const val TALL_WIDTH = 412
private const val TALL_HEIGHT = 915
private const val FOLD_WIDTH = 840
private const val FOLD_HEIGHT = 900

/** Dimensions are in dp. At mdpi a dp maps to one pixel in the golden. */
public data class ShotConfig(
    val widthDp: Int,
    val heightDp: Int,
    val dark: Boolean = false,
    val fontScale: Float = STANDARD_FONT,
) {
    init {
        require(widthDp >= MIN_DP && heightDp >= MIN_DP)
        require(fontScale in listOf(STANDARD_FONT, LARGE_FONT, ACCESSIBLE_FONT, LARGEST_FONT))
    }

    public companion object {
        public const val LARGE_FONT: Float = 1.3f
        public const val ACCESSIBLE_FONT: Float = 1.5f

        /** The largest letters that a phone offers. */
        public const val LARGEST_FONT: Float = 2f
        public val PhoneSmall: ShotConfig = ShotConfig(SMALL_WIDTH, SMALL_HEIGHT)

        /** The smallest glass of the promise. With the largest letters every page still has to work on it. */
        public val Smallest: ShotConfig = ShotConfig(SMALL_WIDTH, SMALLEST_HEIGHT, fontScale = LARGEST_FONT)
        public val PhoneTall: ShotConfig = ShotConfig(TALL_WIDTH, TALL_HEIGHT)
        public val FoldOpen: ShotConfig = ShotConfig(FOLD_WIDTH, FOLD_HEIGHT)
    }
}
