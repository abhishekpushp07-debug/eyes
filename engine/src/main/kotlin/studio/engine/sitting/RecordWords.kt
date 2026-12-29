package studio.engine.sitting

import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.Lexicons

/** The clerk's own words. They say what was done and never what it was worth. A title may replace every one. */
internal object RecordWords {
    const val PAPER = "p70.record.paper"
    const val PASSAGE = "p70.record.passage"
    const val PUT = "p70.record.put"
    const val OBJECTION = "p70.record.objection"
    const val PASSED = "p70.record.passed"
    const val SILENCE = "p70.record.silence"
    const val HOURS_OVER = "p70.record.hours"

    val defaults: Map<String, String> =
        mapOf(
            PAPER to "A paper",
            PASSAGE to "{paper}, “{passage}”",
            PUT to "{papers} · put to “{line}”",
            OBJECTION to "Objection",
            PASSED to "No objection",
            SILENCE to "No answer",
            HOURS_OVER to "The hours allowed are over.",
        )
}

internal fun SessionState.words(): Lexicon =
    Lexicon(Lexicons.defaults.snapshot() + RecordWords.defaults + view.raw.lexicon)
