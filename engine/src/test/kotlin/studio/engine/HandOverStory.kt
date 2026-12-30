package studio.engine

import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.engine.world.Item
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.script.model.AttentionMode
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhoneTurns
import studio.script.model.story.StoryEvents
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** One hour on the first phone, then the same hour on the second one, where three messages came and one was sent. */
internal class HandOverStory {
    val fixture = sample()
    val threads =
        fixture.first.cast.threads
            .filter { it.kind != ThreadKind.ARCHIVE && it.kind != ThreadKind.APP }
    val old = OpContext.InThread(threads.first().id)
    val one = OpContext.InThread(threads[SECOND].id)
    val two = OpContext.InThread(threads.last().id)
    val me =
        fixture.first.cast.contacts
            .first { it.kind == ContactKind.ME }
            .id
    val block =
        listOf(
            Op.Enter(one),
            line(one, "Are you there", TEN + FIVE),
            Op.Hold(FIVE.toInt()),
            Op.Say(me, Body.Text("Soon"), TEN + FIVE + FIVE),
            Op.Enter(two),
            line(two, "The shop is shut", TEN + HALF),
            Op.Enter(one),
            line(one, "Good"),
        )

    fun story(
        last: String = "Before",
        tail: List<Op> = listOf(line(one, "After", TEN + HALF + FIVE + MINUTE), Op.Lock("End", true)),
    ): EpisodePack {
        val before = listOf(Op.Enter(old), line(old, last, ELEVEN), handOver(KIT, TEN + HALF + FIVE))
        val away = PhoneTurns.Away(KIT, before.size, before.size + block.lastIndex)
        return phones(before + block + tail, listOf(away))
    }

    fun phones(
        ops: List<Op>,
        away: List<PhoneTurns.Away> = emptyList(),
        questions: List<InteractionDef> = emptyList(),
    ): EpisodePack {
        val turns = PhoneTurns.TABLE.encode(PhoneTurns(ASH, ContactId(ASH.value), away))
        return EpisodePack(fixture.second.header, ops, questions).withTables(mapOf(PhoneTurns.TABLE.name to turns))
    }

    fun handOver(
        to: PhoneId,
        at: StoryInstant?,
    ) = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to to.value, "holder" to to.value)), at)

    fun line(
        chat: OpContext.InThread,
        text: String,
        at: StoryInstant? = null,
    ): Op {
        val members = threads.first { it.id == chat.id }.members
        return Op.Say(members.first { it != me }, Body.Text(text), at)
    }

    fun title(mode: AttentionMode): TitlePack {
        val manifest =
            fixture.first.manifest.run {
                TitleManifest(id, name, version, engineApi, seasons = seasons, pacing = pacing, attention = mode)
            }
        return fixture.first.copy(manifest = manifest)
    }

    companion object {
        const val START = 0
        const val SINGLE = 1
        const val PAIR = 2
        const val MINUTE = 1L
        const val FIVE = 5L
        const val HALF = 30L
        private const val SECOND = 1
        private const val TEN_AM = 600L
        private const val ELEVEN_AM = 660L
        val TEN = StoryInstant(TEN_AM)
        val ELEVEN = StoryInstant(ELEVEN_AM)
        val ASH = PhoneId("ash")
        val KIT = PhoneId("kit")
    }
}

internal fun held(frame: SessionState): PhoneId = assertNotNull(Phones.inHand(frame)).phone

internal fun SessionState.texts(chat: OpContext) =
    view
        .items(chat)
        .filter {
            it.seq > HandOverStory.START
        }.map { it.text() }

internal fun Item.text(): String = assertIs<Body.Text>(assertIs<Item.Bubble>(this).body).text
