package studio.surfaces

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.surfaces.hearing.Chain
import studio.surfaces.hearing.ChainLink
import studio.surfaces.hearing.HearingActs
import studio.surfaces.hearing.HearingState
import studio.surfaces.hearing.NONE
import studio.surfaces.hearing.ONE
import studio.surfaces.hearing.RecordSheet
import studio.surfaces.hearing.hearing

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class ChainRowShotsTest {
    @Test
    fun anEmptyChain() = everyWay("chain-empty") { room(TWO) }

    @Test
    fun aFullOne() = everyWay("chain-full") { room(TWO) { proofs.forEach(::lay) } }

    @Test
    fun aRefusedOne() = everyWay("chain-refused") { room(TWO, refusal(HearingWords.ENGLISH, "Nell")) { twice() } }

    @Test
    fun hindi() =
        everyWay("chain-hindi", HearingWords.HINDI) { room(TWO, refusal(HearingWords.HINDI, "मीनू")) { twice() } }

    @Test
    fun threePlacesAndTheVoiceIsInTheFirstAndTheLast() =
        everyWay("chain-three") {
            room(THREE, HearingWords.ENGLISH.lexicon.text("hearing.bench.hand")) {
                (proofs + proofs.first()).forEach(::lay)
                part(NONE, TWO)
            }
        }

    private fun refusal(
        words: HearingWords,
        name: String,
    ) = words.lexicon.text("hearing.bench.voice", "name" to name)

    private fun Chain.twice() {
        proofs.forEach(::lay)
        part(NONE, ONE)
    }

    @Composable
    private fun room(
        places: Int,
        word: String? = null,
        before: Chain.() -> Unit = {},
    ) {
        val state =
            remember {
                HearingState(lines.size).apply {
                    table.has(papers)
                    // The last he had in his hand, and a line of it is marked.
                    table.pull("book")
                    table.mark(ONE)
                    table.putBack()
                    pen.stopped = true
                    chain = Chain(places).apply(before)
                    this.word = word
                }
            }
        val sheet = remember { RecordSheet(TITLE, lines.toPersistentList(), asked = CLAIM) }
        hearing(sheet, hearingRoom, state, HearingActs({ _, _, _ -> }, {}))
    }

    private companion object {
        const val TWO = 2
        const val THREE = 3
        const val CLAIM = 3
        val proofs =
            listOf(
                ChainLink("Gate book, page forty", "21:12 · in, one van, no name given", "book", ONE),
                ChainLink("Weighbridge ticket", "One van, 21:12, gross 2,140 kg. Stamped at the yard gate.", "ticket"),
            )
    }
}
