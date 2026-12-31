package studio.ui.phone

import android.view.View
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.launch
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.phone.Phones
import studio.engine.query.InteractionView
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.Lexicon
import studio.kernel.StoryInstant
import studio.script.model.Words
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.story.PhonesTable
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.ThreePhones.Companion.SETTLE
import studio.ui.phone.phone.HandOverPlay
import studio.ui.phone.phone.PhoneTurn
import studio.ui.phone.phone.handOver
import studio.ui.phone.phone.phoneName
import studio.ui.phone.plugin.PlaybackServices
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneInstallation
import studio.ui.phone.shell.PhoneLook
import studio.ui.phone.shell.StoryPhone
import studio.ui.phone.shell.look
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** What a player hears who does not see the change. Frames of 16 ms are counted. */
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w360dp-h640dp-mdpi")
internal class HandOverVoiceTest {
    private var title = checkNotNull(TitlePack.decode(Fixtures.bytes("$THREE/title.pack")).getOrNull())
    private val episodes =
        listOf("e01", "e02").map { checkNotNull(PackCodec.V1.decode(Fixtures.bytes("$THREE/s1/$it.pack")).getOrNull()) }
    private val words = Words.of(null)

    @Test
    fun everyChangeOfTheSeasonIsSaidInItsOwnWords() {
        val hour =
            listOf(
                // So Kit is saved on Ash's phone, and the player knows no other name yet. Nell has saved nobody.
                "This is Kit from the shop's phone. It is 09:10.",
                // Only who said yes has held Kit's phone, and then Ash's is taken up again.
                "This is Ash's phone. It is 09:12.",
                "This is Nell's phone. It is 09:10. The clock went back. 2 messages came.",
                "This is Nell's phone. It is 09:30.",
                "This is Kit's phone. It is 09:35. One message came.",
            )
        val night =
            listOf(
                "This is Ash's phone. It is 00:10. 4 messages came.",
                "This is Nell's phone. It is 06:30.",
            )
        assertEquals(listOf(hour, night), season(episodes) { it })
    }

    /** In the second episode alone nobody has spoken of Ash before his phone is there. */
    @Test
    fun nobodyIsNamedWhomTheStoryHasNotShown() {
        val (_, night) = season(episodes) { Social.Past.None }
        assertEquals("This is another phone. It is 00:10. 4 messages came.", night.first())
        assertEquals("This is Nell's phone. It is 06:30.", night.last())
    }

    /** A question that no app asks stands under the name of the phone. In the second episode alone Ash is a stranger. */
    @Test
    fun aQuestionNamesThePhoneByAnOwnerHeHasMetAndByNobodyElse() {
        fun night(
            words: Lexicon,
            known: (Social.Past) -> Social.Past,
        ) = season(
            episodes,
            { frame, past, _ ->
                val phone = Phones.inHand(frame)?.phone
                val held =
                    PhonesTable.TABLE
                        .of(title)
                        ?.devices
                        ?.single { it.id == phone }
                        ?.look(title)
                        ?.title
                words.phoneName(title, checkNotNull(held), frame, past)
            },
            known,
        ).last()
        assertEquals(listOf("Ash’s phone", "Nell’s phone"), night(words) { it })
        assertEquals(listOf("Phone", "Nell’s phone"), night(words) { Social.Past.None })
        assertEquals(listOf("Ash ka phone", "Nell ka phone"), night(Words.of("hi-Latn")) { it })
        assertEquals("फ़ोन", night(Words.of("hi")) { Social.Past.None }.first())
    }

    /**
     * Ash has saved Kit as somebody whom he does not answer. That is the only name that has stood before the player when he
     * takes up Kit's phone, and the cast knows another one.
     */
    @Test
    fun aPhoneIsCalledByTheNameThatThePhoneBeforeItHasSaved() {
        val saved = "Do not answer"
        val (ash, kit, nell) = checkNotNull(PhonesTable.TABLE.of(title)).devices
        title = title.with(listOf(ash.copy(names = mapOf(kit.owner to saved)), kit, nell))
        val held = checkNotNull(kit.look(title).title)
        val voice = season(episodes) { it }.first()
        val dialog = season(episodes, { frame, past, _ -> words.phoneName(title, held, frame, past) }) { it }.first()
        assertEquals("This is $saved's phone. It is 09:10." to "$saved’s phone", voice.first() to dialog.first())
    }

