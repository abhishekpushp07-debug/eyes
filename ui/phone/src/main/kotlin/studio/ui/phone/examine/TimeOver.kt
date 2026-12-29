package studio.ui.phone.examine

/**
 * When the minutes are spent, the page in the player's hand stays until he leaves it: nobody loses the line he is
 * reading. The moment he turns away, to another page or to the home screen, the phone is taken out of his hand.
 */
internal data class TimeOver(
    /** The page that was open when the time ran out. Null while there is time. */
    private val last: String? = null,
    val taken: Boolean = false,
) {
    /** [page] names what fills the screen; [home] has nothing to finish reading. */
    fun on(
        over: Boolean,
        page: String,
        home: Boolean,
    ): TimeOver =
        when {
            taken -> this
            !over -> TimeOver()
            home || (last != null && page != last) -> copy(taken = true)
            last == null -> copy(last = page)
            else -> this
        }
}
