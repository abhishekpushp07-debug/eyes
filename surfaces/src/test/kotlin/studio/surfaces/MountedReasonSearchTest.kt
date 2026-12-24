package studio.surfaces

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class MountedReasonSearchTest {
    @Test
    fun enterAWordOpenItsMessageAndConfirmTheSameRowAgainstTheTwin() {
        ToolSession(::beforeComparison).use { run ->
            run.toSearch()
            MountedReason(run, run::play).text()
        }
    }

    @Test
    fun timeSearchLabelsTheVoiceResultAndConfirmsOnlyTheSelectedNote() {
        ToolSession(::beforeComparison).use { run ->
            run.toSearch()
            MountedReason(run, run::play).voice()
        }
    }

    @Test
    fun unrelatedResultShowsOneTemporaryMissAndKeepsTheQuestionOpen() {
        ToolSession(::beforeComparison).use { run ->
            run.toSearch()
            MountedReason(run, run::play).unrelated()
        }
    }
}
