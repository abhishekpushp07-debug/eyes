package studio.apps.social.find

import androidx.compose.foundation.text.input.TextFieldState
import kotlinx.collections.immutable.persistentListOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.social.ENGLISH
import studio.apps.social.HINDI
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.Person
import studio.apps.social.feed.Said
import studio.apps.social.feed.Stamp
import studio.apps.social.longScreen
import kotlin.test.Test

/** What a search leaves of the feed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class FindShotsTest {
    private val gate =
        persistentListOf(
            found("note", "Yesterday", "23:55", "Which gate? The small one?", FeedSamples.ben)
                .copy(what = Found.COMMENT, to = "Mira"),
            found("gate", "Yesterday", "21:30", "Somebody tell him that the gate was locked at nine.", FeedSamples.mira)
                .copy(kept = true),
            found("walk", "Yesterday", "21:04", "", FeedSamples.ann)
                .copy(
                    said = Said("", FeedSamples.night.copy(words = "The gate stands open. Rain.")),
                    what = Found.STORY,
                ),
            found("clip", "13 Mar 2030", "08:03", "Again.", FeedSamples.ben)
                .copy(said = Said("Again.", FeedSamples.night.copy(words = "The old gate, at noon"), "0:14")),
        )
    private val hindi =
        persistentListOf(
            found(
                "a",
                "कल",
                "23:47",
                "आज पूरी शाम घर पर ही थी। चाय बनाई, पुरानी चिट्ठियाँ पढ़ीं।",
                Person("a", "अनीता"),
            ),
            found("b", "कल", "22:05", "चाय?", Person("b", "बिमल")).copy(what = Found.COMMENT, to = "अनीता"),
        )

    @Test
    fun aWordInFourPlaces() = shoot("found", FindFace("gate", gate))

    @Test
    fun aWordThatStandsNowhere() = shoot("nowhere", FindFace("harbour", persistentListOf()))

    @Test
    fun beforeTheFirstLetter() = shoot("empty", FindFace())

    @Test
    fun theWordsMayBeInAnotherScript() = shoot("hindi", FindFace("चाय", hindi), HINDI)

    private fun found(
        id: String,
        day: String,
        minute: String,
        words: String,
        from: Person,
    ) = FoundFace(id, Stamp(day, minute), from, Said(words))

    private fun shoot(
        name: String,
        face: FindFace,
        language: String = ENGLISH,
    ) = longScreen("social-search-$name", language) { FindScreen(TextFieldState(face.typed), face, {}, {}) }
}
