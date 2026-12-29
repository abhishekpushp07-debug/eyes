package studio.ui.phone.examine

import studio.engine.query.ThreadRow
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactId
import studio.script.model.ContactKind
import studio.script.model.ThreadKind
import studio.script.model.story.Device

/** Fourteen people who wrote in the evening, one minute after the other, and nobody read them. */
@Suppress("MagicNumber") // A date and a clock.
internal object StrangerSample {
    private val evening = StoryInstant(StoryDate(2020, 5, 4), StoryClock(21, 10))
    private val names = listOf("Asha", "Block B, water", "Ravi", "Driver", "Mohalla group", "Bank", "Nanu")
    private val said =
        listOf(
            "Kahan ho?",
            "Kal 6 se 9 paani nahi aayega. Balti bhar ke rakhna, tanki khaali hai",
            "Call kar lena",
            "2 missed calls",
        )

    private val title =
        TitleManifest(TitleId("sample"), "sample", "1.0.0", 1, emptyList()).let { manifest ->
            val cast = Cast(listOf(Contact(ContactId("me"), "Me", kind = ContactKind.ME)), emptyList())
            TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        }

    fun row(
        number: Int,
        unread: Int = 1,
    ) = ThreadRow(
        ThreadId("t$number"),
        names[number % names.size],
        ThreadKind.CHAT,
        said[number % said.size],
        unread,
        evening + number.toLong(),
        false,
        null,
    )

    fun phone(
        rows: List<ThreadRow>,
        previews: Boolean = true,
        threads: List<ThreadId> = rows.map { it.id },
    ) = StrangerPhone(title, Device(PhoneId("other"), ContactId("a"), threads), evening + 30L, previews, rows)
}
