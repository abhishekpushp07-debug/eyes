package studio.engine.sitting

import studio.engine.session.SessionState
import studio.kernel.Lexicon
import studio.script.model.Words

/** The clerk's own words, in the language of the title. They say what was done and never what it was worth. */
internal object RecordWords {
    const val PAPER = "hearing.mark.paper"
    const val PASSAGE = "hearing.mark.passage"
    const val PUT = "hearing.mark.put"
    const val OBJECTION = "hearing.mark.objection"
    const val PASSED = "hearing.mark.passed"
    const val SILENCE = "hearing.mark.silence"
    const val HOURS_OVER = "hearing.mark.hours"

    val english: Lexicon by lazy { Words.of(null) }
}

/** A title may replace every one of them. */
internal fun SessionState.words(base: Lexicon = RecordWords.english): Lexicon =
    Lexicon.layered(base, Lexicon(view.raw.lexicon))
