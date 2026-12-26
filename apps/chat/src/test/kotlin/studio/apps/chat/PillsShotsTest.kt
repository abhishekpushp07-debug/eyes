package studio.apps.chat

import studio.apps.chat.timeline.PillContent
import studio.apps.chat.timeline.PillEvent
import studio.apps.chat.timeline.PillKind
import studio.apps.chat.timeline.PillRegistry
import studio.kernel.Lexicon
import kotlin.test.Test
import kotlin.test.assertEquals

class PillsShotsTest {
    @Test
    fun everyKindUsesItsOwnTemplateAndOptionalGlyph() {
        val lexicon = Lexicon(PillKind.entries.associate { "chat.event.${it.wire}" to "${it.name} {actor}" })
        val registry = PillRegistry.standard(lexicon, mapOf(PillKind.CALL to "phone"))
        for (kind in PillKind.entries) {
            val event = PillEvent(kind.wire, "", mapOf("actor" to "Visitor"))
            val formatted = registry.format(event)
            assertEquals("${kind.name} Visitor", formatted.text)
            assertEquals(if (kind == PillKind.CALL) "phone" else null, formatted.glyph)
        }
    }

    @Test
    fun extensionsAreLocalAndAnUnknownTypePreservesRawText() {
        val initial = PillRegistry.standard(Lexicon(emptyMap()))
        val event = PillEvent("future", "Plain {text}")
        val custom = initial.register(event.kind) { PillContent("Handled") }
        assertEquals(PillContent("Handled"), custom.format(event))
        assertEquals(PillContent(event.rawText, generic = true), initial.format(event))
    }
}
