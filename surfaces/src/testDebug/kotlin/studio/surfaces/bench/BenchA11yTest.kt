package studio.surfaces.bench

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.bench.Bench
import studio.script.model.Words
import studio.script.model.story.SoundTable
import studio.script.model.words.P62Words
import studio.surfaces.SpokenScreen
import studio.surfaces.description
import studio.surfaces.spokenScreen
import kotlin.test.Test
import kotlin.test.assertEquals

/** The bench by the reader's own actions, without a finger and without a look at the screen. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class BenchA11yTest {
    /** Words and no key for them: who hears nothing must not have to find out that there are any. */
    @Test
    fun aPhoneThatCannotPlayTheRecordingSaysItInWords() {
        loudPhone()
        val audio = QuietAudio(0L)
        val desk = BenchDesk(BenchFixture.bench, BenchFixture.TONE)
        bench(desk, { _, _ -> audio }, asked = false) {
            assertEquals(1, said(P62Words.PLAY))
            assertEquals(1, said(P62Words.WRITTEN))
            assertEquals(0, said(P62Words.SOMETHING))
            audio.run.value = BenchRun.BROKEN
            assertEquals(listOf(0, 0, 1), listOf(P62Words.PLAY, P62Words.WRITTEN, P62Words.SOMETHING).map { said(it) })
        }
    }

    private fun bench(
        desk: BenchDesk,
        sounds: BenchSounds,
        asked: Boolean?,
        play: SpokenScreen.() -> Unit,
    ) = spokenScreen(
        {
            benchWords {
                askedBench(
                    desk,
                    BenchFixture.phone(sounds, wish = asked),
                    Bench.Form.MOMENT,
                    SoundTable(emptyList(), emptyList()),
                ) {}
            }
        },
        play,
    )

    private fun SpokenScreen.said(key: String): Int {
        val words = Words.of("en").text(key)
        return nodes().count { words in it.description }
    }
}
