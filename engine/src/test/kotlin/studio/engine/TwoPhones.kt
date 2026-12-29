package studio.engine

import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.KIT
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable

/** Ten messages on each of two phones, taken up in turn, five at a time. */
internal class TwoPhones {
    val hour = HandOverStory()
    val chats =
        mapOf(
            ASH to (
                hour.fixture.first.cast.threads
                    .map { it.id } - hour.one.id - hour.two.id
            ),
            KIT to listOf(hour.one.id, hour.two.id),
        )

    fun title(
        mode: AttentionMode = AttentionMode.FREE,
        before: List<Device> = emptyList(),
    ): TitlePack {
        val devices = before + chats.map { (phone, threads) -> Device(phone, ContactId(phone.value), threads) }
        return hour.title(mode).copy(
            tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
        )
    }

    fun pack(episode: Int = HandOverStory.SINGLE): EpisodePack {
        val turns = listOf(ASH to KIT, KIT to ASH, ASH to KIT, KIT to ASH, ASH to KIT)
        val ops =
            turns.flatMapIndexed { index, (from, to) ->
                val sent = if (index < ROUNDS * PHONES) few(from, index / PHONES) else emptyList()
                sent + hour.handOver(to, at(index))
            }
        val pack = hour.phones(ops + Op.Lock("End", true))
        return EpisodePack(pack.header.copy(episode = episode), pack.ops).withTables(pack.tables).withHashes()
    }

    /** One night on two phones, as the story tells it: until 00:20 on the first, from 23:55 on the second, 00:30 on the first. */
    fun night(): EpisodePack {
        val ops =
            listOf(Op.Enter(hour.old)) +
                NIGHT_ASH.map { hour.line(hour.old, "ash", MIDNIGHT + it) } +
                hour.handOver(KIT, MIDNIGHT + NIGHT_KIT.first()) +
                Op.Enter(hour.one) +
                NIGHT_KIT.map { hour.line(hour.one, "kit", MIDNIGHT + it) } +
                hour.handOver(ASH, MIDNIGHT + NIGHT_END) +
                Op.Enter(hour.old) +
                hour.line(hour.old, "ash", MIDNIGHT + NIGHT_END) +
                Op.Lock("End", true)
        return hour.phones(ops).withHashes()
    }

    /** The minute at which the phone changes hands for the time [turn]. */
    fun at(turn: Int): StoryInstant = ELEVEN + (turn.inc() * TURN_MINUTES)

    fun owner(thread: ThreadId): PhoneId = chats.entries.single { thread in it.value }.key

    private fun few(
        phone: PhoneId,
        round: Int,
    ): List<Op> =
        List(FEW) { index ->
            val chat = if (phone == ASH) hour.old else listOf(hour.one, hour.two)[index % PHONES]
            listOf(Op.Enter(chat), hour.line(chat, "$phone ${round * FEW + index}"))
        }.flatten()

    companion object {
        const val FEW = 5
        const val PHONES = 2
        const val ROUNDS = 2
        const val NIGHT_END = 30L
        private const val FIVE = 5L
        private const val TWO_DAYS = 2_880L
        val MIDNIGHT = StoryInstant(TWO_DAYS)

        /** Minutes after midnight on the first phone, then on the second. */
        val NIGHT_ASH = listOf(-TURN_MINUTES, TURN_MINUTES + TURN_MINUTES)
        val NIGHT_KIT = listOf(-FIVE, FIVE)
        private const val TURN_MINUTES = 10L
    }
}

internal val OpContext.chat: ThreadId get() = (this as OpContext.InThread).id
