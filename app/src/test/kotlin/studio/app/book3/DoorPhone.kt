package studio.app.book3

import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.children
import kotlinx.coroutines.CoroutineDispatcher
import studio.app.PlaybackTools
import studio.app.ProofLinks
import studio.engine.place.Places
import studio.engine.query.submitAnswer
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.SeasonId
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.surfaces.search.SearchFeedback
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.MessageLinks
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

internal const val A_MOMENT = 400L
internal const val A_SECOND = 1_000L
internal const val A_MINUTE = 60
private const val FIRST = 1

/** A story that plays by the clock of the test, without the screens around it. */
internal typealias DoorTime = VirtualDirector<TitleSession, SessionState>

internal fun DoorTime.touchTheSquare(): Unit = give(Places.Ask.TOUCH, "square")

internal fun DoorTime.give(
    ask: Places.Ask,
    name: String,
) {
    val state = director.state.value
    val question = assertNotNull(state.interaction)
    val answer = assertNotNull(Places.answer(room(), ask, listOf(name)))
    assertTrue(director.submitAnswer(state, Input.Submit(question.index, answer)) {})
    advance(A_MOMENT)
}

internal fun DoorTime.room() = Places.held(director.state.value).single()

internal fun DoorTime.asks() = Places.question(director.state.value, room()) != null

internal fun DoorTime.untilItAsks() {
    repeat(A_MINUTE) { if (!asks()) advance(A_SECOND) }
    assertTrue(asks())
}

internal fun DoorTime.untilARoomIsHeld(
    step: Long = A_SECOND,
    rooms: Int = 1,
) {
    repeat((A_MINUTE * A_SECOND / step).toInt()) {
        val state = director.state.value
        if (Places.held(state).size == rooms) return
        state.director.notices
            .firstOrNull()
            ?.let { director.intent(Intent.Unlock(it)) }
        advance(step)
    }
    error("Nobody was given a room")
}

internal fun playing(
    folder: String,
    change: (EpisodePack) -> EpisodePack = { it },
    play: (PlayingTitle, DoorTime) -> Unit,
) {
    val id = TitleId(folder)
    val files = Fixtures.repoRoot().resolve("build/titles/$folder").toFile()
    val title = assertNotNull(PackReader.readTitle(files.resolve("title.pack").readBytes(), id).getOrNull())
    val expected = PackExpectation(id, SeasonId("s1"), FIRST, title.cast)
    val pack =
        assertNotNull(
            PackReader.read(files.resolve("s1/e01.pack").readBytes(), expected).getOrNull(),
        ).let(change)
    VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
        },
        { it.state },
    ).use { time ->
        val owner = time.director
        val background = assertNotNull(time.scope.coroutineContext[ContinuationInterceptor])
        val tools = PlaybackTools(MessageLinks(), background, SearchFeedback(owner))
        play(PlayingTitle(title, pack, owner, tools, ProofLinks(owner, tools.links::openEvidence)), time)
    }
}

internal fun View.words(): List<String> =
    nodes().flatMap { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
            node.config
                .getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .map { it.text }
    }

/** Whatever is composed in this window, a dialog's own window too. */
internal fun View.nodes(): List<SemanticsNode> =
    when (this) {
        is RootForTest -> semanticsOwner.rootSemanticsNode.whole()
        is ViewGroup -> children.flatMap { it.nodes() }.toList()
        else -> emptyList()
    }

private fun SemanticsNode.whole(): List<SemanticsNode> = listOf(this) + children.flatMap { it.whole() }
