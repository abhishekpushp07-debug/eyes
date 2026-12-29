package studio.engine

import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.casefile.FourDays
import studio.engine.world.Item
import studio.engine.world.SeasonFacts
import studio.engine.world.seasonFacts
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class SeasonPresenceTest {
    private val olm = ContactId("olm")

    private fun EpisodePack.ops(change: (List<Op>) -> List<Op>): EpisodePack =
        EpisodePack(header, change(ops), interactions, pages, pins, places, assets, direction, infoPages, tables)

    @Test
    fun theLastLineAboutSomebodyStaysUntilTheyWriteAgain() {
        val line = FourDays.op(FourDays.FIRST, "Keep the sheet").op

        fun event(
            kind: String,
            at: Int = line,
        ) = FourDays.packs.first().ops { ops ->
            val event = Op.Sys(SysEvent(kind, mapOf("who" to "Olm", "when" to SEEN)))
            ops.mapIndexed { pc, op -> if (pc == at) event else op }
        }
        val seen = event("presence.seen")
        val facts =
            FourDays(days = listOf(seen))
                .play()
                .evenings
                .single()
                .world.result
                ?.carry
                ?.facts
        assertEquals(SEEN, assertNotNull(facts).presence.getValue(olm))
        for (pack in listOf(
            event("presence.online"),
            event("presence.gone"),
            event("presence.seen", FourDays.op(FourDays.FIRST, "So who was still up here").op),
        )) {
            val none =
                FourDays(days = listOf(pack))
                    .play()
                    .evenings
                    .single()
                    .world.result
                    ?.carry
                    ?.facts
            assertTrue(none?.presence.orEmpty().isEmpty())
        }
        val days = FourDays(days = listOf(seen) + FourDays.packs.drop(FourDays.FIRST)).play()
        assertEquals(
            listOf(true, false),
            days.evenings.drop(FourDays.FIRST).take(TWO).map {
                olm in
                    it.carry.facts
                        ?.presence
                        .orEmpty()
            },
        )
    }

    /** The day on which the head of the chat with Olm says when he was last there. */
    private val ended by lazy {
        val line = FourDays.op(FourDays.FIRST, "Keep the sheet").op
        val seen = Op.Sys(SysEvent("presence.seen", mapOf("who" to "Olm", "when" to SEEN)))
        val day = FourDays.packs.first().ops { ops -> ops.mapIndexed { pc, op -> if (pc == line) seen else op } }
        FourDays(days = listOf(day))
            .play()
            .evenings
            .single()
            .world
    }

    /** Olm writes to him from two phones. A line that stood on the one never stands on the other. */
    @Test
    fun whatStandsOnAnotherPhoneIsNeitherLostNorMixedIn() {
        val phones = persistentMapOf(PhoneId("spare") to SeasonFacts(presence = persistentMapOf(olm to EARLIER)))
        val facts = assertNotNull(ended.seasonFacts(SeasonFacts(phones = phones)))
        assertEquals(phones, facts.phones)
        assertEquals(SEEN, facts.presence[olm])
        val chat = ended.cast.threads.single { it.kind == ThreadKind.CHAT && olm in it.members }
        val other = chat.run { ThreadDef(ThreadId("spare-olm"), written, kind, title, host, members, preexisting) }
        for (threads in listOf(ended.cast.threads + other, listOf(other) + ended.cast.threads)) {
            val both = ended.copy(cast = Cast(ended.cast.contacts, threads))
            assertNull(both.seasonFacts(null)?.presence?.get(olm))
        }
    }

    @Test
    fun aChatInWhichNothingHappenedKeepsItsLine() {
        val tarn = ContactId("tarn")
        val quiet = ended.copy(threads = ended.threads.removing(ThreadId("tarn")))
        val facts = quiet.seasonFacts(SeasonFacts(presence = persistentMapOf(tarn to EARLIER, olm to EARLIER)))
        assertEquals(mapOf(tarn to EARLIER, olm to SEEN), facts?.presence?.toMap())
    }

    /** That somebody is gone may be said in any place, also in a scene. */
    @Test
    fun whoeverIsGoneHasNoLineWhereverItWasSaid() {
        for (kind in listOf("contact.gone", "presence.gone")) {
            val gone = Item.Pill(ended.seq.inc(), null, SysEvent(kind, mapOf("who" to "Olm")))
            val group = ThreadId("floor")
            val state = ended.threads.getValue(group)
            val there = ended.copy(threads = ended.threads.putting(group, state.copy(items = state.items.adding(gone))))
            assertNull(there.seasonFacts(null)?.presence?.get(olm))
            val scene =
                ended.timelines[OpContext.InScene]
                    .orEmpty()
                    .toPersistentList()
                    .adding(gone)
            val said = ended.copy(timelines = ended.timelines.putting(OpContext.InScene, scene))
            assertNull(said.seasonFacts(null)?.presence?.get(olm))
        }
    }

    private companion object {
        const val SEEN = "22:41"
        const val EARLIER = "09:15"
        const val TWO = 2
    }
}
