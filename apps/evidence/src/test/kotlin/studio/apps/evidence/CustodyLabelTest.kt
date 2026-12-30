package studio.apps.evidence

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.evidence.board.EvidenceBookmarks
import studio.apps.evidence.custody.LabelState
import studio.apps.evidence.custody.custodyLabel
import studio.apps.evidence.custody.mountedLabel
import studio.apps.evidence.detail.DetailActions
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.MountedPinDetail
import studio.engine.director.Pace
import studio.engine.query.Ledgers
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.LexKeys
import studio.script.model.Words
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.PackCodec
import studio.script.model.pack.TitlePack
import studio.script.model.words.P61Words
import studio.testkit.Fixtures
import studio.testkit.VirtualDirector
import studio.ui.kit.LocalStudioLexicon
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.audit.readAloud
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The label on a bag: every hand on its line, and nothing that says where two of them do not meet. */
@Suppress("MagicNumber") // Hours and lines of the sample.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class CustodyLabelTest {
    private val english = Words.of("en")
    private val hours = listOf("22:40", "23:55", "06:10", "09:40", "09:40", "11:05", "13:20", "15:00", "18:35")
    private val hands = listOf("Ona", "Tove", null, "Ona", null, "Tove", "Ona", null, "Tove")

    @Test
    fun everyHandStandsOnItsLineWithDayAndMinute() =
        shown(label(4)) { view, _ ->
            val lines = view.shellNodes().map { it.spoken() }.filter { "Until" in it }
            assertEquals(4, lines.size)
            assertEquals("1 Mar 2031, 22:40, Front desk. Taken by: Ona. Until: 23:55", lines.first())
            assertTrue(lines[2].startsWith("2 Mar 2031, 06:10"), lines[2])
            assertEquals(1, lines.count { "you cannot read it yet" in it }, "He knows two of the three")
            assertTrue(view.shellNodes().none { it.press() != null }, "Nobody asks")
        }

    /** Whoever sees the nine lines sees that two scrawls are one hand and the third is another. */
    @Test
    fun theEarKnowsAHandAgainToo() =
        shown(label(9)) { view, _ ->
            val heard = view.shellNodes().map { it.spoken() }.filter { "Until" in it }
            val hands = heard.mapNotNull { line -> Regex("Signature \\d").find(line)?.value }
            assertEquals(listOf("Signature 3", "Signature 2", "Signature 2"), hands)
        }

    @Test
    fun heTakesTheSpaceBetweenTwoLinesAndSaysSo() =
        shown(label(4, asked = true)) { view, sent ->
            assertEquals(
                listOf("Between 22:40 and 23:55", "Between 23:55 and 06:10", "Between 06:10 and 09:40"),
                view.shellNodes().map { it.spoken() }.filter { it.startsWith("Between") },
            )
            view.press("Between 23:55 and 06:10")
            view.press("Between 06:10 and 09:40")
            val marked = view.shellNodes().filter { it.config.getOrNull(SemanticsProperties.Selected) == true }
            assertEquals(listOf("Between 06:10 and 09:40"), marked.map { it.spoken() }, "There is only one bracket")
            view.press(english.text(LexKeys.EVIDENCE_USE))
            assertEquals(emptyList(), sent, "He is asked once more")
            view.settleShell(PROMPT_FRAMES)
            view.press(english.text(LexKeys.DECISION_CONFIRM))
            assertEquals(listOf(stretch("06:10", "09:40")), sent)
        }

    @Test
    fun aQuestionSilencesNoLine() =
        shown(label(4, asked = true)) { view, _ ->
            val heard = view.readAloud()
            assertEquals(4, heard.count { "Until" in it }, "$heard")
            assertEquals(3, heard.count { it.startsWith("Between") }, "$heard")
        }

    @Test
    fun aSecondTouchLetsGoAndNothingLiesInsideOneMinute() =
        shown(label(5, asked = true)) { view, _ ->
            assertTrue(view.shellNodes().none { it.spoken() == "Between 09:40 and 09:40" })
            repeat(2) { view.press("Between 23:55 and 06:10") }
            assertTrue(view.shellNodes().none { it.spoken() == english.text(LexKeys.EVIDENCE_USE) })
        }

    /** The second episode of `p61`: a bag, its label, and somebody who asks when nobody had it. */
    @Test
    fun itHangsOnTheThingInTheStory() =
        story().use { run ->
            val owner = run.director
            val glove = PinId("P01")
            val label = assertNotNull(LabelState.of(owner, glove))
            assertEquals("Bag 31", label.name)
            assertEquals(5, label.page.lines.size)
            assertNull(LabelState.of(owner, PinId("P99")))
            val nobody = stretch("08:05", "12:45")
            assertEquals(nobody, label.between(1))
            val pin = sampleInventory(1).single().copy(key = glove.value)
            val links = EvidenceActions(bookmarks = notes(owner))
            withShell({ dressed { MountedPinDetail(pin, DetailActions({}), links, null) } }) { view ->
                assertTrue(view.shellNodes().any { "From the counter" in it.spoken() })
                assertTrue(view.shellNodes().any { it.spoken() == "Between 08:05 and 12:45" })
            }
            assertTrue(Ledgers.name(owner, owner.state.value, nobody) { error("It is the answer") })
            run.advanceUntilIdle()
            val after = assertNotNull(LabelState.of(owner, glove), "It stays on the bag")
            assertEquals(label.page, after.page)
            assertNull(after.asked)
        }

    /** Somebody rings him up. The bag lies there as he left it, the phone still asks, and his yes waits for the story. */
    @Test
    fun aShortAbsenceTakesNoQuestionBack() =
        story().use { run ->
            val owner = run.director
            withShell({ dressed { mountedLabel(EvidenceActions(bookmarks = notes(owner)), PinId("P01")) } }) { view ->
                view.press("Between 08:05 and 12:45")
                view.press(english.text(LexKeys.EVIDENCE_USE))
                view.settleShell(PROMPT_FRAMES)
                val yes = english.text(LexKeys.DECISION_CONFIRM)
                val focus = view.shellNodes().single { it.spoken() == yes }.id
                owner.intent(Intent.Pause)
                run.advanceUntilIdle()
                view.settleShell(PROMPT_FRAMES)
                assertEquals(focus, view.shellNodes().single { it.spoken() == yes }.id, "A reader stands on it")
                view.press(yes)
                assertNotNull(owner.state.value.interaction)
                owner.intent(Intent.Resume)
                run.advanceUntilIdle()
                view.settleShell()
                run.advanceUntilIdle()
                assertNull(
                    assertNotNull(LabelState.of(owner, PinId("P01"))).asked,
                    "The story has not heard his answer",
                )
            }
        }

    private fun notes(owner: TitleSession) = EvidenceBookmarks(owner, title.manifest)

    @Test
    fun twoFourAndNineLines() {
        val tall = ShotConfig.PhoneTall
        for (config in listOf(tall, tall.copy(dark = true), ShotConfig.PhoneSmall.copy(fontScale = 1.5f))) {
            for (count in listOf(2, 4, 9)) Shot.capture("custody-$count", config) { sheet(count, config.dark) }
        }
    }

    /** No name is broken in the middle, and no hand runs off the paper. [ShotConfig] knows no letters of this size. */
    @Test
    fun atDoubleLettersEveryHandStaysOnThePaper() =
        Shot.capture("custody-double", ShotConfig.PhoneSmall) {
            CompositionLocalProvider(
                LocalDensity provides Density(LocalDensity.current.density, 2f),
            ) { sheet(4, dark = false) }
        }

    @Composable
    private fun sheet(
        count: Int,
        dark: Boolean,
    ) = StudioTheme(dark = dark) {
        dressed {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Studio.colors.surface0)
                    .verticalScroll(rememberScrollState())
                    .padding(Studio.dimens.space16),
                Arrangement.spacedBy(Studio.dimens.space12),
            ) {
                custodyLabel(label(count, asked = count == 4), marked = 1, {}) {}
            }
        }
    }

    @Composable
    private fun dressed(content: @Composable () -> Unit) {
        CompositionLocalProvider(LocalStudioLexicon provides english, content = content)
    }

    private fun shown(
        label: LabelState,
        look: (ComposeView, List<Target.Time>) -> Unit,
    ) {
        val sent = mutableListOf<Target.Time>()
        var marked by mutableStateOf<Int?>(null)
        withShell({ StudioTheme { dressed { custodyLabel(label, marked, { marked = it }) { sent += it } } } }) {
            look(it, sent)
        }
    }

    private fun ComposeView.press(label: String) {
        assertTrue(checkNotNull(shellNodes().first { it.spoken() == label }.press())(), label)
        settleShell()
    }

    private fun SemanticsNode.press() = config.getOrNull(SemanticsActions.OnClick)?.action

    /** What a screen reader says for it, everything inside it included. */
    private fun SemanticsNode.spoken(): String {
        val own = config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return (own + config.getOrNull(SemanticsProperties.Text).orEmpty()).joinToString(" ")
    }

    private fun stretch(
        from: String,
        to: String,
    ) = Target.Time(clock(from), clock(to))

    private fun clock(hour: String): StoryClock = checkNotNull(StoryClock.parse(hour).getOrNull())

    private fun label(
        count: Int,
        asked: Boolean = false,
    ): LabelState {
        val lines =
            List(count) { index ->
                val day = StoryDate(2031, 3, if (index < 2) 1 else 2)
                val hand = hands[index]
                val cells =
                    listOf(
                        Ledgers.Cell(if (index % 2 == 0) "Front desk" else "Cupboard behind the stairs"),
                        if (hand == null) Ledgers.Cell(null, index % 3) else Ledgers.Cell(hand),
                        Ledgers.Cell(hours.getOrElse(index.inc()) { "still here" }),
                    )
                Ledgers.Line(StoryInstant(day, clock(hours[index])), cells.toPersistentList())
            }
        val between = hours.take(count).zipWithNext(::stretch).filter { it.from != it.to }
        return LabelState(
            "Bag 31",
            Ledgers.Page(listOf("Taken by", "Until").toPersistentList(), lines.toPersistentList()),
            if (asked) Ledgers.Gaps(0, AssetId("bag"), between.toPersistentList()) else null,
        )
    }

    private val title by lazy {
        checkNotNull(TitlePack.decode(Fixtures.bytes("build/titles/p61/title.pack")).getOrNull())
    }

    private fun story(): VirtualDirector<TitleSession, SessionState> {
        val pack = checkNotNull(PackCodec.V1.decode(Fixtures.bytes("build/titles/p61/s1/e02.pack")).getOrNull())
        return VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, clock, dispatcher = dispatcher)
            },
            { it.state },
        ).also { run ->
            run.advanceUntilIdle()
            run.director.intent(Intent.SetPace(Pace.INSTANT))
            run.director.intent(Intent.Unlock())
            run.director.intent(Intent.Focus(OpContext.InThread(ThreadId("harm"))))
            run.advanceUntilIdle()
            repeat(SENDS) {
                run.director.intent(Intent.Play(Input.Send))
                run.advanceUntilIdle()
            }
        }
    }

    private companion object {
        const val PROMPT_FRAMES = 40

        /** What she writes before she is asked. */
        const val SENDS = 2
    }
}
