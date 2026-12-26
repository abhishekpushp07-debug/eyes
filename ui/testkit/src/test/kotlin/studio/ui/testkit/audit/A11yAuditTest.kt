package studio.ui.testkit.audit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class A11yAuditTest {
    private val ink = TextInk(BLACK, WHITE, false)
    private val good =
        AuditNode("a", Bounds(START, START, END, END), ContentSemantics("Open", true, ImageRole.None), ink, false)

    @Test
    fun touchingEdgesAreAllowedAndMissingVariantsFail() {
        val next = good.copy(tag = "b", bounds = Bounds(END, START, OUTER, END))
        val screen = AuditScreen("lock", true, SCALE, listOf(good, next))
        assertTrue(A11yAudit.inspect(listOf(screen), emptySet()).issues.isEmpty())
        assertEquals(MISSING, A11yAudit.inspect(listOf(screen), setOf("lock")).issues.size)
        assertFalse(ink.copy(foreground = GRAY).sufficient())
        assertTrue(ink.copy(foreground = GRAY, largeText = true).sufficient())
    }

    @Test
    fun problemsIdentifyNodesWithoutLoggingVisibleContent() {
        val bad =
            AuditNode(
                "b",
                Bounds(START, START, SHORT, END),
                ContentSemantics(null, true, ImageRole.Content),
                ink.copy(background = BLACK),
                true,
            )
        val screen = AuditScreen("sheet", false, SCALE, listOf(good, bad))
        val result = A11yAudit.inspect(listOf(screen), emptySet())
        assertEquals(ISSUES, result.issues.size)
        assertTrue(result.issues.none { "Open" in it })
        assertTrue(A11yAudit.inspect(emptyList(), emptySet()).issues.isNotEmpty())
    }

    @Test
    fun overflowStillFailsWhenNoLineSurvivesClipping() {
        val empty = ContentSemantics(null, false, ImageRole.None)
        val hidden = good.copy(tag = "text", content = empty, text = null, clipped = true)
        val screen = AuditScreen("decision", false, SCALE, listOf(good, hidden))
        val issues = A11yAudit.inspect(listOf(screen), emptySet()).issues
        assertEquals(listOf("decision dark=false scale=$SCALE text clipped"), issues)
        val clear = screen.copy(nodes = listOf(good, hidden.copy(clipped = false)))
        assertTrue(A11yAudit.inspect(listOf(clear), emptySet()).issues.isEmpty())
    }

    private companion object {
        const val START = 0f
        const val END = 48f
        const val OUTER = 96f
        const val SHORT = 47f
        const val BLACK = 0
        const val WHITE = 0xffffff
        const val GRAY = 0x777777
        const val SCALE = 1.3f
        const val MISSING = 3
        const val ISSUES = 6
    }
}
