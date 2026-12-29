package studio.engine

import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.save.AtomicStore
import studio.engine.session.HistoryItem
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals

/** A finished episode is told again after a reload, so its changes of phone have to come back with it. */
internal class PhonesAfterReloadTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val ash = PhoneId("ash")
    private val kit = PhoneId("kit")

    @Test
    fun aFinishedEpisodeStillLiesInTheLastHandAfterAReload() =
        finished { rig, session ->
            assertEquals(kit, Phones.inHand(session.state.value)?.phone)
            rig.close(session)
            val again = rig.open()
            assertEquals(SessionStatus.EPISODE_ENDED, again.state.value.status)
            assertEquals(kit, Phones.inHand(again.state.value)?.phone)
            rig.close(again)
        }

    @Test
    fun aRowOfAnEarlierEpisodeAsksItsOwnEpisodeForThePhoneItWasWrittenOn() =
        finished { rig, session ->
            session.intent(Intent.StartEpisode(SECOND))
            session.intent(Intent.Unlock())
            session.intent(Intent.Focus(null))
            rig.time.advance(NOW)
            var rows = emptyList<HistoryItem>()
            var past = emptyList<RevealedWorld>()
            rig.time.scope.launch {
                rows = session.history(thread.id)
                past = session.pastEpisodes(session.state.value)
            }
            rig.time.advance(NOW)
            val own = rows.filter { it.episode == FIRST && it.item is Item.Bubble }.map { it.item.seq }
            assertEquals(listOf(ash, kit), own.map { Phones.handAt(past.single(), it)?.phone })
            assertEquals(ash, Phones.inHand(session.state.value)?.phone)
            rig.close(session)
        }

    private fun finished(look: (SaveRig, TitleSession) -> Unit) {
        val say = { text: String -> Op.Say(thread.members.last(), Body.Text(text)) }
        val change = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "kit", "holder" to "kit")))
        val ops = listOf(Op.Enter(chat), say("Before"), change, say("After"), Op.Lock("End", true))
        val turns = PhoneTurns(ash, ContactId("ash"))
        val tables = mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(turns))
        val source =
            SamplePacks { id, number ->
                val header = sample(id, number).second.header
                fixture.first to EpisodePack(header, ops).withTables(tables).withHashes()
            }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            session.intent(Intent.SetPace(Pace.INSTANT))
            // The first unlock takes up his own phone, the second one the phone that is handed over.
            repeat(SECOND) {
                session.intent(Intent.Unlock())
                session.intent(Intent.Focus(chat))
                rig.time.advanceUntilIdle()
            }
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            look(rig, session)
        }
    }

    private companion object {
        const val NOW = 0L
        const val FIRST = 1
        const val SECOND = 2
    }
}
