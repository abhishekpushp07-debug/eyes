package studio.surfaces.grounds

import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.query.CaseFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class OpenedShotsTest {
    @Test
    fun hisWordsLieInIt() = opened("words", CaseFile.Envelope("a", DAY, null, "It was Tarn."))

    @Test
    fun aLongSentenceHasRoom() =
        opened(
            "long",
            CaseFile.Envelope(
                "a",
                DAY,
                null,
                "Tarn had the second key, and he put it back under the lamp before anyone came.",
            ),
        )

    @Test
    fun anEnvelopeThatNobodyRemembersStillOpens() = opened("empty", null)

    private fun opened(
        name: String,
        envelope: CaseFile.Envelope?,
    ) = CaseSample.look("opened-$name") { OpenedEnvelope("Who had the second key?", envelope) }

    private companion object {
        const val DAY = 4
    }
}
