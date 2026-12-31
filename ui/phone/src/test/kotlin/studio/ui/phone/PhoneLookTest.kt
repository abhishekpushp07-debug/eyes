package studio.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.session.Intent
import studio.kernel.PhoneId
import studio.script.model.story.Device
import studio.ui.kit.tokens.Sounds
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.ThreePhones.Companion.SETTLE
import studio.ui.phone.notify.NoticeControls
import studio.ui.phone.notify.PlaybackNotices
import studio.ui.phone.shell.LocalPhoneTitle
import studio.ui.phone.shell.look
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.audit.readAloud
import kotlin.math.sqrt
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Hours, places and colours are samples. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PhoneLookTest {
    private val rig = ThreePhones()
    private val devices = rig.devices
    private val heard = rig.heard

    /** Lock, home and one conversation, a column for each phone. */
    @Test
    fun nobodyTakesOnePhoneForAnother() {
        val phones =
            devices.map { device ->
                lateinit var pictures: List<ImageBitmap>
                rig.onPhone(device.id) { time, view ->
                    val charge = "${device.profile?.battery}%"
                    val lock = view.picture()
                    assertEquals(listOf("09:00", "4 Oct 2024"), view.figures())
                    time.open(view, FIRST)
                    val talk = view.picture()
                    assertEquals(listOf("09:00", charge), view.figures().take(2))
                    view.press("Home")
                    view.settleShell(SETTLE)
                    assertEquals(listOf("09:00", charge), view.figures())
                    pictures = listOf(lock, view.picture(), talk)
                }
                pictures
            }
        Shot.capture("three-phones", ShotConfig(3 * 360 + 4 * GAP, 3 * 640 + 4 * GAP)) {
            Row(
                Modifier.fillMaxSize().background(Color.Gray).padding(GAP.dp),
                Arrangement.spacedBy(GAP.dp),
            ) {
                phones.forEach { pictures ->
                    Column(verticalArrangement = Arrangement.spacedBy(GAP.dp)) {
                        pictures.forEach { Image(it, null, Modifier.size(360.dp, 640.dp)) }
                    }
                }
            }
        }
    }

    /** The lock is the first he sees of the other phone. Its wall tells them apart in a glance, and the hour is read on each. */
    @Test
    fun noTwoLockScreensLookAlikeAndTheHourIsReadOnEach() {
        val walls =
            devices.associate { device ->
                lateinit var wall: List<Color>
                rig.onPhone(device.id) { _, view ->
                    val picture = view.pixels()
                    // Beside the clock and between it and the cards, where nothing but the wall is.
                    wall = listOf(100, 160, 330, 420, 500).map { Color(picture.getPixel(20, it)) }
                }
                device.id.value to wall
            }
        for ((one, other) in listOf("ash" to "kit", "ash" to "nana", "kit" to "nana")) {
            val apart = walls.getValue(one).zip(walls.getValue(other)) { a, b -> a.awayFrom(b) }.average()
            assertTrue(apart > 0.1, "$one and $other are ${"%.3f".format(apart)} apart")
        }
        for ((phone, wall) in walls) {
            val read = wall.minOf { 1.05f / (it.luminance() + 0.05f) }
            assertTrue(read >= 4.5f, "White on the wall of $phone: $read")
        }
    }

    /** 0 for the same colour, 1.73 from black to white. */
    private fun Color.awayFrom(other: Color): Double =
        sqrt(listOf(red - other.red, green - other.green, blue - other.blue).sumOf { it.toDouble() * it })

    @Test
    fun allThatIsSeenAndHeardIsOfThePhoneInTheHand() =
        rig.onPhone(devices.first().id) { time, view ->
            assertFalse(view.shellText().any { it.startsWith("Due") })
            time.open(view, FIRST)
            assertContains(view.shellText(), "North")
            heard.clear()
            time.director.intent(Intent.Focus(chat))
            time.advanceUntilIdle()
            view.settleShell(TURN_FRAMES)
            // The click is the last that is heard of the phone that is laid down.
            assertEquals(listOf(Sounds.pin), heard.filter { it in Sounds.all })
            assertContains(view.shellText(), "Due Friday")
            assertEquals(Color(0xFFB8683C).toArgb(), view.pixels().getPixel(1, 639))
            time.open(view, SECOND)
            assertEquals(listOf(Sounds.pin, Sounds.card), heard.filter { it in Sounds.all })
            val words = view.shellText()
            assertTrue(words.containsAll(listOf("Hill", "91%", "accent #ff8a3324")), "$words")
            assertFalse("North" in words)
            view.press("Home")
            view.settleShell(SETTLE)
            val icons = listOf("Ledger", "Files", "Messages")
            assertEquals(icons, view.shellText().filter { it in icons })
        }

    /** A question of the system stands on the phone in the hand, and says no name that the story has kept back. */
    @Test
    fun aDialogOnAStrangersPhoneNamesNobody() =
        rig.onPhone(devices.first().id) { time, view ->
            time.open(view, FIRST)
            time.director.intent(Intent.Focus(chat))
            time.advanceUntilIdle()
            view.settleShell(TURN_FRAMES)
            time.open(view, SECOND)
            time.advanceUntilIdle()
            view.settleShell(SETTLE)
            val words = view.shellText()
            assertContains(words, "Wait")
            assertContains(words, "Phone")
            val heard = words + view.readAloud()
            assertEquals(emptyList(), heard.filter { "Kit" in it || "Ash" in it })
        }

    /** Its clock is its own, also when it stands before the first line of the episode. */
    @Test
    fun aPhoneTakenUpBeforeTheEpisodeBeganShowsItsOwnHour() =
        ThreePhones(opening = 23 * 60 + 51, taken = 23 * 60 + 40).onPhone(devices.first().id) { time, view ->
            assertContains(view.shellText(), "23:51")
            time.open(view, FIRST)
            time.advanceUntilIdle()
            view.settleShell(TURN_FRAMES)
            val state = time.director.state.value
            assertTrue(state.director.locked)
            assertContains(view.shellText(), "23:40")
            assertFalse("23:51" in view.shellText())
            val lock =
                PlaybackNotices(
                    rig.title,
                    state.playback,
                ).advance(state, NoticeControls(state.playback), 0).opening
            assertEquals("23:40", lock?.firstMinute?.clock?.format())
        }

    @Test
    fun aTitleThatIsOnePhoneIsLeftAsItIs() {
        rig.onPhone(null, rig.program.title) { _, view ->
            view.settleShell(SETTLE)
            // The set of the app is not even asked for.
            assertTrue(heard.none { it.startsWith("set") })
            assertNull(rig.installation.cues)
            assertSame(rig.program.title, rig.installation.title)
        }
        val alone = Device(PhoneId("one"), sender, emptyList())
        val single = rig.program.title.with(listOf(alone))
        assertFalse(alone.look(single).edge)
        assertEquals(rig.program.title.manifest.phone, alone.look(single).profile)
    }

    /** The same person stands on each phone under the name that its owner has saved. */
    @Test
    fun everyPhoneCallsHimWhatItsOwnerCallsHim() {
        val names = listOf("Aunt Jo", "Jo from work", "Little Jo")
        val title = rig.title.with(devices.zip(names) { device, name -> device.copy(names = mapOf(sender to name)) })
        for ((device, name) in devices.zip(names)) {
            val saved: @Composable () -> Unit = {
                val people = checkNotNull(LocalPhoneTitle.current).cast.contacts
                BasicText(people.single { it.id == sender }.name)
            }
            rig.onPhone(device.id, title, saved) { time, view ->
                time.open(view, FIRST)
                assertEquals(listOf(name), view.shellText().filter { it in names })
            }
        }
    }

    /** Without a colour in the file each phone still has a case of its own. */
    @Test
    fun aCaseThatNobodyChoseIsStillItsOwn() {
        val plain = List(6) { Device(PhoneId("p$it"), sender, emptyList()) }
        val title = rig.title.with(plain)
        val cases = plain.map { it.look(title).case }
        assertEquals(cases, cases.distinct())
        assertEquals(Color(0xFFB8683C), devices[1].look(rig.title).case)
        assertNotEquals(devices[0].look(rig.title).glow, devices[1].look(rig.title).glow)
    }

    @Test
    fun theSmallButtonHasRoomForAFingerAndMovesNothing() {
        var bars = emptyList<Float>()
        for (button in listOf<(@Composable () -> Unit)?>(null, { BasicText("Lost", Modifier.fillMaxSize()) })) {
            rig.onPhone(devices.first().id, button = button) { time, view ->
                time.open(view, FIRST)
                val hour = view.shellNodes().first { it.text() == "09:00" }.boundsInRoot
                bars = bars + hour.top + hour.bottom
                val place = view.shellNodes().singleOrNull { it.text() == "Lost" }?.boundsInRoot
                assertEquals(button != null, place != null)
                if (place == null) return@onPhone
                assertEquals(listOf(48f, 48f), listOf(place.width, place.height))
                assertEquals(hour.center.y, place.center.y, 1f)
            }
        }
        assertEquals(bars.take(2), bars.drop(2))
    }

    private companion object {
        const val GAP = 16
        const val FIRST = "Are you coming?"
        const val SECOND = "I am here"
        const val TURN_FRAMES = 170
    }
}
