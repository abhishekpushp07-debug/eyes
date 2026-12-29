package check

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.ContactId
import studio.kernel.PlaceId
import studio.kernel.ThreadId
import studio.script.compiler.bind.DeliverBinding
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.HeardSpeech
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.PlaceDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.ui.phone.scene.PlaceBackdrop
import studio.ui.phone.scene.PlaceSceneLayer
import studio.ui.phone.scene.SpokenLine
import studio.ui.phone.scene.SpokenLine.Surface

class HeardLineTest {
    @Test fun foreignBeatBetweenMessagesUsesTheSameSpeechPartsAsInAPlace() {
        val me = ContactId("me")
        val local = ContactId("local")
        val guest = ContactId("guest")
        val direct = ThreadId("direct")
        val cast = Cast(
            listOf(Contact(me, "Self", kind = ContactKind.ME), Contact(local, "L"), Contact(guest, "Guest", listOf("G"))),
            listOf(ThreadDef(direct, ThreadKind.DIRECT, listOf(local))),
        )
        val source = "L: \"a\" · G: \"  b · c  \" aside · L: \"d\""
        val steps = checkNotNull(
            DeliverBinding.lower(source, emptyList(), me, { cast.resolve(it)?.id }, emptyMap()).getOrNull(),
        )
        val beats = Beats(TitleManifest(), cast)
        val parser = HeardSpeech(cast, beats)
        val thread = Context.InThread(direct)
        val reviewed = parser.review(steps, thread)
        assertEquals(listOf(2), reviewed.keys.toList())
        assertEquals(listOf(local, null, local), beats.split(source, thread).map { it.speaker })
        fun layout(beat: HeardSpeech.Decision?, surface: Surface): SpokenLine {
            val heard = beat as HeardSpeech.Heard
            return SpokenLine.heard(surface, heard.speaker, heard.text, heard.tail) { id ->
                cast.contacts.single { it.id == id }.name
            }
        }
        val card = layout(reviewed[2], Surface.NARRATION_CARD)
        assertEquals(Surface.NARRATION_CARD, card.surface)
        assertEquals(listOf("Guest", "  b · c  ", "aside"), card.parts.map { it.text })
        val layer = PlaceSceneLayer(PlaceBackdrop(PlaceDef(PlaceId("hall"), "Hall")))
        val visible = mutableListOf<SpokenLine>()
        val tap = layer.bind {
            visible += layout(parser.review(steps, Context.InScene)[2], Surface.SCENE)
        }
        assertTrue(visible.isEmpty())
        tap()
        tap()
        assertEquals(Surface.SCENE, visible.single().surface)
        assertEquals(card.parts, visible.single().parts)
    }
}
