package studio.app

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.TitleId
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

private const val PACKAGE = "app.test.studio"
private const val EPISODE = 3

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = StudioApp::class)
internal class LinksTest {
    @Test
    fun explicitLaunchSelectsAnInstalledPageOrExplainsAbsence() {
        val id = TitleId("sample")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("studio://title/sample?episode=3"))
        assertNull(intent.internalLink(PACKAGE))
        intent.component = ComponentName(PACKAGE, StudioActivity::class.java.name)
        val link = requireNotNull(intent.internalLink(PACKAGE))
        assertEquals(TitleLink(id, EPISODE), assertIs<LinkDestination.TitleScreen>(link.resolve(listOf(id))).link)
        assertEquals("Title not installed", assertIs<LinkDestination.Hub>(link.resolve(emptyList())).message)
        assertEquals(TitleLink(id), parseTitleLink("studio://title/sample"))
        assertNull(intent.internalLink("app.another"))
    }

    @Test
    fun rejectsExtraPathsCredentialsAndAmbiguousQueries() {
        val tails =
            listOf(
                "",
                "a/b",
                "../sample",
                "a%2Fb",
                "a?",
                "a#x",
                "a?episode=0",
                "a?episode=1&episode=2",
                "a?episode=-1",
                "a?episode=999999999999999",
                "a?x=1",
                "a b",
                "%ZZ",
            )
        tails.forEach { assertNull(parseTitleLink("studio://title/$it"), it) }
        listOf("https://title/a", "studio://x@title/a", "studio://title:80/a", "studio:a").forEach {
            assertNull(parseTitleLink(it))
        }
    }
}
