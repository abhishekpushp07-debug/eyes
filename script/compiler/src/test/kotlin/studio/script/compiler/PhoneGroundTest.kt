package studio.script.compiler

import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.script.compiler.resolve.lookOn
import studio.script.model.PhoneProfile
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** What a phone does not say about its look it has from the title. Charges are samples. */
@Suppress("MagicNumber")
internal class PhoneGroundTest {
    private val title =
        PhoneProfile(
            owner = "Ash",
            wallpaper = AssetId("sea"),
            tokens = mapOf("accent" to "#8FD3FF", "pin" to "#FFE08A"),
            carrier = "North",
            battery = 40,
            grid = listOf(AppId("chat"), AppId("photos")),
            gestureCoach = false,
        )

    @Test
    fun aPhoneWithoutALookLooksAsTheTitleButForTheNameOfItsOwner() {
        val look = Device(PhoneId("kit"), ContactId("kit")).lookOn(title, "Kit", emptySet())
        assertEquals(
            PhoneProfile(
                "Kit",
                title.wallpaper,
                null,
                true,
                title.tokens,
                "North",
                40,
                title.grid,
                gestureCoach = false,
            ),
            look,
        )
    }

    @Test
    fun whatIsWrittenHoldsEvenWhenItSaysTheSameAsTheDefault() {
        val own = PhoneProfile(battery = 100, gestureCoach = true, tokens = mapOf("accent" to "#FFB59A"))
        val look = device(own).lookOn(title, "Kit", setOf("battery", "gestureCoach", "tokens"))
        assertEquals(listOf("North", "Kit"), listOf(look.carrier, look.owner))
        assertEquals(100, look.battery)
        assertEquals(true, look.gestureCoach)
        assertEquals(mapOf("accent" to "#FFB59A", "pin" to "#FFE08A"), look.tokens)
    }

    @Test
    fun coloursOfADarkTitleDoNotReachALightPhone() {
        val look = device(PhoneProfile(dark = false)).lookOn(title, "Kit", setOf("dark"))
        assertEquals(emptyMap(), look.tokens)
        assertEquals(title.wallpaper, look.wallpaper)
    }

    @Test
    fun thePackHoldsTheWholeLookOfEveryPhone() {
        val own = "profile = { battery = 9, case = \"#B8683C\" }"
        val phones = "[[phone]]\nid = \"ash\"\nowner = \"ash\"\n[[phone]]\nid = \"kit\"\nowner = \"kit\"\n$own\n"
        val rig = PhoneRig()
        rig.create()
        try {
            val table = assertNotNull(PhonesTable.TABLE.of(rig.played(PhoneRig.HOUR, phones).first))
            val looks = table.devices.map { assertNotNull(it.profile) }
            assertEquals(listOf("Ash" to 100, "Kit" to 9), looks.map { it.owner to it.battery })
            assertEquals(listOf("", "#B8683C"), looks.map { it.case })
        } finally {
            rig.delete()
        }
    }

    private fun device(look: PhoneProfile) = Device(PhoneId("kit"), ContactId("kit"), profile = look)
}
