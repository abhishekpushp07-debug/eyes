package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.launch
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.composer.ANNOUNCEMENT_WINDOW_MS
import studio.apps.chat.composer.IncomingAnnouncements
import studio.apps.chat.composer.SpeakerWords
import studio.apps.chat.timeline.SpokenRows
import studio.apps.chat.timeline.saidSo
import studio.engine.casefile.echoes
import studio.engine.director.Pace
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.SessionStorage
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.Target
import studio.script.model.story.SuspectTable
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** "You said so on day 1", under the message that says who it was: in the chat, in the ear, and when he scrolls back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class SaidSoTest {
    private val fixture = MediaSessionFixture()
    private val words = Words.of("en")
    private val thread = fixture.cast.threads.single()
    private val player = fixture.cast.contacts.single { it.kind == ContactKind.ME }
    private val sender = fixture.cast.contacts.single { it.kind == ContactKind.PERSON }
    private val first = StoryInstant(fixture.pack.header.date, StoryClock(NOON))
    private val evenings = listOf(asking(), telling(), later())

    /** He is asked whom he suspects: the one who writes to him here, or nobody. */
    private fun asking(): EpisodePack {
        val ask =
            InteractionDef(
                Presentation.CARD,
                SuspectTable.NIGHT,
                Resolution.COMMIT,
                "Whom?",
                null,
                listOf(sender.name, "Nobody").mapIndexed { place, name ->
                    OptionDef(name, targets = listOf(Target.Pick(place)))
                },
            )
        val table = SuspectTable(listOf(SuspectTable.Night(NAMED, listOf(sender.id))))
        return pack(ONE, listOf(say(OLD, first), Op.Ask(NAMED)), listOf(ask), table)
    }

    private fun telling(): EpisodePack {
        val ops = listOf(say(BEFORE, first + DAY), Op.Say(player.id, Body.Text(REPLY)), say(TOLD, first + DAY), wait)
        return pack(TWO, ops, emptyList(), SuspectTable(emptyList(), listOf(SuspectTable.Told(sender.id, TOLD_AT))))
    }

    private fun later() = pack(THREE, listOf(say(AFTER, first + DAY + DAY), wait), emptyList(), null)

    private fun pack(
        episode: Int,
        ops: List<Op>,
        asks: List<InteractionDef>,
        table: SuspectTable?,
    ) = EpisodePack(
        fixture.pack.header.copy(episode = episode, date = (first + DAY * episode.dec()).date, assetRefs = emptyList()),
        listOf(Op.Enter(fixture.context)) + ops + Op.Lock("Done", true),
        asks,
        direction = table?.let { mapOf(SuspectTable.TABLE.name to SuspectTable.TABLE.encode(it)) }.orEmpty(),
    ).withHashes()

    private val wait get() = Op.Say(player.id, Body.Text("Continue"))

    private fun say(
        words: String,
        at: StoryInstant,
    ) = Op.Say(sender.id, Body.Text(words), at)

    @Test
    fun whoeverHadNamedHimReadsItUnderTheMessage() {
        shown(NAMED) { view, time ->
            assertEquals(emptyList(), view.lines(), "nobody has said yet who it was")
            time.send(view)
            assertEquals(listOf(DAY_ONE), view.lines())
            val message = view.chatNodes().single { it.chatLabel()?.contains(TOLD) == true }
            assertTrue(message.boundsInRoot.bottom <= view.line().boundsInRoot.top, "under the words themselves")
        }
    }

    /** On the next evening he scrolls back, and it stands under the same message. */
    @Test
    fun thereItStays() {
        for ((name, lines) in listOf(NAMED to listOf(DAY_ONE), NOBODY to emptyList())) {
            shown(name, evening = THREE) { view, _ ->
                assertTrue(view.chatNodes().any { it.chatLabel()?.contains(TOLD) == true }, "his message of yesterday")
                assertEquals(lines, view.lines())
            }
        }
    }

    @Test
    fun whoeverNamedNobodyReadsNothing() {
        shown(NOBODY) { view, time ->
            time.send(view)
            assertTrue(view.chatNodes().any { it.chatLabel()?.contains(TOLD) == true })
            assertEquals(emptyList(), view.lines())
        }
    }

    /** The smallest screen and the largest letters: he reads the whole of it, above the place where he writes. */
    @Test
    fun itIsReadOnTheSmallestScreen() {
        shown(NAMED, SMALL) { view, time ->
            time.send(view)
            val line = view.line().boundsInRoot
            assertTrue(line.left >= EDGE && line.right <= SMALL.width, "$line")
            assertTrue(line.top >= EDGE && line.bottom <= SMALL.height, "$line")
            assertTrue(line.width > line.height, "it stands in a row and not in a column: $line")
            view.keep("said-so-small")
        }
    }

    /** One breath: who wrote, what, and that he knew. */
    @Test
    fun theVoiceReadsItWithTheMessage() {
        session(NAMED).use { time ->
            time.next(TWO)
            val session = time.director
            val graph = InstalledChat(session, fixture.title, evenings[ONE])
            val spoken = mutableListOf<String>()
            val queue = IncomingAnnouncements(words, spoken::add)
            var echoes = emptyMap<Int, String>()
            val speakers = SpeakerWords(fixture.cast, words)
            val feed =
                SpokenRows(assertNotNull(graph.host.chatPlayback()), thread.id, speakers, player.id) { echoes[it] }

            fun rows() =
                session.state.value.view
                    .items(fixture.context)
            feed.display(rows(), queue, NOW)
            time.send()
            time.scope.launch {
                val before = assertNotNull(session.echoes(session.state.value))
                echoes = before.tonight(session.state.value.view).mapValues { words.saidSo(it.value) }
            }
            time.advanceUntilIdle()
            feed.display(rows(), queue, NOW)
            queue.advance(ANNOUNCEMENT_WINDOW_MS, true)
            assertEquals(listOf("${sender.name} · $TOLD\n$DAY_ONE"), spoken)
        }
    }

    private fun shown(
        name: Int,
        viewport: ChatViewport = ChatViewport(),
        evening: Int = TWO,
        check: (ComposeView, MediaSession) -> Unit,
    ) = session(name).use { time ->
        for (number in TWO..evening) time.next(number)
        val graph = InstalledChat(time.director, fixture.title, evenings[evening.dec()])
        val plugin = ChatPlugins.forTitle(fixture.title).single { it.kind == "chat" }
        graph.host.use {
            withConversation(viewport, content = {
                StudioTheme(reduceMotion = true) { plugin.Screen(AppRoute(thread.host, thread.id), graph.host) }
            }) { view ->
                view.refresh(time)
                check(view, time)
            }
        }
    }

    private fun ComposeView.lines() = chatTexts().filter { it.startsWith("You said so") }

    private fun ComposeView.line() =
        chatNodes().single { node ->
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .any { it.text == DAY_ONE }
        }

    /** For the eye, in the reports of the build. */
    private fun ComposeView.keep(name: String) {
        val file = File("build/reports/said-so/$name.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { captureChat().compress(Bitmap.CompressFormat.PNG, BEST, it) }
    }

    private fun ComposeView.refresh(time: MediaSession) {
        layoutChat()
        time.advanceUntilIdle()
        layoutChat()
    }

    private fun MediaSession.send(view: ComposeView? = null) {
        director.intent(Intent.Play(Input.Send))
        advanceUntilIdle()
        view?.refresh(this)
    }

    private fun MediaSession.next(evening: Int) {
        // His reply and his last word: only then the evening before is over.
        if (evening == THREE) repeat(TWO) { send() }
        director.intent(Intent.StartEpisode(evening))
        advanceUntilIdle()
        open()
        assertEquals(evening, director.state.value.episode.episode)
    }

    private fun MediaSession.open() {
        director.intent(Intent.SetPace(Pace.INSTANT))
        director.intent(Intent.Unlock())
        director.intent(Intent.Focus(fixture.context))
        advanceUntilIdle()
    }

    private fun session(name: Int): MediaSession =
        MediaSession(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(
                    scope,
                    fixture.title,
                    evenings.first(),
                    clock,
                    dispatcher = queue,
                    episodes = { evenings[it.dec()] },
                    storage = SessionStorage(AtomicStore(ExchangeDisk()), queue),
                )
            },
            { it.state },
        ).also { time ->
            time.open()
            time.director.intent(Intent.Play(Input.Choose(NAMED, name)))
            time.advanceUntilIdle()
        }

    private companion object {
        const val WIDTH = 360
        const val HEIGHT = 568
        const val LARGE = 2f
        val SMALL = ChatViewport(WIDTH, HEIGHT, LARGE)
        const val EDGE = 0f
        const val BEST = 100
        const val NOON = 720
        const val DAY = 1_440L
        const val NOW = 0L
        const val ONE = 1
        const val TWO = 2
        const val THREE = 3
        const val NAMED = 0
        const val NOBODY = 1

        /** Where the message stands in the script of its evening. */
        const val TOLD_AT = 3
        const val OLD = "Good evening"
        const val BEFORE = "Are you there?"
        const val REPLY = "I am"
        const val TOLD = "It was me"
        const val AFTER = "Do you still write to me?"
        const val DAY_ONE = "You said so on day 1"
    }
}
