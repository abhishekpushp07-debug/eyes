package studio.ui.phone

import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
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
import studio.kernel.StoryInstant
import studio.script.model.PhoneProfile
import studio.script.model.Words
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.testkit.VirtualDirector
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.ThreePhones.Companion.SETTLE
import studio.ui.phone.phone.HandOverPlay
import studio.ui.phone.phone.PhoneTurn
import studio.ui.phone.phone.phoneName
import studio.ui.phone.shell.PhoneLook
import studio.ui.phone.shell.PhoneSet
import studio.ui.phone.shell.ShellCueOverrides
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Roads to another phone that lead past something he had open, or past a colour, a name or a phone that is not plain. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class PhoneVoiceRoadsTest {
    private val rig = ThreePhones()

    /** The reader stands on the line that says whose phone it is, and a double tap there takes it. */
    @Test
    fun aDoubleTapTakesTheNextPhoneAlsoWhenTheShadeWasOpen() {
        enableAccessibility(touchExploration = true)
        changed(shade = true) { time, view ->
            val line = view.shellNodes().single { it.says("This is another phone.") }
            val reader = view.getChildAt(0).accessibilityNodeProvider
            assertTrue(assertNotNull(reader.createAccessibilityNodeInfo(line.id)).isFocused)
            assertTrue(reader.performAction(line.id, AccessibilityNodeInfo.ACTION_CLICK, null), "Unlock does nothing")
            time.advance(1)
            view.settleShell(SETTLE)
            assertFalse(time.director.state.value.director.locked)
        }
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

    /**
     * Where a title has one phone in its file, it may be a phone of ME. The voice says that it is his own, and a question over it
     * may not call him by the name that the script has for him.
     */
    @Test
    fun aQuestionOnHisOwnPhoneSaysThatItIsHisOwn() {
        val me =
            rig.title.cast.contacts
                .single { it.id == player }
        // As the compiler packs a phone that says nothing of its owner's name.
        val own = Device(PhoneId("mine"), me.id, listOf(chat.id), profile = PhoneProfile(me.name))
        rig
            .also {
                it.sets = { PhoneSet({ null }, ShellCueOverrides()) }
            }.onPhone(own.id, rig.title.with(listOf(own))) { _, _ ->
                val his = mapOf(null to "your own phone", "hi-Latn" to "aapka phone", "hi" to "आपका फ़ोन")
                for ((language, words) in his) {
                    val said = Words.of(language).phoneName(rig.installation)
                    assertTrue(words in said.lowercase(), "$language: $said")
                }
            }
    }

    /** Most titles are one phone and never say whose it is. */
    @Test
    fun aQuestionOnAPhoneWithoutAnOwnerSaysJustPhone() =
        rig.onPhone(null, rig.program.title) { _, _ ->
            assertEquals(
                listOf("Phone", "Phone", "फ़ोन"),
                listOf(null, "hi-Latn", "hi").map {
                    Words.of(it).phoneName(rig.installation)
                },
            )
        }

    /** Whose phone it is he hears in the language in which he plays. */
    @Test
    fun theLineIsSaidInHisLanguage() {
        for ((language, line) in mapOf(
            "hi" to "यह दूसरा फ़ोन है। समय 09:05। एक मैसेज आया।",
            "hi-Latn" to "Yeh doosra phone hai. Time 09:05. Ek message aaya.",
        )) {
            changed(
                words = Words.of(language),
            ) { _, view -> assertEquals(1, view.shellNodes().count { it.says(line) }, language) }
        }
    }

    /** The story puts the same phone to sleep once more. Nothing has changed hands, so the line of the change is not said again. */
    @Test
    fun aLaterLockOfTheSamePhoneIsNoChange() {
        val rig = ThreePhones(later = { listOf(Op.Lock("Pause", false), Op.Say(sender, Body.Text("Later"), it + 60)) })
        rig.onPhone(rig.devices.first().id) { time, view ->
            view.leave(time)
            time.open(view, "I am here")
            assertFalse(time.director.state.value.director.locked)
            time.next(view)
            val now = time.director.state.value
            assertTrue(now.director.locked)
            assertEquals(PhoneId("kit"), Phones.inHand(now)?.phone)
            val said =
                view.shellNodes().flatMap {
                    it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            assertEquals(emptyList(), said.filter { "This is" in it })
        }
    }

    /** Before the third phone he has seen only the first: the second came and went in the dark. */
    @Test
    fun theClockWentBackFromThePhoneThatHeSawLast() {
        fun turn(
            row: Int,
            hour: Long,
        ) = PhoneTurn(row, PhoneLook(Color.Blue), StoryInstant(hour))
        val play = HandOverPlay(turn(0, 600))
        val before = mutableListOf<StoryInstant?>()
        for (next in listOf(turn(4, 540), turn(8, 570))) {
            play.follow(next, reduced = false) {
                "".also { _ ->
                    before +=
                        it
                }
            }
        }
        assertEquals(listOf<StoryInstant?>(StoryInstant(600), StoryInstant(600)), before)
    }

    /** From the third change of a sitting on it takes half as long, on the phone and not only on paper. */
    @Test
    fun theThirdChangeIsShorter() {
        val play = HandOverPlay(PhoneTurn(0, PhoneLook(Color.Blue), StoryInstant(600)))
        val took =
            List(4) { at ->
                play.follow(PhoneTurn(at + 1, PhoneLook(Color.Red), StoryInstant(601L + at)), reduced = false) { "" }
                play.state.totalMs.also { play.state = play.state.copy(elapsedMs = it) }
            }
        assertEquals(listOf(took[0], took[0], took[0] / 2, took[0] / 2), took)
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
