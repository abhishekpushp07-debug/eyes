@file:Suppress("MagicNumber") // The numbers are those of the story, its papers and its evenings.

package studio.ui.phone

import android.os.Bundle
import android.os.Parcel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.phone.shell.Steady
import studio.ui.phone.shell.ToolMemory
import studio.ui.phone.shell.nameOf
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** The home of what he laid out, sent through Android as it is when the app is ended and begins again (decision 133). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ParceledToolMemoryTest {
    private val id = Fixtures.read("script/model/src/test/fixtures/catalog-ids.txt").lineSequence().first()
    private val title = checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/$id/title.pack")).getOrNull())
    private val source = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/$id/s1/e03.pack")).getOrNull())

    @Test
    fun inTheNextProcessThePageGoesThatNobodyHasLookedAtForLongest() =
        atTheStory { frame ->
            val pages = List(MOST) { "film:thread:$it" }
            val kept = afterVisits(frame, null, pages)
            assertEquals(pages.map(frame::nameOf).toSet(), kept.names().toSet())
            val next = afterVisits(frame, kept.parceled(), listOf("film:thread:$MOST"))
            assertEquals((pages.drop(1) + "film:thread:$MOST").map(frame::nameOf).toSet(), next.names().toSet())
        }

    @Test
    fun thirtyTwoPagesHeOpensDoNotTakeTheTableOfTheOpenQuestion() =
        atTheStory { frame ->
            val kept = afterVisits(frame, null, listOf(QUESTION) + List(MOST) { "film:thread:$it" })
            assertContains(kept.names(), frame.nameOf(QUESTION))
        }

    /** He opens one after the other, and the activity is saved at the end. */
    private fun afterVisits(
        frame: SessionState,
        before: Bundle?,
        names: List<String>,
    ): Bundle {
        val memory = ToolMemory()
        val open = mutableStateOf<String?>(null)
        val saved = Bundle()
        withShell({
            memory.SavedWithTheActivity()
            open.value?.let { name ->
                key(Steady(name)) {
                    memory.Keep(frame.nameOf(name), { true }) {
                        var marks by rememberSaveable { mutableIntStateOf(0) }
                        marks = 1
                    }
                }
            }
        }, before, saved) { view ->
            for (name in names) view.visit { shown -> open.value = name.takeIf { shown } }
        }
        return saved
    }

    private fun ComposeView.visit(show: (Boolean) -> Unit) {
        for (shown in listOf(true, false)) {
            show(shown)
            settleShell()
        }
    }

    private fun Bundle.names(): List<String> =
        (checkNotNull(place()) { "$this" }.single() as Map<*, *>).keys.map { "$it" }

    @Suppress("DEPRECATION")
    private fun Bundle.place(): List<*>? =
        keySet().firstNotNullOfOrNull { key ->
            when (val value = get(key)) {
                null -> {
                    null
                }

                is Bundle -> {
                    value.place()
                }

                // Compose hands over a parcel of its own.
                else -> {
                    runCatching { value.javaClass.getMethod("getMap").invoke(value) as Map<*, *> }
                        .getOrNull()
                        ?.get("studio.tools") as? List<*>
                }
            }
        }

    private fun Bundle.parceled(): Bundle {
        val parcel = Parcel.obtain()
        parcel.writeBundle(this)
        parcel.setDataPosition(0)
        return checkNotNull(parcel.readBundle(ToolMemory::class.java.classLoader)).also { parcel.recycle() }
    }

    private fun atTheStory(game: (SessionState) -> Unit) =
        VirtualDirector<TitleSession, SessionState>(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, source, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).use { time -> game(time.director.state.value) }

    private companion object {
        const val MOST = 32
        const val QUESTION = "0"
    }
}
