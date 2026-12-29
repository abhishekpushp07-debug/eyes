package studio.script.compiler

import studio.script.compiler.bind.CallChoiceBinding.Invalid
import studio.script.compiler.bind.CallChoiceBinding.Next
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.bind.CallChoiceBinding.Path
import studio.script.compiler.bind.CallChoiceBinding.Ring
import studio.script.compiler.bind.CallChoiceBinding.Unbound
import studio.script.compiler.bind.CallChoiceBinding.bind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class CallChoiceBindingTest {
    private val message = Option("  OK · ✓  ", listOf("message"), say = "  OK · ✓  ")
    private val ringout = Option("B", listOf("ringout"))
    private val decline = Option("C", listOf("decline"))
    private val answer = Option("D", listOf("answer"))
    private val options = listOf(message, ringout)

    @Test
    fun derivesTimeoutWithoutChangingTheChoice() {
        val ring = assertIs<Ring>(bind("call", "c1", options, 18))
        assertEquals("call.incoming", ring.presentation)
        assertEquals(Ring("c1", 18, null, null, 0, 1), ring)
        assertEquals(Ring("c1", 18, null, null, 1, 0), bind("call", "c1", options.reversed(), 18))
        assertEquals(false, ringout.onTimeout)
        assertEquals(Unbound, bind(null, null, options))
        assertEquals(Unbound, bind("reply", null, options))
        assertEquals(Invalid("BIND_CALL_FROM"), bind("call", " ", options, 18))
    }

    @Test
    fun messageRequiresExactEffectiveSay() {
        for (say in listOf(null, "", message.label.trim(), "Other")) {
            assertEquals(
                Invalid("BIND_CALL_ROLE_MESSAGE", 0),
                bind("call", "c1", listOf(message.copy(say = say), ringout), 18),
            )
        }
    }

    @Test
    fun eachOptionHasExactlyOneKnownUniqueRole() {
        for (roles in listOf(emptyList(), listOf("decline", "answer"), listOf("reject"))) {
            assertEquals(Invalid("BIND_CALL_ROLE", 0), bind("call", "c1", listOf(decline.copy(roles = roles))))
        }
        assertEquals(Invalid("BIND_CALL_ROLE_TWICE", 1), bind("call", "c1", listOf(decline, decline.copy(label = "E"))))
    }

    @Test
    fun ringoutRequiresTimeAndOwnsTimeout() {
        assertEquals(Invalid("BIND_CALL_TIME", 1), bind("call", "c1", options))
        assertEquals(Invalid("BIND_CALL_TIME"), bind("call", "c1", options, 0))
        assertEquals(Invalid("BIND_CALL_TIMEOUT", 2), bind("call", "c1", options + decline.copy(onTimeout = true), 18))
        assertEquals(Ring("c1", null, null, 0, 1, null), bind("call", "c1", listOf(decline, message)))
    }

    @Test
    fun waitMustFitWholeCyclesAndHaveATimeoutTarget() {
        for (seconds in listOf(Int.MIN_VALUE, -1, 3, 5, 7, 17, 19, 21, Int.MAX_VALUE)) {
            assertEquals(Invalid("BIND_CALL_TIME"), bind("call", "c1", options, seconds))
        }
        assertEquals(Invalid("BIND_CALL_TIMEOUT"), bind("call", "c1", listOf(message, decline), 9))
        assertEquals(null, assertIs<Ring>(bind("call", "c1", listOf(message, decline))).durationMs)
        assertEquals(Unbound, bind(null, null, options, 7))
    }

    @Test
    fun answerNeedsMatchingContinuationOnEveryPath() {
        val context = Path(Next.CallContext, "c1")
        val end = Path(Next.CallEnded, "c1")
        fun withPaths(vararg paths: Path) =
            bind("call", "c1", options + decline + answer.copy(paths = paths.toList()), 18)
        val expected = Invalid("BIND_CALL_ROLE_ANSWER", 3)
        assertEquals(expected, withPaths())
        assertEquals(expected, withPaths(context, Path(Next.Other, null)))
        assertEquals(expected, withPaths(end.copy(contact = "c2")))
        assertEquals(Ring("c1", 18, 3, 2, 0, 1), withPaths(context, end))
    }
}
