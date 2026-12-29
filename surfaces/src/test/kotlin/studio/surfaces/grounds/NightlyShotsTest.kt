package studio.surfaces.grounds

import kotlinx.collections.immutable.toPersistentList
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.ContactId
import studio.script.model.Contact
import studio.script.model.ContactKind

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class NightlyShotsTest {
    private val names = listOf("Olm", "Tarn", "Wick", "Brenn", "Sorrel", "Ash", "Hale", "Quill", "Marlowe")

    @Test
    fun twoFaces() = look(faces = TWO)

    @Test
    fun fiveFacesAndOneWithoutAName() = look(faces = FIVE, unknown = "••••")

    @Test
    fun nineFaces() = look(faces = NINE)

    private fun look(
        faces: Int,
        unknown: String? = null,
    ) {
        val people = names.take(faces).mapIndexed(::contact).toMutableList()
        unknown?.let { people[people.lastIndex] = Contact(ContactId("unknown"), it, kind = ContactKind.UNKNOWN_NUMBER) }
        val choices =
            people.mapIndexed { index, who -> NightChoice(index, who.name, who) } + NightChoice(faces, NOBODY, null)
        CaseSample.look("nightly-$faces") { Nightly(ASK, choices.toPersistentList(), CaseSample.pictures) }
    }

    /** Every second one has a photograph. */
    private fun contact(
        index: Int,
        name: String,
    ) = Contact(ContactId(name.lowercase()), name, avatar = CaseSample.FACE.takeIf { index % TWO == FIRST })

    private companion object {
        const val ASK = "Who was it, if you had to say it tonight?"
        const val NOBODY = "Nobody yet"
        const val FIRST = 0
        const val TWO = 2
        const val FIVE = 5
        const val NINE = 9
    }
}
