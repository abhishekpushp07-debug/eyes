package studio.surfaces.search

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.PhoneId
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.Target
import studio.surfaces.SpokenScreen
import studio.surfaces.activate
import studio.surfaces.clickable
import studio.surfaces.description
import studio.surfaces.label
import studio.surfaces.spokenScreen
import studio.testkit.VirtualDirector
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfaceRequest
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** He types, picks a chat, a kind and the hours, goes away and comes back to a search that was built anew: all of it stands there. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SearchAgainTest : ConversationFixture() {
    private val words = Lexicons.defaults

    @Test
    fun whatHeTypedAndSetStandsThereWhenHeComesBack() =
        playing().use { run ->
            lateinit var left: Map<String, List<Any?>>
            val table = SaveableStateRegistry(null) { true }
            val set = mutableListOf<String>()
            search(run, table) {
                type("hatch")
                for (filter in listOf(
                    LexKeys.SEARCH_CONVERSATION,
                    LexKeys.SEARCH_KIND,
                    LexKeys.SEARCH_TIME,
                )) {
                    pick(words.text(filter))
                }
                advance(SETTLED)
                nodes().first { LATER in it.description }.activate()
                advance(SETTLED)
                set += standing()
                left = table.performSave()
            }
            assertTrue("hatch" in set && "A, chosen" in set && set.any { "00:10" in it }, "$set")
            search(run, SaveableStateRegistry(left) { true }) {
                advance(SETTLED)
                assertEquals<List<String>>(set, standing())
            }
        }

    @Test
    fun anotherPhoneInHisHandIsAnotherSearch() {
        val left = saved(PhoneId("ash"))
        assertEquals("hatch", restored(left, PhoneId("ash"))?.input?.text.toString())
        assertNull(restored(left, PhoneId("kit")))
        assertNull(restored(left, null))
    }

    @Test
    fun aChatThatTheStoryNoLongerHasDoesNotFilterUnseen() {
        val back = assertNotNull(restored(saved(null) { thread = ThreadId("gone") }, null))
        assertNull(back.thread)
        assertEquals("hatch", back.input.text.toString())
        assertEquals(chat.id, restored(saved(null) { thread = chat.id }, null)?.thread)
    }

    @Test
    @Suppress("MagicNumber") // Two minutes of a day.
    fun theHoursOfTheDayComeBackToTheMinute() {
        val window = TimeSearch(date, start = 61, end = 1275)
        assertEquals(window, restored(saved(null) { time = window }, null)?.time)
        assertNull(restored(saved(null), null)?.time)
    }

    private fun saved(
        phone: PhoneId?,
        set: SearchMemory.() -> Unit = {},
    ): Any =
        with(searchSaver(title(), phone, ::fresh)) {
            checkNotNull(SaverScope { true }.save(fresh("hatch").apply(set)))
        }

    private fun restored(
        left: Any,
        phone: PhoneId?,
    ): SearchMemory? = searchSaver(title(), phone, ::fresh).restore(left)

    private fun fresh(typed: String) = SearchMemory(ASKED, EmptyCoroutineContext, typed = typed)

    private fun search(
        run: VirtualDirector<TitleSession, SessionState>,
        table: SaveableStateRegistry,
        play: SpokenScreen.() -> Unit,
    ) {
        val feedback = SearchFeedback(run.director)
        val plugin = searchSurface(run.director, title(), EmptyCoroutineContext, { _, _ -> error("No jump") }, feedback)
        val request = SurfaceRequest(plugin.kind, checkNotNull(run.director.state.value.interaction))
        spokenScreen({
            CompositionLocalProvider(LocalSaveableStateRegistry provides table) { plugin.Surface(request, NoAnswer) }
        }, play)
    }

    /** The field, the filters and the two times, as a reader hears them. */
    private fun SpokenScreen.standing(): List<String> =
        nodes().mapNotNull { node ->
            val typed = node.config.getOrNull(SemanticsProperties.EditableText)?.text
            val chosen =
                node.config
                    .getOrNull(
                        SemanticsProperties.Selected,
                    )?.takeIf { it }
                    ?.let { "${node.label}, chosen" }
            val time = node.label.takeIf { CLOCK in it && node.clickable }
            typed ?: chosen ?: time
        }

    private fun SpokenScreen.type(text: String) {
        val edit = nodes().mapNotNull { it.config.getOrNull(SemanticsActions.SetText)?.action }.single()
        assertTrue(edit(AnnotatedString(text)))
        advance(SETTLED)
    }

    private object NoAnswer : SurfaceHost<Target> {
        override fun submit(target: Target) = error("No answer")

        override fun choose(optionIndex: Int) = error("No list")

        override fun dismiss() = Unit
    }

    private companion object {
        const val SETTLED = 500L
        const val ASKED = 0
        const val LATER = "+10"
        val CLOCK = Regex("[0-9]{2}:[0-9]{2}")
    }
}
