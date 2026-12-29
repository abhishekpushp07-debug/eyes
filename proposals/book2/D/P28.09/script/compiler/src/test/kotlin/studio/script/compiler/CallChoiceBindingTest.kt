package studio.script.compiler

import studio.script.compiler.bind.CallChoiceBinding.Invalid
import studio.script.compiler.bind.CallChoiceBinding.Node
import studio.script.compiler.bind.CallChoiceBinding.Option
import studio.script.compiler.resolve.CallResolver.Context
import studio.script.compiler.resolve.CallResolver.End
import studio.script.compiler.resolve.CallResolver.Scene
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
        val context = Node(Context("c1", true))
        val end = Node(End("c1", 3))
        fun withPaths(vararg paths: Node): Any {
            val branch = Node(null, paths.indices.map { it + 1 })
            return bind("call", "c1", options + decline + answer.copy(target = 0), 18, listOf(branch) + paths)
        }
        val expected = Invalid("BIND_CALL_ROLE_ANSWER", 3)
        assertEquals(expected, withPaths())
        assertEquals(expected, withPaths(context, Node(Scene)))
        assertEquals(expected, withPaths(Node(End("c2", 3))))
        assertEquals(expected, withPaths(context, Node(Context("c1", false))))
        assertEquals(Ring("c1", 18, 3, 2, 0, 1), withPaths(context, end))
    }

    @Test
    fun rejectsCyclesAndBrokenEdgesButAcceptsSharedSuffixes() {
        fun checkGraph(vararg nodes: Node) =
            bind("call", "c1", listOf(answer.copy(target = 0)), graph = nodes.toList())
        val invalid = Invalid("BIND_CALL_ROLE_ANSWER", 0)
        val branch = Node(null, listOf(1, 2))
        val end = Node(End("c1", 2))
        assertEquals(invalid, checkGraph(branch, end))
        assertEquals(invalid, checkGraph(branch, end, Node(null, listOf(0))))
        assertEquals(invalid, checkGraph(branch, end, Node(null, listOf(-1))))
        assertEquals(invalid, checkGraph(branch, end, Node(null)))
        assertEquals(invalid, bind("call", "c1", listOf(answer)))
        val jump = Node(null, listOf(3))
        assertEquals(Ring("c1", null, 0, null, null, null), checkGraph(branch, jump, jump, end, Node(Scene)))
    }

    @Test
    fun deepDiamondDoesNotEnumeratePathsOrUseTheCallStack() {
        val graph = List(10000) { Node(null, listOf(it + 1, it + 1)) } + Node(Context("c1", true))
        assertIs<Ring>(bind("call", "c1", listOf(answer.copy(target = 0)), graph = graph))
    }
}
