package studio.apps.evidence

import studio.apps.evidence.detail.PinDestination
import studio.apps.evidence.detail.UseFromDetail
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

internal class UseFromDetailTest {
    @Test
    fun exposedChoicesCannotBeReplacedWithAnIneligibleDestination() {
        val hidden = PinDestination("thread", "text", false)
        val open = mutableListOf(PinDestination("chat", "proof", true), PinDestination("log", "tool", true))
        val detail = UseFromDetail("pin", open)
        open.clear()
        assertFailsWith<UnsupportedOperationException> { (detail.choices as MutableList)[FIRST] = hidden }
        val events = mutableListOf<String>()
        detail.choose(hidden.interaction, events::add) { _, _ -> error("ineligible") }
        detail.choose("proof", events::add) { _, key -> events.add(key) }
        assertEquals(listOf("chat", "pin"), events)
    }

    @Test
    fun onlyEligibleDestinationsAppearAndRoutingPrecedesAttachment() {
        val hidden = PinDestination("thread", "text", false)
        assertTrue(UseFromDetail("pin", listOf(hidden)).choices.isEmpty())
        val chat = PinDestination("chat", "proof", true)
        val log = PinDestination("log", "tool", true)
        val detail = UseFromDetail("pin", listOf(hidden, log, chat, chat))
        assertEquals(listOf(chat, log), detail.choices)
        val events = mutableListOf<String>()
        for (id in listOf("text", "proof", "tool")) {
            detail.choose(id, events::add) { target, key -> events += "$target $key" }
        }
        assertEquals(listOf("chat", "proof pin"), events)
    }

    @Test
    fun retiringADestinationInvalidatesTheCapturedHandler() {
        val open = PinDestination("thread", "proof", true)
        val chooser = UseFromDetail("pin", listOf(open))
        val stale = { chooser.choose(open.interaction, { error("routed") }) { _, _ -> error("attached") } }
        chooser.retire()
        stale()
    }

    private companion object {
        const val FIRST = 0
    }
}
