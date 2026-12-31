package studio.engine

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.ELEVEN
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.TwoPhones.Companion.FEW
import studio.engine.TwoPhones.Companion.LEE
import studio.engine.TwoPhones.Companion.MIDNIGHT
import studio.engine.TwoPhones.Companion.NIGHT_END
import studio.engine.TwoPhones.Companion.NIGHT_KIT
import studio.engine.TwoPhones.Companion.PHONES
import studio.engine.TwoPhones.Companion.PHRASE
import studio.engine.TwoPhones.Companion.ROUNDS
import studio.engine.phone.Phones
import studio.engine.query.argumentView
import studio.engine.query.incomingMessages
import studio.engine.query.localToolOptions
import studio.engine.query.searchOptions
import studio.engine.save.AtomicStore
import studio.engine.search.PhoneSearch
import studio.engine.session.Intent
import studio.engine.session.SessionStatus
import studio.kernel.StoryDate
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.testkit.VirtualDirector
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Search finds what lies on the phone in hand, of this episode and of the ones before. */
internal class PhonesSearchTest {
    private val two = TwoPhones()
    private val hour = two.hour

    /** The messages of the episodes before lie on the same phones. */
    @Test
    fun anEarlierEpisodeIsSearchedOnThePhoneInHand() {
        val packs = List(PHONES) { two.pack(it.inc()) }
        val source = SamplePacks { _, episode -> two.title() to packs[episode.dec()] }
        SaveRig(AtomicStore(MemoryFileSpace()), source = source).use { rig ->
            val session = rig.open()
            repeat(ROUNDS * PHONES + PHONES) {
                session.intent(Intent.Unlock())
                rig.time.advanceUntilIdle()
            }
            assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
            session.intent(Intent.StartEpisode(PHONES))
            rig.time.advanceUntilIdle()
            PhoneSearch(session, two.title()).use { search ->
                for (phone in listOf(ASH, KIT, ASH)) {
                    session.intent(Intent.Unlock())
                    rig.time.advance(START.toLong())
                    rig.time.scope.launch { search.prepareHistory() }
                    rig.time.advance(START.toLong())
                    assertEquals(phone, held(session.state.value))
                    val old = listOf(ASH, KIT).flatMap { search.query(it.value) }.filter { it.earlier != null }
                    assertEquals(List(FEW * ROUNDS) { phone }, old.map { two.owner(it.thread) })
                    rig.time.advanceUntilIdle()
                }
            }
            rig.close(session)
        }
    }

