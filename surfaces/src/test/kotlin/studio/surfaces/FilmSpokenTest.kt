package studio.surfaces

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.media.video.fake.FakeVideoEngine
import studio.script.compiler.emit.Emitter
import studio.script.compiler.read.ManifestReader
import studio.script.model.Words
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.surfaces.film.FilmPlugin
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.LocalAnswerMiss
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The practice title of phase 54 in the hands of somebody who never sees or touches a picture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber") // Lines, minutes and turns of the practice title.
internal class FilmSpokenTest {
    @get:Rule
    val temp = TemporaryFolder()
    private var misses = 0

    private val packs by lazy {
        val source = assertNotNull(ManifestReader.read(Fixtures.repoRoot().resolve("titles/_fixtures/p54")).getOrNull())
        val out = temp.newFolder().toPath()
        Emitter.emit(source, out)
        val title = out.resolve("p54/title.pack").toFile().readBytes()
        val read = assertNotNull(PackReader.readTitle(title, source.manifest.id).getOrNull())
        val season = read.manifest.seasons.single()
        val expected = PackExpectation(read.manifest.id, season.id, 1, read.cast, read.release)
        val bytes = out.resolve("p54/${season.id.value}/e01.pack").toFile().readBytes()
        read to assertNotNull(PackReader.read(bytes, expected).getOrNull())
    }

    @Test
    fun theFixtureIsSolvedThroughTheListAlone() {
        listens()
        played { session ->
            fun asks(words: String) = assertTrue(words in checkNotNull(session.state.value.interaction).prompt)
            asks("When has the man with the hat left?")
            val (question, film, line) = heard()
            assertTrue(question.startsWith("When has the man") && film.startsWith("10-second film, Tap"))
            assertTrue(line.startsWith("0:00.00 – 0:04.06, A man in a pale coat"), line)
            stand("black hat", atEnd = true)
            give("This moment")
            asks("For how long is the van there?")
            stand("white van", atEnd = false)
            read("From here")
            stand("white van", atEnd = true)
            read("To here")
            give("This is my answer")
            asks("Who carries something?")
            stand("yellow box", atEnd = false)
            read("Woman")
            give("This is my answer")
            asks("What has moved?")
            read("Case")
            give("This is my answer")
            asks("Which minutes did nobody film?")
            read("Look in Store")
            repeat(4) { read("1 min 00 s back") }
            read("17:10 to 17:14: no camera has a picture")
            give("This is my answer")
            asks("Where does he go from the street?")
            stand("black hat", atEnd = true)
            read("Way out: Right")
            read("Look in Yard")
            stand("The man in the hat comes in", atEnd = true)
            read("Way out: Door")
            read("Look in Store")
            give("This is my answer")
            asks("What do you show the firm?")
            assertEquals(0, misses)
        }
    }

    /** The largest letters there are, in every language, for the first film, for a thing and for the wall. */
    @Test
    fun noWordIsCut() {
        for ((name, question) in listOf("spoken-film" to 0, "spoken-thing" to THING, "spoken-wall" to WALL)) {
            val pictures =
                listOf("hi-Latn", "hi", "en").map { language ->
                    lateinit var picture: Bitmap
                    listens()
                    played(question, LARGEST, language) {
                        turn(30)
                        nodes(merged = false).forEach { it.whole(language) }
                        picture = draw()
                    }
                    picture
                }
            sideBySide(name, pictures)
        }
    }

    private fun SemanticsNode.whole(language: String) {
        val laid = mutableListOf<TextLayoutResult>()
        if (config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(laid) != true) return
        for (text in laid) {
            val words = text.layoutInput.text.text
            assertFalse(text.didOverflowHeight, "$language: $words")
            for (line in 0 until text.lineCount) {
                val wide = text.getLineRight(line) - text.getLineLeft(line)
                assertTrue(!text.isLineEllipsized(line) && wide <= text.size.width + 1, "$language: $words")
                val at = text.getLineStart(line)
                assertTrue(at == 0 || words[at - 1].isWhitespace(), "$language: a word is broken in $words")
            }
        }
    }

