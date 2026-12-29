package studio.engine

import studio.engine.director.Pace
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

internal class PhonesTest {
    private val fixture = sample()
    private val thread =
        fixture.first.cast.threads
            .first()
    private val chat = OpContext.InThread(thread.id)
    private val ash = ContactId("ash")
    private val kit = ContactId("kit")
    private val first = PhoneId("ash")
    private val second = PhoneId("kit")
    private val nine = StoryInstant(fixture.second.header.date, StoryClock(NINE))

    @Test
    fun aTitleWithoutPhonesIsOnePhone() {
        assertEquals(emptyList(), Phones.all(fixture.first))
        play(episode(turns = null)) { assertNull(Phones.inHand(it)) }
    }

    @Test
    fun theHandChangesAtItsRowAndOldRowsKeepTheirHolder() {
        play(episode(PhoneTurns(first, ash))) { frame ->
            val now = assertNotNull(Phones.inHand(frame))
            assertEquals(Phones.Hand(second, kit, now.since, nine), now)
            val before = assertNotNull(Phones.handAt(frame, now.since.dec()))
            assertEquals(Phones.Hand(first, ash, START, null), before)
            assertEquals(now, Phones.handAt(frame, now.since))
            assertEquals(now, Phones.handAt(frame, Int.MAX_VALUE))
        }
    }

    /** The world already stands at the end of the scene while the reader still sees the first phone. */
    @Test
    fun aChangeThatWasNotShownYetIsNotKnown() {
        val time = (fixture.first to episode(PhoneTurns(first, ash))).sessionClock()
        time.use {
            it.perform(Intent.Unlock())
            val frame = it.director.state.value
            assertNotNull(
                frame.view.raw.hands
                    .singleOrNull(),
            )
            assertEquals(first, Phones.inHand(frame)?.phone)
            assertEquals(first, Phones.handAt(frame, Int.MAX_VALUE)?.phone)
        }
    }

    @Test
    fun aDamagedRowLeavesThePhoneWhereItIs() {
        for (fields in listOf(emptyMap(), mapOf("phone" to "kit"), mapOf("phone" to "?", "holder" to "kit"))) {
            play(episode(PhoneTurns(first, ash), fields)) { assertEquals(first, Phones.inHand(it)?.phone) }
        }
    }

    private fun episode(
        turns: PhoneTurns?,
        fields: Map<String, String> = mapOf("phone" to "kit", "holder" to "kit"),
    ): EpisodePack {
        val from = thread.members.last()
        val ops =
            listOf(
                Op.Enter(chat),
                Op.Say(from, Body.Text("Before")),
                Op.Sys(SysEvent(StoryEvents.HANDOVER, fields), nine),
                Op.Say(from, Body.Text("After")),
                Op.Lock("End", true),
            )
        val pack = EpisodePack(fixture.second.header, ops)
        return if (turns ==
            null
        ) {
            pack
        } else {
            pack.withTables(mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(turns)))
        }
    }

    private fun play(
        episode: EpisodePack,
        look: (SessionState) -> Unit,
    ) = (fixture.first to episode).sessionClock().use { time ->
        time.perform(Intent.SetPace(Pace.INSTANT))
        time.perform(Intent.Unlock())
        time.perform(Intent.Focus(chat))
        time.perform(Intent.Unlock())
        time.perform(Intent.Focus(chat))
        look(time.director.state.value)
    }

    private companion object {
        const val NINE = 540
        const val START = 0
    }
}
