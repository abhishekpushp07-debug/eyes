package studio.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.kernel.Graphemes
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.testkit.Fixtures
import studio.ui.kit.components.Avatar
import studio.ui.kit.components.GroupAvatar
import studio.ui.kit.components.nameInitial
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class AvatarsShotsTest {
    @Test
    fun namesGroupsAndUnknownCallers() {
        Shot.capture("avatars", ShotConfig(WIDTH, HEIGHT, dark = true)) {
            StudioTheme {
                Column(
                    Modifier.fillMaxSize().background(Studio.colors.surface0),
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    for (size in sizes) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (contact in examples) Avatar(contact, size.dp)
                            GroupAvatar(size.dp)
                            Avatar(unknown, size.dp)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun initialsSkipPunctuationAndKeepTheWholeFirstCluster() {
        assertEquals(listOf("I", "K", "9", "M"), examples.map { nameInitial(it.name, skipNonAlphanumeric = true) })
        assertEquals("A\u030A", nameInitial("~~ a\u030Asha", skipNonAlphanumeric = true))
        assertEquals(SINGLE, Graphemes.count(nameInitial("…मीर", skipNonAlphanumeric = true)))
        assertEquals("", nameInitial("…", skipNonAlphanumeric = true))
        assertEquals("M", nameInitial("👩🏽‍🚀Mira", skipNonAlphanumeric = true))
        assertEquals("👩🏽‍🚀", nameInitial("👩🏽‍🚀Mira", skipNonAlphanumeric = false))
        assertEquals("…", nameInitial("…Mira", skipNonAlphanumeric = false))
        assertEquals("S", nameInitial("ßara", skipNonAlphanumeric = false))
    }

    private companion object {
        const val SINGLE = 1
        const val WIDTH = 408
        const val HEIGHT = 184
        const val SMALL = 32
        const val REGULAR = 40
        const val LARGE = 56
        val sizes = listOf(SMALL, REGULAR, LARGE)
        val examples =
            Fixtures
                .read("ui/kit/src/test/fixtures/avatar-examples.tsv")
                .lineSequence()
                .filter(String::isNotBlank)
                .map { row -> Contact(ContactId(row.substringBefore('\t')), row.substringAfter('\t')) }
                .toList()
        val unknown = Contact(ContactId("unknown"), "Unknown number", kind = ContactKind.UNKNOWN_NUMBER)
    }
}
