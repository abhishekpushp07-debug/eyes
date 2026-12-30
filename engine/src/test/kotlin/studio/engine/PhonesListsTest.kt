package studio.engine

import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.HandOverStory.Companion.SINGLE
import studio.engine.HandOverStory.Companion.START
import studio.engine.bench.Bench
import studio.engine.bench.BenchStory
import studio.engine.director.DirectorState
import studio.engine.director.Pace
import studio.engine.director.RevealedWorld
import studio.engine.director.banners
import studio.engine.night.HIDDEN
import studio.engine.night.NEIGHBOUR
import studio.engine.night.Night
import studio.engine.night.nightPack
import studio.engine.night.nightTitle
import studio.engine.query.film
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.sitting.PaperNames
import studio.engine.sitting.Room
import studio.engine.sitting.Voices
import studio.engine.sitting.direct
import studio.engine.sitting.enter
import studio.engine.sitting.nell
import studio.engine.sitting.says
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.Cast
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.FilmTable
import studio.script.model.story.SoundTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A list shows the phone in hand. What the player knows, a name, a paper, a film, may come from any phone he has held, and
 * never from one he has not had yet.
 */
internal class PhonesListsTest {
    private val fixture = sample()

    @Test
    fun aRecordingOnAPhoneHeNeverHadIsOnNoBench() {
        val hours =
            listOf(
                BenchStory.hour("words", Target.Message(BenchStory.chat.id, "register")),
                BenchStory.hour("paper", Target.File(BenchStory.register)),
            )
        val ops = listOf(BenchStory.voice("one"), BenchStory.text("The register is open"))
        val wait = InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "", null, listOf(OptionDef("A")))
        val story = BenchStory.story(ops + Op.Ask(0), listOf(wait), SoundTable(listOf(BenchStory.bench("one")), hours))
        for ((told, benches, clocks) in listOf(
            Triple(story, listOf("one"), listOf("words", "paper")),
            Triple(story.onTwoPhones(listOf(BenchStory.chat.id)), emptyList(), listOf("paper")),
        )) {
            told.sessionClock().use { time ->
                time.perform(Intent.SetPace(Pace.INSTANT))
                time.perform(Intent.Unlock())
                time.perform(Intent.Focus(BenchStory.chat))
                val frame = time.director.state.value
                val table = checkNotNull(Bench.revealed(time.director, frame))
                assertEquals(benches, table.benches.map { it.note.value })
                assertEquals(clocks, table.hours.map { it.id })
                val chat = BenchStory.chat.id
                val held = if (benches.isEmpty()) null else "A"
                assertEquals(held, Bench.sent(frame, AssetId("one"))?.name)
                assertEquals("A", Bench.sent(frame.onTwoPhones(listOf(chat), held = true), AssetId("one"))?.name)
            }
        }
    }

    @Test
    fun aNameAndAPaperAreKnownFromEveryPhoneHeHeld() {
        val room = Room(listOf(enter(direct), says(nell, "I closed at six.", "10:00"), Op.Lock("End", true)))
        val frame = room.frame()
        for ((moment, known) in listOf(
            frame to true,
            frame.onTwoPhones(listOf(direct), held = true) to true,
            frame.onTwoPhones(listOf(direct)) to false,
        )) {
            assertEquals("Nell".takeIf { known }, Voices(moment, emptyMap()).label("nell"))
            assertEquals(known, PaperNames(moment, null, Lexicon(emptyMap())).holds(Target.Thread(direct)))
        }
    }

    @Test
    fun aFilmIsOpenedOnceTheMessageLayInHisHand() {
        val chat =
            fixture.first.cast.threads
                .first()
        val alone = film("alone")
        val sender = chat.members.first { it != ClockStory.me }
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(sender, Body.Media("video", seconds = 1, assets = listOf(alone.id))),
                Op.Lock("End", true),
            )
        val films = mapOf(FilmTable.TABLE.name to FilmTable.TABLE.encode(FilmTable(listOf(alone))))
        val pack = EpisodePack(fixture.second.header, ops, direction = films)
        val world = CheckedVm.run(pack, World.start(fixture.first, pack)).world
        val frame =
            SessionState(
                RevealedWorld(world, world.seq, pack),
                DirectorState(revealed = world.seq),
                SessionStatus.PLAYING,
            )
        assertEquals(alone, frame.film(alone.id))
        assertEquals(alone, frame.onTwoPhones(listOf(chat.id), held = true).film(alone.id))
        assertNull(frame.onTwoPhones(listOf(chat.id)).film(alone.id))
    }

    /** What he can still keep lies on this phone. What he has kept on another one stays with him. */
    @Test
    fun theLineHasWhatHeKeptAndWhatHeCanKeepHere() {
        val plain = nightPack()
        val (stranger, stop, neighbour, home, first, unkept) = plain.ops
        val turn = HandOverStory().handOver(KIT, null)
        val ops = listOf(neighbour, home, first, unkept, turn, stranger, stop, Op.Ask(1), Op.Lock("End", true))
        val pack = EpisodePack(plain.header, ops, plain.interactions, pins = plain.pins, direction = plain.direction)
        val (title, evening) = (nightTitle() to pack.withTables(plain.tables)).onTwoPhones(listOf(HIDDEN))
        Night(evening, title = title).use { night ->
            assertEquals(listOf("home"), night.reach())
            night.keep("home")
            night.goOn()
            // The next line came and was not kept, and then the phone went out of his hand.
            val rows =
                night.frame.view
                    .items(OpContext.InThread(NEIGHBOUR))
            val said = rows.filterIsInstance<Item.Bubble>().map { it.text() }
            assertEquals(listOf("home", (unkept as Op.Say).words()), said)
            assertEquals(listOf("home"), night.reach())
            night.session.intent(Intent.Unlock())
            night.focus(OpContext.InThread(HIDDEN))
            assertEquals(KIT, held(night.frame))
            assertEquals(listOf("Stop", "home"), night.reach().sorted())
        }
        // Before he has had the second phone, what lies on it is in no list.
        val (same, early) = (nightTitle() to plain).onTwoPhones(listOf(HIDDEN))
        Night(early, title = same).use { assertEquals(listOf("home"), it.reach()) }
        // Nor does he know what a sentence there tells him of a clock.
        for ((story, known) in listOf(
            nightTitle() to plain to SINGLE,
            (nightTitle() to plain).onTwoPhones(listOf(NEIGHBOUR)) to START,
        )) {
            Night(story.second, title = story.first).use { night ->
                night.goOn()
                assertEquals(known, night.board().clocks.size)
            }
        }
    }

    private fun Op.Say.words() = (body as Body.Text).text

    private operator fun <T> List<T>.component6(): T = get(SIXTH)

    /** Two chats with the same name at their heads. The banner on this phone means the one that lies here. */
    @Test
    fun aBannerMeansTheChatOnThePhoneInHand() {
        val chat =
            fixture.first.cast.threads
                .first { it.kind == ThreadKind.CHAT }
        val chats =
            listOf(ASH, KIT).associateWith {
                ThreadDef(ThreadId("$it-chat"), chat.written, chat.kind, chat.title, chat.host, chat.members)
            }
        val title = fixture.first.copy(cast = Cast(fixture.first.cast.contacts, chats.values.toList()))
        val pill = Item.Pill(1, null, SysEvent("banners", mapOf("list" to "\"${chat.title}: Look\"")))
        for ((phone, own) in chats) {
            val notice = title.banners(OpContext.InScene, pill) { it == own.id }.single()
            assertEquals(OpContext.InThread(own.id), notice.context, "$phone")
        }
    }

    private companion object {
        const val SIXTH = 5
    }
}
