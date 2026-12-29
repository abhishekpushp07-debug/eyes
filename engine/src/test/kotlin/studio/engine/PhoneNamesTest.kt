package studio.engine

import studio.engine.phone.Phones
import studio.engine.phone.nameOf
import studio.engine.phone.on
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.model.Cast
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TypingProfile
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame

@Suppress("MagicNumber") // How fast one man types.
internal class PhoneNamesTest {
    private val plain = sample().first
    private val people = plain.cast.contacts
    private val him = people.first { it.kind == ContactKind.PERSON }
    private val hers = PhoneId("hers")
    private val his = PhoneId("his")
    private val title =
        plain.withPhones(
            Device(hers, people.first().id, names = mapOf(him.id to "Papa")),
            Device(his, him.id),
        )

    @Test
    fun theSameManHasTheNameThatThisPhoneSaved() {
        assertEquals(listOf("Papa", him.name), listOf(hers, his).map { Phones.nameOf(title, it, him.id) })
        assertEquals(listOf("Papa", him.name), listOf(hers, his).map { phone -> title.on(phone).shown(him.id) })
        assertNull(Phones.nameOf(title, hers, ContactId("nobody")))
    }

    /** How he types, what he says when he has nothing to say and his picture belong to him, not to his name. */
    @Test
    fun onlyHisNameIsAnother() {
        val typing = TypingProfile(cps = 2.0, indicator = false)
        val full =
            with(
                him,
            ) { Contact(id, name, listOf("Old"), kind, typing, listOf("Later."), "Enough.", AssetId("face"), 7) }
        val cast = Cast(people.map { if (it.id == him.id) full else it }, title.cast.threads)
        val seen =
            title
                .copy(cast = cast)
                .on(hers)
                .cast.contacts
                .first { it.id == him.id }
        assertEquals("Papa" to listOf("Old", him.name), seen.name to seen.aliases)
        with(seen) {
            val back = Contact(id, him.name, listOf("Old"), kind, typing, brushOffs, exhausted, avatar, colourSeed)
            assertEquals(full, back)
        }
    }

    /** The script goes on calling him what it always called him, and only his name has changed. */
    @Test
    fun theScriptStillFindsHimUnderItsOwnNames() {
        val cast = title.on(hers).cast
        val written = him.aliases + him.name + "Papa"
        assertEquals(listOf(him.id), written.map { cast.resolve(it)?.id }.distinct())
        assertEquals(people.map { it.id }, cast.contacts.map { it.id })
        assertEquals(people - him, cast.contacts.filter { it.id != him.id })
        assertEquals(title.cast.threads, cast.threads)
        assertEquals(
            him.avatar to him.colourSeed,
            cast.contacts.first { it.id == him.id }.let {
                it.avatar to
                    it.colourSeed
            },
        )
    }

    @Test
    fun aPhoneWithoutNamesOfItsOwnShowsTheTitleAsItIs() {
        assertSame(title, title.on(his))
        assertSame(title, title.on(PhoneId("lost")))
        assertSame(plain, plain.on(hers))
    }

    private fun TitlePack.shown(who: ContactId): String = cast.contacts.first { it.id == who }.name

    private fun TitlePack.withPhones(vararg phones: Device): TitlePack =
        copy(tables = tables + (PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(phones.toList()))))
}