    @Test
    fun searchFindsOnlyWhatLiesOnThePhoneInHand() {
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> two.title() to two.pack() }).use { rig ->
            val session = rig.open()
            PhoneSearch(session, two.title()).use { search ->
                for (phone in listOf(ASH, KIT, ASH, KIT)) {
                    session.intent(Intent.Unlock())
                    rig.time.advance(START.toLong())
                    rig.time.untilFew(search)
                    assertEquals(phone, held(session.state.value))
                    assertEquals(setOf(phone), search.found().map { two.owner(it.thread) }.toSet())
                    rig.time.advanceUntilIdle()
                }
            }
            rig.close(session)
        }
    }

    /** Nothing says that there is a third phone before he has it: no hit, no number, no day. Then all of it is there. */
    @Test
    fun aPhoneThatHeHasNotHadGivesNothingAway() {
        val (title, pack) = two.three()
        SaveRig(AtomicStore(MemoryFileSpace()), source = SamplePacks { _, _ -> title to pack }).use { rig ->
            val session = rig.open()
            PhoneSearch(session, title).use { search ->
                for ((phone, all) in listOf(
                    ASH to NOTHING,
                    KIT to NOTHING,
                    LEE to listOf(THREE, PHONES, SINGLE, SINGLE),
                )) {
                    session.intent(Intent.Unlock())
                    rig.time.advance(START.toLong())
                    var most = NOTHING
                    while (!session.state.value.director.locked) {
                        val frame = session.state.value
                        assertEquals(phone, held(frame))
                        val now =
                            listOf(
                                search.query(PHRASE).size,
                                Phones.unread(frame, LEE),
                                search.countBetween(MIDNIGHT, MIDNIGHT),
                                frame.view
                                    .incomingMessages()
                                    .keys
                                    .count { it == two.third.id },
                            )
                        most = most.zip(now, ::maxOf)
                        rig.time.advance(STEP_MS)
                    }
                    assertEquals(all, most, "$phone")
                }
            }
            rig.close(session)
        }
    }

    /** Closed at 23:55 on the second phone. What the first one showed at 00:20 is not on it, not even its day. */
    @Test
    fun theNightGoesOnAfterARestore() {
        SaveRig(
            AtomicStore(MemoryFileSpace()),
            source =
                SamplePacks {
                    _,
                    _,
                    ->
                    two.title() to two.night()
                },
        ).use { rig ->
            val first = rig.open()
            first.intent(Intent.Unlock())
            rig.time.advanceUntilIdle()
            rig.close(first)
            val session = rig.open()
            val frame = session.state.value
            assertEquals(KIT to MIDNIGHT + NIGHT_KIT.first(), held(frame) to Phones.clock(frame))
            session.intent(Intent.Unlock())
            while (session.state.value
                    .texts(hour.one)
                    .isEmpty()
            ) {
                rig.time.advance(STEP_MS)
            }
            PhoneSearch(session, two.title()).use { search ->
                var days = emptyList<StoryDate>()
                rig.time.scope.launch { days = search.days() }
                rig.time.advance(START.toLong())
                assertTrue((MIDNIGHT + NIGHT_KIT.first()).date in days)
                assertTrue(MIDNIGHT.date !in days)
                assertTrue(search.query("ash").isEmpty())
                assertEquals(START, search.countBetween(MIDNIGHT, MIDNIGHT + NIGHT_END))
            }
            rig.close(session)
        }
    }

    /** What he cannot open here he cannot hand in, so neither the board nor the list of last resort names it. */
    @Test
    fun aQuestionOffersOnlyWhatLiesOnThePhoneInHand() {
        val options = listOf(hour.old to "Before", hour.one to "Here").map { (chat, text) -> named(text, chat) }
        for (tool in listOf("search", "exhibit")) {
            val before = listOf(Op.Enter(hour.old), hour.line(hour.old, "Before", ELEVEN), hour.handOver(KIT, ELEVEN))
            val ops = before + listOf(Op.Enter(hour.one), hour.line(hour.one, "Here"))
            val question = InteractionDef(Presentation.TOOL, tool, Resolution.COMMIT, "Which?", null, options)
            val pack = hour.phones(ops + Op.Ask(START) + Op.Lock("End", true), questions = listOf(question))
            val fields = mapOf("choice.${ops.size}" to buildJsonObject { put("missLimit", SINGLE) })
            val asking =
                EpisodePack(
                    pack.header,
                    pack.ops,
                    pack.interactions,
                    direction = fields,
                ).withTables(pack.tables)
            (two.title() to asking).sessionClock().use { time ->
                repeat(PHONES) { time.perform(Intent.Unlock()) }
                time.perform(Intent.Focus(hour.one))
                val session = time.director
                val frame = session.state.value
                val rows =
                    if (tool == "search") {
                        session.searchOptions(frame, SINGLE, NOW)
                    } else {
                        val board = assertNotNull(session.argumentView(frame, assertNotNull(frame.interaction)))
                        val chats = board.evidence.mapNotNull { (it.first as? Target.Message)?.thread }
                        assertEquals(setOf(hour.one.id), chats.toSet())
                        session.localToolOptions(frame, SINGLE, NOW)
                    }
                assertEquals(listOf("Here"), rows.map { it.label }, tool)
            }
        }
    }

    private fun named(
        text: String,
        chat: OpContext.InThread,
    ) = OptionDef(text, targets = listOf(Target.Message(chat.id, text.lowercase())))

    private fun PhoneSearch.found() = listOf(ASH, KIT).flatMap { query(it.value) }

    private fun VirtualDirector<*, *>.untilFew(search: PhoneSearch) {
        while (search.found().run { isEmpty() || size % FEW != START }) advance(STEP_MS)
    }

    private companion object {
        const val STEP_MS = 100L
        const val NOW = 0L
        const val THREE = 3

        /** Hits, unread messages, messages of the old day, conversations. */
        val NOTHING = List(THREE + SINGLE) { START }
    }
}
