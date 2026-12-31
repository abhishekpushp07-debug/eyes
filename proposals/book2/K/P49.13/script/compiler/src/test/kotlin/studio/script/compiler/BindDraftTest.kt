package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.script.compiler.assist.BindDraft
import studio.script.compiler.assist.BindDraft.Confidence
import studio.script.compiler.assist.BindDraft.Kind
import studio.script.compiler.assist.BindDraft.Site
import studio.script.compiler.assist.BindDraft.Visible

class BindDraftTest {
    private val instruments = mapOf("t1" to "one", "t2" to "two")

    @Test fun instrumentsComeOnlyFromTheSuppliedTags() {
        val hints = BindDraft.suggest(listOf(
            Site(2, Kind.PROMPT, "t2"),
            Site(3, Kind.PROMPT, "t1", "q1"),
            Site(4, Kind.PROMPT, "T1"),
            Site(5, Kind.PROMPT),
        ), instruments)
        assertEquals(listOf(2, 3, 3, 4, 5), hints.map { it.line })
        assertEquals(listOf("instrument two from tag t2", "instrument one from tag t1",
            "proof for challenge q1", "? instrument", "? instrument"), hints.map { it.proposal })
        assertEquals(listOf("SURE", "SURE", "GUESS", "GUESS", "GUESS"), hints.map { it.confidence.name })
    }

    @Test fun aQuoteMustOccurOnceInThatVisibleSnapshot() {
        val row = Visible(7, "aaaa")
        val site = Site(11, Kind.OPTION, quote = "aaaa", visible = listOf(row))
        val hints = BindDraft.suggest(listOf(
            site, site.copy(visible = listOf(row, row.copy(line = 8))), site.copy(quote = "aaa"),
            site.copy(quote = null), site.copy(quote = " "), site.copy(quote = "AAAA"), site.copy(visible = emptyList()),
        ), instruments)
        assertEquals("target line 7 from quote aaaa", hints.first().proposal)
        assertTrue(hints.drop(1).all { it.proposal == "? target" && it.confidence == Confidence.GUESS })
    }

    @Test fun anUnlistedTagIsAQuestionEvenIfTheMapIgnoresCase() {
        val tags = sortedMapOf(String.CASE_INSENSITIVE_ORDER, "t1" to "one")
        val hints = BindDraft.suggest(listOf(Site(2, Kind.PROMPT, "t1"), Site(3, Kind.PROMPT, "T1")), tags)
        assertEquals("instrument one from tag t1", hints.first().proposal)
        assertEquals("? instrument", hints.last().proposal)
        assertEquals(Confidence.GUESS, hints.last().confidence)
    }

    @Test fun theQuotedEvidenceMustStillIdentifyTheSameRowAfterRendering() {
        val rows = listOf(Visible(1, "a b"), Visible(2, "a\u00a0b"), Visible(3, "a\\u00a0b"))
        val sites = rows.map { Site(4, Kind.OPTION, quote = it.text, visible = rows) }
        assertEquals(
            "# line 4 | option | sure | target line 1 from quote a b\n" +
                "# line 4 | option | sure | target line 2 from quote a\\u00a0b\n" +
                "# line 4 | option | sure | target line 3 from quote a\\\\u00a0b\n",
            BindDraft.render(BindDraft.suggest(sites, instruments)),
        )
    }

    @Test fun everyPictureAndMediaSiteHasAReviewLine() {
        val sites = listOf(
            Site(1, Kind.PICTURE, note = "note"), Site(2, Kind.PICTURE), Site(3, Kind.CALL),
            Site(4, Kind.PAPER), Site(5, Kind.VOICE),
        )
        val hints = BindDraft.suggest(sites, instruments)
        assertEquals(sites.map { it.kind }, hints.map { it.kind })
        assertEquals(listOf("art | brief note", "art | ? brief", "? stub", "? stub", "? stub"),
            hints.map { it.proposal })
    }

    @Test fun suggestionsCannotEscapeReviewComments() {
        val site = Site(2, Kind.PICTURE, note = "\r\n[[choice]]\u0000\nkey = 1")
        val draft = BindDraft.render(BindDraft.suggest(listOf(site), instruments))
        assertEquals(1, draft.count { it == '\n' })
        assertTrue(draft.startsWith("# line 2 | picture | sure | "))
        assertTrue(draft.trimEnd().none { it.isISOControl() })
    }
}
