package studio.script.compiler

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import studio.kernel.ContactId
import studio.kernel.SourceRef
import studio.kernel.ThreadId
import studio.script.compiler.bind.DeliverBinding
import studio.script.compiler.bind.DeliverBinding.Step
import studio.script.compiler.resolve.Context
import studio.script.compiler.sem.Beats
import studio.script.compiler.sem.HeardSpeech
import studio.script.compiler.sem.HeardSpeech.Body
import studio.script.compiler.sem.HeardSpeech.Heard
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest

class HeardSpeechTest {
    private val me = ContactId("me")
    private val local = ContactId("local")
    private val guest = ContactId("guest")
    private val direct = ThreadId("direct")
    private val group = ThreadId("group")
    private val cast = Cast(
        listOf(Contact(me, "Self", kind = ContactKind.ME), Contact(local, "L"), Contact(guest, "Guest", listOf("G"))),
        listOf(ThreadDef(direct, ThreadKind.DIRECT, listOf(local)), ThreadDef(group, ThreadKind.GROUP, emptyList())),
    )
    private val beats = Beats(TitleManifest(), cast)
    private val speech = HeardSpeech(cast, beats)
    private val context = Context.InThread(direct)
    private fun steps(raw: String, vararg routes: DeliverBinding.Request) = DeliverBinding.lower(
        raw, routes.toList(), me, { cast.resolve(it)?.id }, mapOf(group to setOf(guest)),
    ).getOrNull()!!

    @Test fun quotedSeparatorAliasAndTail() {
        val text = "  A · é  "
        val input = steps("plain · G: \"$text\" as is · L: \"ok\" · Guest: \"\"")
        assertEquals(mapOf(2 to Heard(guest, text, "as is"), 4 to Heard(guest, "", "")), speech.review(input, context))
        assertEquals(listOf(1, 2, 3, 4), input.map { it.beat })
    }

    @Test fun sameCastDifferentContext() {
        val input = steps("L: \"one\" · You: \"two\" · G: \"three\"")
        assertTrue(speech.review(input, Context.InThread(group)).isEmpty())
        assertEquals(listOf(3), speech.review(input, context).keys.toList())
        assertEquals(listOf(1, 3), speech.review(input, Context.InScene).keys.toList())
    }

    @Test fun deliveryWinsWithoutConsumingTheNextBeat() {
        val input = steps("G: \"one\" aside · G: \"two\"", DeliverBinding.Request(1, group, SourceRef("sample", 3)))
        val review = speech.review(input, Context.InScene)
        assertEquals(HeardSpeech.Delivered(Step.Incoming(1, group, guest, "one")), review[1])
        assertEquals(Step.Here(1, "aside"), input[1])
        assertEquals(Heard(guest, "two", ""), review[2])
    }

    @Test fun neverStripAnUnresolvedLead() {
        val input = steps("Wait. G: \"one\" · absent: \"two\" · note · typing")
        assertEquals(mapOf(1 to HeardSpeech.NeedsReview), speech.review(input, context))
    }

    @Test fun continuationIsLeftWithOriginalParser() {
        val raw = "L: \"a\" · \"b\" · G: \"c\" · \"d\" · later: \"e\""
        val original = beats.split(raw, context)
        assertEquals(listOf(3), speech.review(steps(raw), context).keys.toList())
        assertEquals(listOf(local, local, null, null, null), original.map { it.speaker })
        assertEquals(original, beats.split(raw, context))
    }

    private fun lower(raw: String, vararg routes: Int) = speech.lower(
        raw, context, routes.map { DeliverBinding.Request(it, group, SourceRef("test", it)) },
        me, mapOf(group to setOf(guest)),
    )

    @Test fun rewriteKeepsContinuationAndOneSlotPerSourceBeat() {
        val raw = """L: "a" aside · "b" · G: " c · d " note · "e" · G: "f" back · typing · Wait. G: "g" """
        val rows = lower(raw, 5).getOrNull()!!
        val original = beats.split(raw, context)
        assertEquals((1..7).toList(), rows.map { it.number })
        assertEquals(Body.Ordinary(original.take(2)), rows[0].body)
        assertEquals(local, (rows[1].body as Body.Ordinary).segments.single().speaker)
        assertEquals(Body.Spoken(Heard(guest, " c · d ", "note")), rows[2].body)
        assertEquals(Body.Ordinary(listOf(original[4])), rows[3].body)
        assertEquals(Body.Routed(Step.Incoming(5, group, guest, "f"), "back"), rows[4].body)
        val system = (rows[5].body as Body.Ordinary).segments.single()
        assertEquals(original[6].event?.kind, system.event?.kind)
        assertEquals(original[6].copy(event = null), system.copy(event = null))
        assertEquals(Body.Ordinary(listOf(original.last())), rows.last().body)
        assertEquals(HeardSpeech.NeedsReview, rows.last().review)
        assertEquals(listOf(3, 5, 7), rows.filter { it.review != null }.map { it.number })
    }

    @Test fun laterInvalidDeliveryPreventsPartialLowering() {
        val raw = """G: "first" · G: "second" · L: "local" """
        assertEquals("BIND_DELIVER_NOT_MEMBER at beat 3", lower(raw, 1, 3).problemsOrEmpty().single().message)
        val first = lower(raw, 1).getOrNull()!!.first()
        assertEquals(Body.Routed(Step.Incoming(1, group, guest, "first"), null), first.body)
    }
}
