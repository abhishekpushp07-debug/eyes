package studio.ui.phone

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.FlagId
import studio.kernel.StoryInstant
import studio.script.model.ContactKind
import studio.script.model.LockWidgetDef
import studio.script.model.PhoneProfile
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import studio.ui.kit.StudioTheme
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockWidget
import studio.ui.phone.lock.LockWidgets
import studio.ui.phone.lock.WidgetSelection
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.lock.widgetSlot
import studio.ui.phone.notify.SessionNotices
import studio.ui.phone.notify.rememberNoticeTheme
import studio.ui.phone.notify.sessionLock
import studio.ui.phone.shell.PhoneTitle
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Synthetic title events straddle midnight without changing the device clock.
@Suppress("MagicNumber")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MountedWidgetsTest {
    @Test
    fun sameMinuteLeavesTheCountAloneAndAFalseConditionRemovesIt() {
        val countdown = LockWidget.Countdown("Due", StoryInstant(1441L))
        val initial = WidgetSelection(StoryInstant(1439L), listOf(countdown))
        val fields = MutableStateFlow(initial)
        var updates = 0
        val widgets =
            LockWidgets({ key, text -> "$key $text" }) { label, remaining ->
                updates++
                "$label $remaining"
            }
        withShell({
            StudioTheme(arrivalTitle.manifest.phone) {
                val theme = arrivalTheme()
                val rows = remember { widgets.observe(fields) }.collectAsState(emptyList())
                val minute = fields.collectAsState().value.minute
                lockSurface(
                    LockScreen(minute, emptyList()),
                    theme.lock,
                    { widgetSlot(rows, theme.lock.heading.date) },
                ) {}
            }
        }) { view ->
            assertTrue("Due 2" in view.shellText())
            fields.value = initial.copy()
            view.settleShell()
            assertEquals(1, updates)
            fields.value = initial.copy(minute = StoryInstant(1440L))
            view.settleShell()
            assertTrue("Due 1" in view.shellText())
            assertEquals(2, updates)
            fields.value = fields.value.copy(visible = emptyList())
            view.settleShell()
            assertFalse(view.shellText().any { it.startsWith("Due") })
        }
    }

    @Test
    fun compiledMiniTitleProjectsItsWidgetsThroughTheLiveLock() {
        val title = miniWithWidgets()
        val program = locks(title)
        playing(title, program).use { time ->
            val owner = time.director
            val notices = SessionNotices(owner, title, time.clock, time.scope)
            assertFalse(runBlocking { owner.widgetVisible(2).first() })
            owner.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(0L)
            val notice =
                owner.state.value.director.notices
                    .single()
            owner.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val book = PhoneTitle(title)
            withShell({
                StudioTheme(title.manifest.phone) {
                    val theme = rememberNoticeTheme(book) {}
                    sessionLock(notices, theme.lock, theme.earlier, {}) {}
                }
            }) { view ->
                assertTrue("Due 2" in view.shellText())
                assertFalse("Case 7" in view.shellText())
                time.choose(0)
                view.settleShell()
                assertTrue("Due 1" in view.shellText())
                assertFalse("Case 7" in view.shellText())
                time.choose(1)
                view.settleShell()
                assertTrue("Case 7" in view.shellText())
                assertFalse(view.shellText().any { it.startsWith("Due") })
            }
        }
    }

    private val start = arrivalTime(1439)

    private fun miniWithWidgets(): TitlePack {
        val mini = ShellGallery.mini
        val base = mini.manifest
        val countdown = LockWidgetDef("due", condition = "-HIDDEN", deadline = start + 2L)
        val line = LockWidgetDef("case", "7", condition = "HIDDEN")
        val manifest =
            TitleManifest(
                base.id,
                base.name,
                base.version,
                base.engineApi,
                seasons = base.seasons,
                apps = base.apps,
                phone = PhoneProfile(widgets = listOf(countdown, line)),
            )
        val words = mini.lexicon + mapOf("due" to "Due {minutes}", "case" to "Case {value}")
        val packed = mini.copy(manifest = manifest, lexicon = words).encode()
        return checkNotNull(TitlePack.decode(packed).getOrNull())
    }

    private fun locks(title: TitlePack): EpisodePack {
        val source = title.manifest
        val header = PackHeader(source.id, source.seasons.first().id, 1, "Widgets", start.date, "")
        val chat = title.cast.threads.first { it.kind == ThreadKind.CHAT }
        val player =
            title.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val sender = chat.members.first { it != player }
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(chat.id)),
                Op.Say(sender, Body.Text("Before"), start),
                Op.Lock("First", false),
                Op.Ask(0),
                Op.Say(sender, Body.Text("After"), start + 1L),
                Op.Lock("Second", false),
                Op.Ask(1),
                Op.Lock("Third", false),
                Op.Ask(2),
                Op.Lock("Done", true),
            )
        val next = OptionDef("Next")
        val hide = OptionDef("Hide", flags = listOf(FlagId("HIDDEN")))
        val prompts =
            listOf(next, hide, next).map {
                InteractionDef(Presentation.DIALOG, null, Resolution.COMMIT, "Confirm", null, listOf(it))
            }
        return EpisodePack(header, ops, prompts).withHashes()
    }

    private fun playing(
        title: TitlePack,
        program: EpisodePack,
    ): VirtualDirector<TitleSession, SessionState> =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, program, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private fun VirtualDirector<TitleSession, SessionState>.choose(index: Int) {
        director.intent(Intent.Unlock())
        advanceUntilIdle()
        director.intent(Intent.Play(Input.Choose(index, 0)))
        advance(0L)
        val notice =
            director.state.value.director.notices
                .firstOrNull()
        director.intent(Intent.Focus(notice?.context))
        advanceUntilIdle()
    }
}
