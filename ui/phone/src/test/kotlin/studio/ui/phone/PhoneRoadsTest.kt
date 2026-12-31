package studio.ui.phone

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.core.graphics.blue
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.graphics.green
import androidx.core.graphics.red
import androidx.core.view.WindowCompat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import studio.engine.phone.Phones
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.Lexicon
import studio.kernel.PhoneId
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.StoryEvents
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.ThreePhones.Companion.SETTLE
import studio.ui.phone.notify.NoticeKind
import studio.ui.phone.notify.NoticeSound
import studio.ui.phone.notify.Ringer
import studio.ui.phone.notify.Situation
import studio.ui.phone.notify.token
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides
import studio.ui.phone.shell.look
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Roads to another phone that lead past something he had open, or past a colour, a name or a phone that is not plain. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PhoneRoadsTest {
    private val rig = ThreePhones()

    /** He reads what came while the story takes the phone out of his hand. The next one has the same lock screen for him as for anybody. */
    @Test
    fun theShadeOfThePhoneHeLaidDownDoesNotLieOverTheNextOne() {
        val (without, with) =
            listOf(false, true).map { shade ->
                lateinit var seen: Pair<List<String>, IntArray>
                changed(shade) { time, view ->
                    assertTrue(time.director.state.value.director.locked)
                    seen = view.shellText() to view.points()
                }
                seen
            }
        assertEquals(without.first, with.first)
        val other = without.second.indices.count { without.second[it] != with.second[it] }
        assertEquals(0, other, "$other of ${with.second.size} points are not of the lock screen")
    }

    /** From the conversation on Ash's phone to the lock screen of Kit's. */
    private fun changed(
        shade: Boolean = false,
        title: TitlePack = rig.title,
        words: Lexicon = Words.of(null),
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) = rig.also { it.words = words }.onPhone(rig.devices.first().id, title) { time, view ->
        view.leave(time, shade)
        check(time, view)
    }

    private fun ComposeView.leave(
        time: VirtualDirector<TitleSession, SessionState>,
        shade: Boolean = false,
    ) {
        time.open(this, "Are you coming?")
        if (shade) {
            val actions = shellNodes().flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
            assertTrue(actions.single { it.label == "Notifications" }.action())
            settleShell(SETTLE)
        }
        time.next(this)
    }

    /** He looks at the conversation, the story goes on, and another phone comes up. */
    private fun VirtualDirector<TitleSession, SessionState>.next(view: ComposeView) {
        director.intent(Intent.Focus(chat))
        advanceUntilIdle()
        view.settleShell(WHOLE)
    }

    private fun ComposeView.points(): IntArray {
        val picture = pixels()
        return IntArray(width * height).also { picture.getPixels(it, 0, width, 0, 0, width, height) }
    }

    /** A phone that has no colour in the file gets one that nobody else has, whatever the others have chosen. */
    @Test
    fun aColourThatOnePhoneHasChosenIsGivenToNoOther() {
        val plain = List(6) { Device(PhoneId("p$it"), sender, emptyList()) }
        val six = plain.map { it.look(rig.title.with(plain)).case }
        for ((who, chooser) in plain.withIndex()) {
            for (colour in six) {
                val case = "#%06X".format(colour.toArgb() and 0xFFFFFF)
                val phones = plain.toMutableList().also { it[who] = chooser.copy(profile = PhoneProfile(case = case)) }
                val cases = phones.map { it.look(rig.title.with(phones)).case }
                assertEquals(cases.distinct(), cases, "Phone $who has chosen $case")
            }
        }
    }

    /** Whoever wrote on both phones stands on each lock under the name that is saved there, also right after the change. */
    @Test
    fun theLockOfTheNextPhoneCallsPeopleWhatThisPhoneCallsThem() {
        val names = listOf("Aunt Jo", "Little Jo", "Jo")
        val title =
            rig.title.with(
                rig.devices.zip(names) { device, name -> device.copy(names = mapOf(sender to name)) },
            )
        changed(title = title) { _, view ->
            val words = view.shellNodes()
            assertTrue(words.any { it.says("Little Jo") }, "Nobody is called Little Jo")
            assertFalse(words.any { it.says("Aunt Jo") }, "Somebody still has the name of the other phone")
        }
    }

    /** The lock has a picture of its own that moves with the hand, and the home screen has the other one. */
    @Test
    fun eachLockHasThePictureOfItsOwnPhoneAndItsOwnMovement() {
        fun plain(colour: Int) = createBitmap(1, 1).apply { setPixel(0, 0, colour) }.asImageBitmap()
        val sets: @Composable (PhoneProfile) -> PhoneSet = { look ->
            val own = rig.set(look)
            remember(look, own) {
                val colour = if (look.owner == "Ash") Red else Green
                val picture = plain(colour)
                // What the hand does to it is drawn as a white border here.
                val moved =
                    Modifier.drawWithContent {
                        drawContent().also { drawRect(White, size = Size(BORDER.toFloat(), size.height)) }
                    }
                PhoneSet(own.home, own.cues, { picture }, moved)
            }
        }
        rig.also { it.sets = sets }.onPhone(rig.devices.first().id) { time, view ->
            view.lock(red = true)
            view.leave(time)
            view.lock(red = false)
            time.open(view, "I am here")
            view.press("Home")
            view.settleShell(SETTLE)
            val home = view.pixels()[MIDDLE, LOW]
            assertFalse(home.red == 0 && home.blue == 0, "The lock's picture stands on the home screen")
        }
    }

    private fun ComposeView.lock(red: Boolean) {
        val (middle, side) = pixels().let { it[MIDDLE, LOW] to it[BORDER / 2, LOW] }
        assertEquals(listOf(red, !red, false), listOf(middle.red, middle.green, middle.blue).map { it > 0 }, "$red")
        assertTrue(side.red == side.green && side.green == side.blue && side.red > 0, "It does not move")
    }

    /** Hour and charge of the system stand on the wall of the phone in the hand, light on a dark one and dark on a light one. */
    @Test
    fun theSignsOfTheSystemAreReadOnEachPhone() {
        fun ComposeView.dark(): Boolean {
            val window = (context as ComponentActivity).window
            return WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        }
        rig.onPhone(rig.devices.first().id) { time, view ->
            assertFalse(view.dark())
            view.leave(time)
            assertTrue(view.dark())
        }
    }

    /** Each phone rings with its own tone, and the title has a third one. */
    private val tones: @Composable (PhoneProfile) -> PhoneSet = { look ->
        val own = rig.set(look)
        remember(look, own) {
            val tone = if (look.owner == "Kit") NoticeSound.CHIME else NoticeSound.THUD
            PhoneSet(own.home, ShellCueOverrides(mapOf("notice.direct.locked" to tone.token)), own.lock)
        }
    }

    /** A message that comes while the phone lies there rings as its owner has chosen. */
    @Test
    fun aMessageRingsAsOnThisPhone() =
        rig.also { it.sets = tones }.onPhone(rig.devices.first().id) { time, view ->
            time.open(view, "Are you coming?")
            val tones = listOf(NoticeSound.NOTIFY, NoticeSound.THUD, NoticeSound.CHIME).map { it.token }
            assertEquals(listOf(NoticeSound.THUD.token), rig.heard.filter { it in tones })
        }

    /** The last message of an evening sounds as the phone in the hand sounds. */
    @Test
    fun theLastMessageSoundsAsOnThisPhone() {
        fun last() =
            rig.installation.cues
                ?.notifications
                ?.resolve(NoticeKind.DIRECT, Situation.LOCKED, Ringer.NORMAL)
                ?.sound
        rig.also { it.sets = tones }.onPhone(rig.devices.first().id) { time, view ->
            assertEquals(NoticeSound.THUD, last())
            view.leave(time)
            assertEquals(NoticeSound.CHIME, last())
        }
    }

    /** He takes Ash's phone up a second time. It is still the same phone, with what its tools knew. */
    @Test
    fun aPhoneThatComesBackIsNotANewOne() {
        val turn = SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "ash", "holder" to sender.value))
        val rig =
            ThreePhones(later = {
                listOf(
                    Op.Say(sender, Body.Text("Give it back"), it + 1),
                    Op.Sys(turn, it + 2),
                    Op.Say(
                        sender,
                        Body.Text("Thanks"),
                        it + 2,
                    ),
                )
            })
        rig.onPhone(rig.devices.first().id) { time, view ->
            time.open(view, "Are you coming?")
            time.next(view)
            time.open(view, "I am here")
            time.next(view)
            assertEquals(PhoneId("ash"), Phones.inHand(time.director.state.value)?.phone)
            assertEquals(listOf("Ash", "Kit"), rig.installed.map { it.manifest.phone.owner })
        }
    }

    private companion object {
        const val WHOLE = 170
        const val MIDDLE = 200
        const val LOW = 330
        const val BORDER = 40
        val Red = android.graphics.Color.RED
        val Green = android.graphics.Color.GREEN
        val White = Color.White
    }
}