    /** Kit has written on the evening before, and tonight nobody has said a word yet when he finds Kit's phone in his hand. */
    @Test
    fun whomHeMetOnTheEveningBeforeHeKnowsTonight() =
        OpeningSlot(title, *episodes.toTypedArray()).use { slot ->
            val session = slot.open()
            slot.timer.advance(NOW)
            slot.episode(session, episodes.first()) { _, _ -> "" }
            session.intent(Intent.StartEpisode(episodes.last().header.episode))
            slot.timer.advance(NOW)
            val phone = PhoneInstallation(session, title, Plugins(emptyList(), listOf(Bare)), slot.timer.clock) { Bare }
            withShell({ StudioTheme { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                slot.timer.advance(NOW)
                view.settleShell(READER)
                assertEquals(listOf("This is Kit's phone. It is 23:40."), view.reads())
            }
        }

    @Test
    fun oneLineIsHeardInTheDarkAndADoubleTapWhereItStandsTakesThePhone() =
        changed(reduced = false) { time, view ->
            val heard = (1..WHOLE).firstOrNull { view.settleShell(1).let { told() == 1 } }
            assertTrue(assertNotNull(heard) < RAISED, "Frame $heard")
            assertFalse(view.shellNodes().any { "Unlock" in view.actions(it) }, "It is not there yet")
            repeat(WHOLE) {
                view.settleShell(1)
                assertEquals(listOf(LINE), view.reads(), "Frame $it")
            }
            assertEquals(1, told())
            take(time, view)
        }

    @Test
    fun withReducedMotionTheLineComesAtOnce() =
        changed(reduced = true) { time, view ->
            view.settleShell(READER)
            assertEquals(1, told())
            assertEquals(listOf(LINE), view.reads())
            take(time, view)
        }

    /** He begins, or comes back to a lock. Nothing changes hands, so only the phone itself can tell him whose it is. */
    @Test
    fun aLockedPhoneThatHeFindsInHisHandSaysWhoseItIsWhereItIsUnlocked() {
        enableAccessibility(touchExploration = true)
        val rig = ThreePhones()
        rig.onPhone(rig.devices.first().id, rig.his()) { time, view ->
            time.readsThePast(view)
            repeat(WHOLE) {
                view.settleShell(1)
                assertEquals(listOf(HIS), view.reads(), "Frame $it")
            }
            assertEquals(1, told())
            assertEquals(emptyList(), panes(), "It is said once")
            take(time, view, HIS)
        }
    }

    /** He comes back within the hour, or out of the settings, and the page stands where he left it. */
    @Test
    fun anOpenPhoneThatHeFindsInHisHandSaysItAsThePageComes() {
        enableAccessibility(touchExploration = true)
        val rig = ThreePhones()
        rig.onPhone(rig.devices.first().id, rig.his(), before = { time -> time.unlock() }) { time, view ->
            time.readsThePast(view)
            assertEquals(listOf(HIS), panes())
            assertEquals(0, told(), "The focus is his")
            time.advanceUntilIdle()
            view.settleShell(WHOLE)
            assertEquals(1, told(), "The change is said")
            assertEquals(listOf(HIS), panes(), "And only as a change")
            assertEquals(1, view.reads().size)
        }
    }

    /** After hours the page of what he missed stands before the phone, and the way in is there. So the line is there too. */
    @Test
    fun afterHoursItIsSaidOnThePageOfWhatHeMissed() {
        enableAccessibility(touchExploration = true)
        val rig = ThreePhones()
        val hours = { time: VirtualDirector<TitleSession, SessionState> ->
            time.unlock()
            time.director.intent(Intent.Pause)
            time.advance(HOURS)
            time.director.intent(Intent.Resume)
            time.advance(1)
            assertEquals(
                true,
                time.director.state.value.director.recap
                    ?.page,
            )
        }
        rig.onPhone(rig.devices.first().id, rig.his(), before = hours) { time, view ->
            time.readsThePast(view)
            view.settleShell(WHOLE)
            assertEquals(1 to emptyList<String>(), told() to panes())
        }
    }

    /** The same when Android has ended the app in the meantime, and the page comes from the disk. */
    @Test
    fun afterANightItIsSaidOnThePageOfWhatHeMissed() {
        enableAccessibility(touchExploration = true)
        title = title.with(checkNotNull(PhonesTable.TABLE.of(title)).devices.map { it.copy(owner = ContactId("me")) })
        OpeningSlot(title, *episodes.toTypedArray()).use { slot ->
            val evening = slot.open()
            slot.timer.advanceUntilIdle()
            evening.intent(
                Intent.Unlock(
                    evening.state.value.director.notices
                        .lastOrNull(),
                ),
            )
            slot.timer.advanceUntilIdle()
            slot.flush(evening)
            slot.release(evening)
            slot.timer.advance(HOURS)
            val session = slot.open()
            assertNotNull(session.state.value.restoredRecap)
            val phone = PhoneInstallation(session, title, Plugins(emptyList(), listOf(Bare)), slot.timer.clock) { Bare }
            withShell({ StudioTheme { StoryPhone(phone, { null }, {}, {}) } }) { view ->
                slot.timer.advance(NOW)
                view.settleShell(WHOLE)
                assertEquals(1 to emptyList<String>(), told() to panes())
            }
        }
    }

    /** The evenings before are read while the phone already changes hands. What the change says is not taken back. */
    @Test
    fun whatIsFoundLateDoesNotTakeThePlaceOfAChange() {
        val look = PhoneLook(Color.Blue)
        for (open in listOf(false, true)) {
            val play = HandOverPlay(PhoneTurn(0, look, null))
            play.follow(PhoneTurn(1, look, null), reduced = false) { "Changed" }
            play.finds(open) { "Found" }
            assertEquals("Changed" to null, play.line to play.found)
        }
    }

    @Test
    fun aStrangersPhoneThatHeFindsInHisHandNamesNobody() {
        enableAccessibility(touchExploration = true)
        for (open in listOf(false, true)) {
            val rig = ThreePhones()
            rig.onPhone(rig.devices[1].id, before = { if (open) it.unlock() }) { time, view ->
                time.readsThePast(view)
                assertEquals(emptyList(), view.reads())
                assertEquals(0 to emptyList<String>(), told() to panes())
            }
        }
    }

    private fun ThreePhones.his() = title.with(devices.map { it.copy(owner = ContactId("player")) })

    private fun VirtualDirector<TitleSession, SessionState>.unlock() {
        director.intent(
            Intent.Unlock(
                director.state.value.director.notices
                    .lastOrNull(),
            ),
        )
        advance(1)
    }

    /** Whom he met on the evenings before is read from the disc, and only then the phone knows whose name it may say. */
    private fun VirtualDirector<TitleSession, SessionState>.readsThePast(view: ComposeView) {
        advance(0)
        view.settleShell(READER)
    }

    /** The names of the pages that a reader hears because they came. */
    private fun panes(): List<String> =
        shadowOf(RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java))
            .sentAccessibilityEvents
            .filter { it.contentChangeTypes and (PANE_CAME or PANE_CHANGED) != 0 }
            .flatMap { it.text }
            .map(CharSequence::toString)

    private fun take(
        time: VirtualDirector<TitleSession, SessionState>,
        view: ComposeView,
        line: String = LINE,
    ) {
        val place = view.shellNodes().single { it.says(line) }
        assertEquals(listOf("Unlock"), view.actions(place))
        val reader = view.getChildAt(0).accessibilityNodeProvider
        assertTrue(assertNotNull(reader.createAccessibilityNodeInfo(place.id)).isFocused)
        assertTrue(reader.performAction(place.id, AccessibilityNodeInfo.ACTION_CLICK, null))
        time.advance(1)
        view.settleShell(SETTLE)
        assertFalse(time.director.state.value.director.locked)
        assertEquals(emptyList(), view.shellNodes().filter { it.says(line) })
        assertEquals(1, told())
    }

    /** From here on every event counts. */
    private fun changed(
        reduced: Boolean,
        check: (VirtualDirector<TitleSession, SessionState>, ComposeView) -> Unit,
    ) {
        enableAccessibility(touchExploration = true)
        val rig = ThreePhones()
        rig.onPhone(rig.devices.first().id, reduced = reduced) { time, view ->
            time.open(view, "Are you coming?")
            before += told()
            time.advanceUntilIdle()
            check(time, view)
        }
    }

    private var before = 0

    /** How often a reader was sent to a place, and so read it out. The view around it reports itself too, without a word. */
    private fun told(): Int {
        val manager = RuntimeEnvironment.getApplication().getSystemService(AccessibilityManager::class.java)
        val sent =
            shadowOf(manager).sentAccessibilityEvents.filter {
                it.eventType ==
                    AccessibilityEvent.TYPE_VIEW_FOCUSED
            }
        return sent.count { it.className == View::class.java.name } - before
    }

    /** Everything that speaks without being asked, once for each reason: it has the focus, or it would announce itself. */
    private fun ComposeView.reads(): List<String> =
        shellNodes().flatMap { node ->
            val focused = node.config.getOrNull(SemanticsProperties.Focused) == true
            val announced =
                listOf(SemanticsProperties.LiveRegion, SemanticsProperties.PaneTitle).count {
                    it in
                        node.config
                }
            val name = node.config.getOrNull(SemanticsProperties.PaneTitle)
            List(announced + if (focused) 1 else 0) {
                name
                    ?: node.config[SemanticsProperties.ContentDescription].single()
            }
        }

    private fun ComposeView.actions(node: SemanticsNode): List<String> =
        getChildAt(0)
            .accessibilityNodeProvider
            .createAccessibilityNodeInfo(node.id)
            ?.actionList
            .orEmpty()
            .filter { it.id == AccessibilityNodeInfo.ACTION_CLICK }
            .map { it.label.toString() }

    /** Both episodes with the first reply each time. The line of each change, as it is said the moment the phone is there. */
    private fun season(
        packs: List<EpisodePack>,
        say: (SessionState, Social.Past, StoryInstant?) -> String = { frame, past, hour ->
            words.handOver(title, frame, past, hour)
        },
        known: (Social.Past) -> Social.Past,
    ): List<List<String>> =
        OpeningSlot(title, *packs.toTypedArray()).use { slot ->
            val session = slot.open()
            packs.map { pack ->
                if (pack.header.episode > FIRST) session.intent(Intent.StartEpisode(pack.header.episode))
                var past = Social.Past.None
                slot.timer.advance(NOW)
                slot.timer.scope.launch { past = Social.past(session) }
                slot.timer.advance(NOW)
                slot.episode(session, pack) { frame, hour -> say(frame, known(past), hour) }
            }
        }

    private fun OpeningSlot.episode(
        session: TitleSession,
        pack: EpisodePack,
        say: (SessionState, StoryInstant?) -> String,
    ): List<String> {
        val lines = mutableListOf<String>()
        var last = session.state.value
        timer
            .observe(session.state) { frame ->
                if (frame.episode == last.episode && Phones.inHand(frame)?.since != Phones.inHand(last)?.since) {
                    lines += say(frame, last.view.storyClock)
                }
                last = frame
            }.also { listening ->
                repeat(STEPS) {
                    timer.advanceUntilIdle()
                    if (session.state.value.status != SessionStatus.EPISODE_ENDED) session.step(pack)
                }
                listening.cancel()
            }
        assertEquals(SessionStatus.EPISODE_ENDED, session.state.value.status)
        return lines
    }

    /** Whatever the story waits for: a hand on the lock, a look at a chat, a reply or the right message. */
    private fun TitleSession.step(pack: EpisodePack) {
        val frame = state.value
        val director = frame.director
        val question = frame.view.interaction
        when {
            director.locked -> intent(Intent.Unlock(director.notices.lastOrNull()))
            director.mode == DirectorMode.WAITING_FOCUS -> intent(Intent.Focus(director.notices.last().context))
            director.ready != null -> intent(Intent.Play(Input.Send))
            question != null -> intent(Intent.Play(frame.answer(pack, question)))
        }
    }

    private fun SessionState.answer(
        pack: EpisodePack,
        question: InteractionView,
    ): Input {
        question.options.firstOrNull()?.let { return Input.Choose(question.index, it.index) }
        val right = pack.interactions[question.index].options.first { it.result == ChoiceResult.RIGHT }
        val message = right.targets.first() as Target.Message
        val row = view.items(OpContext.InThread(message.thread)).first { message.fragment in it.toString() }
        return Input.Submit(question.index, message.thread, row.seq)
    }

    /** A phone without apps, tools and pictures. */
    private object Bare : PlaybackServices, SurfacePlugin {
        override val kind = "card"

        override fun close() = Unit

        @Composable
        override fun Surface(
            request: SurfaceRequest,
            host: SurfaceHost<Target>,
        ) = Unit
    }

    private companion object {
        const val THREE = "build/titles/three"
        const val LINE = "This is another phone. It is 09:05. One message came."
        const val HIS = "This is your own phone. It is 09:00."
        const val PANE_CAME = AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_APPEARED
        const val PANE_CHANGED = AccessibilityEvent.CONTENT_CHANGE_TYPE_PANE_TITLE
        const val FIRST = 1
        const val NOW = 0L
        const val HOURS = 20 * 3_600_000L
        const val STEPS = 60

        // The phone is raised from 1500 ms on and held at 2400 ms. A reader learns of a new place within 100 ms.
        const val RAISED = 93
        const val WHOLE = 160
        const val READER = 30
    }
}
