package studio.engine

import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.toPersistentMap
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.MINUTE
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.director.RevealedWorld
import studio.engine.phone.Phones
import studio.engine.session.SessionState
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.AttentionMode
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SeedEntry
import studio.script.model.ir.SeedHistory
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhoneTurns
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

    /**
     * A third phone lies about from the start. It has an old message, and a new one comes to it that no script would send.
     * The player has it in his hand only in the end.
     */
    val third =
        OpContext.InThread(ThreadId("lee-room"))

    fun three(): EngineFixture {
        val devices =
            chats.map { (phone, threads) -> Device(phone, ContactId(phone.value), threads) } +
                Device(LEE, ContactId(LEE.value), listOf(third.id))
        val like = hour.threads.first { it.id == hour.old.id }
        val from = like.members.first { it != hour.me }
        val chat = ThreadDef(third.id, "Lee", ThreadKind.CHAT, "Lee", like.host, like.members, preexisting = true)
        val cast = hour.fixture.first.cast
        val seeds = SeedHistory(listOf(SeedEntry(-MINUTE, third.id, MIDNIGHT, from, PHRASE)))
        val title =
            hour.title(AttentionMode.FREE).copy(
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
                seeds = seeds,
                cast = Cast(cast.contacts, cast.threads + chat),
            )
        val ops =
            listOf(
                Op.Enter(third),
                Op.Say(from, Body.Text(PHRASE), ELEVEN),
                Op.Enter(hour.old),
                hour.line(hour.old, "ash", ELEVEN),
            ) +
                hour.handOver(KIT, ELEVEN + SINGLE.toLong()) +
                listOf(Op.Enter(hour.one), hour.line(hour.one, "kit"), hour.handOver(LEE, ELEVEN + PHONES.toLong())) +
                listOf(
                    Op.Enter(third),
                    Op.Say(from, Body.Text("$PHRASE again")),
                    hour.handOver(ASH, null),
                    Op.Lock("End", true),
                )
        return title to hour.phones(ops).withHashes()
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
        const val PHRASE = "burgundy"
        val LEE = PhoneId("lee")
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

/** The same story on two phones. [elsewhere] lies on the second one, which the player has not held yet. */
internal fun EngineFixture.onTwoPhones(elsewhere: List<ThreadId>): EngineFixture {
    val (title, pack) = this
    val (kit, ash) =
        title.cast.threads
            .map { it.id }
            .partition { it in elsewhere }
    val phones =
        PhonesTable(
            listOf(ASH to ash, KIT to kit).map { (id, chats) ->
                Device(id, ContactId(id.value), chats)
            },
        )
    val tables = title.tables + (PhonesTable.TABLE.name to PhonesTable.TABLE.encode(phones))
    return title.copy(tables = tables) to pack.beginningOn(ASH)
}

/** As it is while nothing lies [elsewhere]. */
internal fun EngineFixture.laidOut(elsewhere: List<ThreadId>): EngineFixture =
    if (elsewhere.isEmpty()) this else onTwoPhones(elsewhere)

private fun EpisodePack.beginningOn(phone: PhoneId): EpisodePack =
    withTables(tables + (PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(phone, ContactId(phone.value)))))

/** The same moment, with [elsewhere] on a second phone: the one that he laid down when he has [held] it, or one he never had. */
internal fun SessionState.onTwoPhones(
    elsewhere: List<ThreadId>,
    held: Boolean = false,
): SessionState {
    val phones =
        view.raw.cast.threads
            .associate { it.id to if (it.id in elsewhere) KIT else ASH }
    val hands = listOf(Phones.Hand(ASH, ContactId(ASH.value), HandOverStory.SINGLE, null)).filter { held }
    val world = view.raw.copy(phones = phones.toPersistentMap(), hands = hands.toPersistentList())
    val pack = checkNotNull(view.pack).beginningOn(if (held) KIT else ASH)
    return copy(view = RevealedWorld(world, view.revealed, pack))
}
