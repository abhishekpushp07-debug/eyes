package studio.engine.search

/** One original field, even when two fields share the same context and sequence. */
public class RevealedDateField<C : Any> internal constructor(
    internal val location: Location<C>,
    public val text: String,
    public val keys: Set<DayKey>,
) {
    public val context: C get() = location.context
    public val seq: Long get() = location.seq

    // Match DateIndex suppression of a bare day already shown at this exact location.
    override fun equals(other: Any?): Boolean = other is RevealedDateField<*> && location == other.location
    override fun hashCode(): Int = location.hashCode()

    public enum class Source { MESSAGE, PIN, PAPER_LINE, INFO }

    public val source: Source = when (location.field) {
        SearchField.MESSAGE, SearchField.HISTORY, SearchField.CAPTION, SearchField.TRANSCRIPT,
        SearchField.PILL, SearchField.NARRATION -> Source.MESSAGE
        SearchField.PIN_TITLE, SearchField.PIN_DESCRIPTION -> Source.PIN
        SearchField.DOCUMENT_LINE, SearchField.FILE_NAME -> Source.PAPER_LINE
        SearchField.INFO_ROW -> Source.INFO
    }
}

/** Consume the same revealed stream once. SearchIndex.plus folds away date separators. */
internal fun <C : Any> SearchIndex.Companion.rebuildWithDates(
    revealed: Sequence<Pair<SearchEntry<C>, String>>,
    tokens: DateTokens,
): Pair<SearchIndex<C>, List<RevealedDateField<C>>> {
    val fields = mutableListOf<RevealedDateField<C>>()
    val index = rebuild(revealed.onEach { (entry, text) ->
        val keys = tokens.keys(text)
        if (keys.isNotEmpty()) fields.add(RevealedDateField(entry.location, text, keys))
    })
    return index to java.util.Collections.unmodifiableList(fields)
}