    /** What a screen reader says, in its order. */
    private fun FilmPhone.heard(): List<String> =
        nodes()
            .filter { it.said.isNotEmpty() }
            .sortedWith(compareBy({ node -> node.group() }, { it.positionInRoot.y }))
            .map { it.said }

    private fun SemanticsNode.group(): Float =
        generateSequence(this) { it.parent }
            .firstNotNullOfOrNull { it.config.getOrNull(SemanticsProperties.TraversalIndex) } ?: 0f

    /** Pressed by a screen reader or a switch: no finger is on the glass. */
    private fun FilmPhone.read(name: String) {
        line(name).activate()
        turn(3)
    }

    /** In the list, or one of the buttons around it. What lies in the picture is not looked for. */
    private fun FilmPhone.line(name: String): SemanticsNode {
        val all = nodes().filter { it.clickable }
        val found = all.firstOrNull { name in it.said && it.group() == LIST } ?: all.firstOrNull { it.said == name }
        return assertNotNull(found, "no $name in ${all.map { it.said }}")
    }

    /** He hears both ends of a line, and where the film stands. */
    private fun FilmPhone.stand(
        name: String,
        atEnd: Boolean,
    ) {
        val (start, end) = line(name).said.substringBefore(", ").split(" – ")
        val wanted = if (atEnd) end else start
        val stands = { line(name).config.getOrNull(SemanticsProperties.StateDescription) }
        repeat(2) { if (stands() != wanted) read(name) }
        assertEquals(wanted, stands(), name)
    }

    private fun FilmPhone.give(name: String) {
        read(name)
        read("Confirm")
    }

    private fun listens() {
        val readers = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        shadowOf(readers).setTouchExplorationEnabled(true)
    }

    /** From the question [from] on. Those before it are answered as they should be. */
    private fun played(
        from: Int = 0,
        font: Float = 1f,
        language: String = "en",
        play: FilmPhone.(TitleSession) -> Unit,
    ) {
        val (title, pack) = packs
        VirtualDirector(
            { scope, clock ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = queue)
            },
            { it.state },
        ).use { time ->
            val session = time.director
            val send = { intent: Intent ->
                session.intent(intent)
                time.advanceUntilIdle()
            }
            val answer = { target: Target ->
                send(Intent.Play(Input.Submit(checkNotNull(session.state.value.interaction).index, target)))
            }
            val chat = title.cast.threads.single()
            val opens = Intent.Focus(OpContext.InThread(chat.id))
            listOf(Intent.SetPace(Pace.INSTANT), Intent.Unlock(), opens).forEach(send)
            for (question in pack.interactions.take(from)) {
                answer(
                    question.options
                        .first { it.result == ChoiceResult.RIGHT }
                        .targets
                        .first(),
                )
            }
            val plugin = FilmPlugin(session, FakeVideoEngine(SystemClock::uptimeMillis, 0), nobody) { null }
            filmPhone(font, content = {
                val frame by session.state.collectAsState()
                val open = frame.interaction?.takeIf { it.tool == plugin.kind }
                CompositionLocalProvider(
                    LocalStudioLexicon provides Words.of(language),
                    LocalAnswerMiss provides { misses++ },
                ) { open?.let { plugin.Surface(SurfaceRequest(plugin.kind, it), gives(answer)) } }
            }) { play(session) }
        }
    }

    private fun gives(answer: (Target) -> Unit) =
        object : SurfaceHost<Target> {
            override fun submit(target: Target) = answer(target)

            override fun choose(optionIndex: Int) = error("nobody chose")

            override fun dismiss() = error("nobody left")
        }

    private val nobody =
        object : SurfacePlugin {
            override val kind = "card"

            @Composable
            override fun Surface(
                request: SurfaceRequest,
                host: SurfaceHost<Target>,
            ) = error(OPTIONS)
        }

    private companion object {
        const val LIST = -1f
        const val OPTIONS = "the options were asked for"
        const val THING = 2
        const val WALL = 4
        const val LARGEST = 2f
    }
}
