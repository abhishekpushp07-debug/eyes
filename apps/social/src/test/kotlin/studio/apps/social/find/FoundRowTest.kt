package studio.apps.social.find

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import studio.apps.social.ENGLISH
import studio.apps.social.SocialWords
import studio.apps.social.feed.FeedSamples
import studio.apps.social.feed.Said
import studio.apps.social.feed.Stamp
import studio.script.model.Words
import kotlin.test.Test
import kotlin.test.assertEquals

internal class FoundRowTest {
    private val ink = SpanStyle(fontWeight = FontWeight.Bold)
    private val words = SocialWords(Words.of(ENGLISH))
    private val found = FoundFace("a", Stamp("Yesterday", "23:47"), FeedSamples.ben, Said("The last boat."))

    private fun marks(
        text: String,
        typed: String,
    ) = marked(text, typed, ink).run {
        assertEquals(text, this.text)
        spanStyles.map { text.substring(it.start, it.end) }
    }

    @Test
    fun everyPlaceOfEveryWordIsMarkedAndTheWritingStays() {
        assertEquals(listOf("Gate", "gate"), marks("The Gate again, the gate.", "gat"))
        assertEquals(listOf("sweet", "home"), marks("At home, sweet home", "sweet  home").distinct())
        assertEquals(listOf("lantern"), marks("Home by nine #lantern", "#Lan"))
        assertEquals(emptyList(), marks("Home by nine", " "))
        assertEquals(emptyList(), marks("", "nine"))
    }

    @Test
    fun aThingSaysWhatItIsUnlessItIsAPost() {
        assertEquals("Ben, 23:47. The last boat.", words.spoken(found))
        assertEquals("Ben, 23:47. The last boat. Story", words.spoken(found.copy(what = Found.STORY)))
        val comment = found.copy(what = Found.COMMENT, to = "Ann")
        assertEquals("Ben, 23:47. The last boat. Comment to Ann", words.spoken(comment))
        assertEquals("Ben, 23:47. The last boat. Comment. Kept", words.spoken(comment.copy(to = "", kept = true)))
        val reel = found.copy(said = Said("", FeedSamples.night, "0:14"))
        assertEquals("Ben, 23:47. Picture: Roofs at night. Clip · 0:14", words.spoken(reel))
        val both = reel.copy(what = Found.STORY)
        assertEquals("Ben, 23:47. Picture: Roofs at night. Story · Clip · 0:14", words.spoken(both))
    }
}
