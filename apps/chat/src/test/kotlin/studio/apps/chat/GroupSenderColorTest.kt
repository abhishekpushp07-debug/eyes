package studio.apps.chat

import androidx.compose.ui.graphics.luminance
import studio.apps.chat.live.SenderOrder
import studio.apps.chat.live.senderColor
import studio.apps.chat.timeline.readTick
import studio.engine.world.Item
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.SysEvent
import studio.ui.kit.tokens.ColorTokens
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroupSenderColorTest {
    @Test
    fun senderColorsRemainStableWhenRosterOrderChangesAndRespectBubbleContrast() {
        val members = List(MEMBERS) { ContactId("author-$it") }
        for (palette in listOf(ColorTokens.Light, ColorTokens.Dark)) {
            val colors = members.associateWith { palette.senderColor(it, null) }
            val changed = members.reversed().drop(REMOVED).associateWith { palette.senderColor(it, null) }
            assertEquals(colors - members.last(), changed)
            assertTrue(changed.values.distinct().size > REMOVED)
            val bubble = palette.bubbleIn.luminance() + OFFSET
            for (color in colors.values) {
                val ink = color.luminance() + OFFSET
                assertTrue(maxOf(ink, bubble) / minOf(ink, bubble) >= MIN_CONTRAST)
            }
            val override = palette.copy(accent = palette.bubbleIn, link = palette.bubbleIn)
            val weak = colors.entries.first { it.value == palette.accent || it.value == palette.link }
            assertEquals(palette.onBubbleIn, override.senderColor(weak.key, null))
        }
    }

    @Test
    fun firstSixSendersGetDistinctLegibleColorsInJoinOrder() {
        val people = List(SPEAKERS) { Contact(ContactId("person-$it"), "Person $it") }
        val me = Contact(ContactId("self"), "Me", kind = ContactKind.ME)
        val initial = listOf(me.id) + people.dropLast(REMOVED).map { it.id }
        val thread = ThreadDef(ThreadId("group"), "Room", ThreadKind.GROUP, "Room", AppId("chat"), initial)
        val slots = SenderOrder(Cast(people + me), thread)
        val member = people.last().name
        val join = Item.Pill(SPEAKERS, null, SysEvent("group.joined", mapOf("who" to member)))
        slots.include(listOf(join))
        val order = people.map { slots[it.id] }
        assertEquals(people.indices.toList(), order)
        for (palette in listOf(ColorTokens.Light, ColorTokens.Dark)) {
            val colors = people.map { palette.senderColor(it.id, null, slots[it.id]) }
            assertEquals(SPEAKERS, colors.distinct().size)
            for (color in colors) {
                val ink = color.luminance() + OFFSET
                val paper = palette.bubbleIn.luminance() + OFFSET
                assertTrue(maxOf(ink, paper) / minOf(ink, paper) >= MIN_CONTRAST)
            }
        }
        slots.include(emptyList())
        assertEquals(null, slots[people.last().id])
    }

    @Test
    fun readChecksAreBlueOnBothTheListAndTheOutgoingBubble() {
        for (palette in listOf(ColorTokens.Light, ColorTokens.Dark)) {
            for (surface in listOf(palette.surface0, palette.bubbleOut)) {
                val color = palette.readTick(surface)
                assertTrue(color.blue > color.green && color.blue > color.red)
                assertTrue(color.blue - palette.onSurfaceLow.blue > MIN_BLUE_DISTANCE)
                val ink = color.luminance() + OFFSET
                val paper = surface.luminance() + OFFSET
                assertTrue(maxOf(ink, paper) / minOf(ink, paper) >= MARK_CONTRAST)
            }
        }
    }

    private companion object {
        const val SPEAKERS = 6
        const val MARK_CONTRAST = 3f
        const val MIN_BLUE_DISTANCE = 0.15f
        const val MEMBERS = 12
        const val REMOVED = 1
        const val OFFSET = 0.05f
        const val MIN_CONTRAST = 4.5f
    }
}
