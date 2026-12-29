package studio.engine.sitting

import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.Lexicons

/** The clerk's own words. They say what was done and never what it was worth. A title may replace every one. */
internal object RecordWords {
    const val HOURS_OVER = "p70.record.hours"

    val defaults: Map<String, String> =
        mapOf(
            HOURS_OVER to "The hours allowed are over.",
        )
}

internal fun SessionState.words(): Lexicon =
    Lexicon(Lexicons.defaults.snapshot() + RecordWords.defaults + view.raw.lexicon)
