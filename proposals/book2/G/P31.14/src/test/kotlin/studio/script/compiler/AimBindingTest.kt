package studio.script.compiler

import org.junit.Assert.*
import org.junit.Test
import studio.script.compiler.bind.AimBinding as B
import studio.script.compiler.bind.DeliveryOrder

internal class AimBindingTest {
    private val primary = B.Card(0, "one", B.Kind.MESSAGE, "anchor")
    private val mail = B.Card(1, "one", B.Kind.EVENT, "card")
    private val aim = B.Aim(B.Kind.EVENT, "card")
    private val graph = listOf(listOf(1), listOf(2), listOf(1, 3), listOf(4), emptyList())

    private fun bind(
        cards: List<B.Card> = listOf(mail),
        request: B.Aim? = aim,
        paths: List<List<Int>> = graph,
        default: B.Card = primary,
    ) = B.bind(requireNotNull(DeliveryOrder.build(0, paths)), 3, default, cards, request)

    @Test fun pinFollowsEitherSwipeAndNoOtherCard() {
        val bound = bind() as B.Bound
        val swipe = mail.copy()
        assertSame(swipe, bound.destination(swipe))
        assertSame(primary, bound.destination(primary))
        assertNull(bound.destination(mail.copy(pc = 2)))
        assertNull(bound.destination(mail.copy(thread = "two")))
    }

    @Test fun defaultRemainsWithoutAnAim() {
        val bound = bind(request = null) as B.Bound
        assertSame(primary, bound.destination(primary))
        assertNull(bound.destination(mail))
    }

    @Test fun messageAndEventNamespacesAreSeparate() {
        val message = mail.copy(kind = B.Kind.MESSAGE, pc = 2)
        val bound = bind(listOf(mail, message), aim.copy(kind = B.Kind.MESSAGE)) as B.Bound
        assertSame(message, bound.destination(message))
        assertNull(bound.destination(mail))
        assertSame(primary, bound.destination(primary))
    }

    @Test fun differentThreadIsDiagnosed() {
        assertEquals(B.Invalid("BIND_AIM_OTHER_THREAD"), bind(listOf(mail.copy(thread = "two"))))
    }

    @Test fun optionalFutureAndSameInstructionFail() {
        val error = B.Invalid("BIND_AIM_ORDER")
        assertEquals(error, bind(paths = listOf(listOf(1, 2)) + graph.drop(1)))
        for (pc in 3..5) assertEquals(error, bind(listOf(mail.copy(pc = pc))))
        assertEquals(B.Invalid("BIND_AIM_DEFAULT"), bind(default = primary.copy(pc = 4)))
    }

    @Test fun missingAndAmbiguousCardsAreRejected() {
        assertEquals(B.Invalid("BIND_AIM_MISSING"), bind(emptyList()))
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(listOf(mail, mail.copy(pc = 2))))
        assertEquals(B.Invalid("BIND_AIM_AMBIGUOUS"), bind(listOf(mail.copy(pc = 0))))
    }
}
