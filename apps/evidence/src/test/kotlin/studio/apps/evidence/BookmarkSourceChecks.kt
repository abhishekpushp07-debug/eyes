package studio.apps.evidence

import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.evidence.board.EvidenceBookmarks
import studio.apps.evidence.board.EvidenceReading
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.script.model.LexKeys
import studio.script.model.pack.TitlePack
import studio.ui.kit.components.Text
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal fun readingBookmarks(
    owner: TitleSession,
    title: TitlePack,
): EvidenceBookmarks {
    val views =
        EvidenceReading(
            document = { line ->
                assertEquals(FIRST_LINE, line.line.number)
                Text(line.excerpt)
            },
            notebook = { page ->
                assertNotNull(page.written)
                Text(page.text)
            },
        )
    return EvidenceBookmarks(owner, title.manifest, reading = views)
}

internal fun ComposeView.checkReading(
    words: Lexicon,
    expected: String,
) {
    val remove = boardAction(words.text(LexKeys.EVIDENCE_REMOVE))
    val source = boardAction(words.text(LexKeys.EVIDENCE_SOURCE))
    assertTrue(source())
    assertFalse(remove())
    settleShell()
    val labels = shellNodes().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }
    assertTrue(expected in labels)
    assertTrue(words.text(LexKeys.EVIDENCE_REMOVE) !in labels)
    assertTrue(words.text(LexKeys.EVIDENCE_SAVE) !in labels)
    (context as ComponentActivity).onBackPressedDispatcher.onBackPressed()
    settleShell()
}

private const val FIRST_LINE = 1
