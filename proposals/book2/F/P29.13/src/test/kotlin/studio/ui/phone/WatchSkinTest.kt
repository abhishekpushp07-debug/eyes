package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.kernel.AppId
import studio.script.model.WatchAppearance
import studio.script.model.WatchCondition
import studio.script.model.WatchDef
import studio.ui.phone.shell.Overlay
import studio.ui.phone.shell.PhoneAction
import studio.ui.phone.shell.PhoneReducer
import studio.ui.phone.shell.PhoneUiState
import studio.ui.phone.shell.WatchSkin
import studio.ui.phone.shell.WatchSurface

class WatchSkinTest {
    private val mini = WatchAppearance("Mini", "dot", clean = listOf("notes", "clock"))
    private val decorated = WatchSkin.Watched("Mini", "dot")
    private val phone = WatchSurface("Space")
    private val plain = WatchSurface.Frame("Space", null)
    private val marked = WatchSurface.Frame("Mini", "dot")

    private fun evaluate(condition: WatchCondition<() -> Boolean>): Boolean = when (condition) {
        WatchCondition.Always -> true
        is WatchCondition.When -> condition.expression()
    }

    @Test
    fun onlyTheBooleanCrossesFromEvaluationToDrawing() {
        var enabled = false
        val definition = WatchDef(WatchCondition.When { enabled }, mini)
        fun draw(app: String) = WatchSkin.resolve(definition.appearance, app, evaluate(definition.condition))
        for (app in listOf("chat", "notes", "clock")) assertSame(WatchSkin.Plain, draw(app))
        enabled = true
        assertEquals(decorated, draw("chat"))
        assertSame(WatchSkin.Plain, draw("notes"))
        assertEquals(decorated, draw("chat"))
        enabled = false
        assertSame(WatchSkin.Plain, draw("chat"))
    }

    @Test
    fun alwaysStillExcludesExactlyTheDeclaredApps() {
        val active = evaluate(WatchCondition.Always)
        for (app in listOf("notes", "clock")) {
            val skin = WatchSkin.resolve(mini, app, active)
            assertNull(skin.spaceBarLabel)
            assertNull(skin.indicatorId)
        }
        assertEquals(decorated, WatchSkin.resolve(mini, "notes-extra", active))
    }

    @Test
    fun absentTableAlwaysClearsBothDecorations() {
        for (app in listOf("chat", "notes")) {
            for (active in listOf(true, false)) assertSame(WatchSkin.Plain, WatchSkin.resolve(null, app, active))
        }
    }

    @Test
    fun changingSourceCollectionsCannotChangeExistingExemptions() {
        val apps = mutableListOf(2, 2, 3)
        val appearance = WatchAppearance("Mini", "dot", clean = apps)
        apps.clear()
        apps.add(1)
        assertEquals(decorated, WatchSkin.resolve(appearance, 1, true))
        assertSame(WatchSkin.Plain, WatchSkin.resolve(appearance, 2, true))
        assertSame(WatchSkin.Plain, WatchSkin.resolve(appearance, 3, true))
    }

    @Test
    fun emptyExemptionsAndDifferentTitleUseTheProvidedValues() {
        val other = WatchAppearance<String>("Sample B", "ring")
        for (app in listOf("chat", "notes")) {
            assertEquals(WatchSkin.Watched("Sample B", "ring"), WatchSkin.resolve(other, app, true))
        }
    }

    @Test
    fun malformedDecorationIsRejectedBeforePresentation() {
        for (bad in listOf("", "  ", "a\nb", "x\u0000")) {
            assertThrows(IllegalArgumentException::class.java) { WatchAppearance<String>(bad, "dot") }
            assertThrows(IllegalArgumentException::class.java) { WatchAppearance<String>("Mini", bad) }
        }
    }

    @Test
    fun interruptionClearsImmediatelyAndRequiresANewObservationAfterReentry() {
        val first = phone.show("chat", mini, active = true)
        assertEquals(marked, phone.frame)
        first.interrupt()
        first.update(true)
        assertEquals(plain, phone.frame)

        val second = phone.show("chat", mini)
        first.update(true)
        assertEquals(plain, phone.frame)
        second.update(true)
        first.update(false)
        first.interrupt()
        assertEquals(marked, phone.frame)
        second.update(false)
        assertEquals(plain, phone.frame)
    }

    @Test
    fun switchingAppsWithoutDisposalCannotLeakAnOldTitleLabelIntoACleanKeyboard() {
        val chat = phone.show("chat", mini, legacyLabel = "Mini", active = true)
        val notes = phone.show("notes", mini, legacyLabel = "Mini", active = true)
        assertEquals(plain, phone.frame)
        chat.update(true)
        notes.update(false)
        notes.update(true)
        assertEquals(plain, phone.frame)
        phone.show("chat", mini, legacyLabel = "Mini")
        chat.update(true)
        assertEquals(plain, phone.frame)
    }

    @Test
    fun replacingTheProfileOnTheSameAppRetiresBothFields() {
        val old = phone.show("chat", mini, active = true)
        val other = WatchAppearance<String>("Sample B", "ring")
        val now = phone.show("chat", other, active = true)
        old.update(true)
        old.interrupt()
        assertEquals(WatchSurface.Frame("Sample B", "ring"), phone.frame)
        now.interrupt()
        assertEquals(plain, phone.frame)
    }

    @Test
    fun missingTableKeepsOneLegacySpaceBarAcrossAppsAndDropsThePreviousIndicator() {
        val old = phone.show("chat", mini, active = true)
        for (app in listOf("chat", "notes")) {
            val current = phone.show(app, null, legacyLabel = "Sample")
            for (active in listOf(true, false)) {
                current.update(active)
                old.update(true)
                assertEquals(WatchSurface.Frame("Sample", null), phone.frame)
            }
            current.interrupt()
            assertEquals(plain, phone.frame)
        }
    }

    @Test
    fun newestObservationWinsEvenWithinOneVisit() {
        val visit = phone.show("chat", mini)
        val delayedOn = visit.queued(true)
        val delayedOff = visit.queued(false)
        delayedOn()
        assertEquals(plain, phone.frame)
        delayedOff()
        visit.update(true)
        delayedOff()
        assertEquals(marked, phone.frame)
        val staleOff = visit.queued(false)
        val freshOn = visit.queued(true)
        freshOn()
        staleOff()
        assertEquals(marked, phone.frame)
        val staleOn = visit.queued(true)
        visit.update(false)
        staleOn()
        assertEquals(plain, phone.frame)
    }

    private val state = PhoneReducer.reduce(
        PhoneUiState<String>(locked = false),
        PhoneAction.OpenApp(AppId("chat"), "inbox"),
    )
    private val appearance = WatchAppearance<AppId>("Mini", "dot")

    @Test
    fun switchingToACleanAppAtEitherConditionEdgeRetiresTheOldVisit() {
        val foreground = phone.resume<String>()
        val skin = WatchAppearance("Mini", "dot", clean = listOf(AppId("notes")))
        val bar = Overlay("bar", required = true, coversContext = true, pinned = true)
        var shell = PhoneReducer.reduce(state, PhoneAction.ShowOverlay(bar))
        fun open(app: String, active: Boolean): WatchSurface.Visit {
            shell = PhoneReducer.reduce(shell, PhoneAction.OpenApp(AppId(app), "inbox"))
            return checkNotNull(foreground.bind(shell, skin, active, legacyLabel = "Legacy"))
        }

        for (active in listOf(true, false)) {
            val chat = open("chat", !active)
            assertEquals(if (active) plain else marked, phone.frame)
            val lateChat = chat.queued(active)
            val notes = open("notes", active)
            assertEquals(plain, phone.frame)
            lateChat()
            assertEquals(plain, phone.frame)

            val lateNotes = notes.queued(active)
            open("chat", active)
            val expected = if (active) marked else plain
            assertEquals(expected, phone.frame)
            lateNotes()
            assertEquals(expected, phone.frame)
            chat.update(!active)
            assertEquals(expected, phone.frame)
        }
    }

    @Test
    fun stoppedCollectorCannotRebindOrDisposeItsReplacement() {
        val first = phone.resume<String>()
        val late = checkNotNull(first.bind(state, appearance, true)).queued(true)
        first.interrupt()
        assertEquals(plain, phone.frame)
        assertNull(first.bind(state, appearance, true))
        val next = phone.resume<String>()
        val current = checkNotNull(next.bind(state, appearance, false))
        late()
        assertEquals(plain, phone.frame)
        current.queued(true)()
        first.interrupt()
        assertNull(first.bind(null, null, false))
        assertEquals(marked, phone.frame)
        phone.resume<String>()
        assertEquals(plain, phone.frame)
        assertNull(next.bind(state, appearance, true))
    }

    @Test
    fun visibilityMatchesTheShellThroughOpeningAndRemoval() {
        val foreground = phone.resume<String>()
        for (opening in listOf(0.49f, Float.NaN, Float.POSITIVE_INFINITY)) {
            val visit = checkNotNull(foreground.bind(state, appearance, true, opening = 0.5f))
            assertEquals(marked, phone.frame)
            val pending = visit.queued(true)
            assertNull(foreground.bind(state, appearance, true, opening = opening))
            pending()
            assertEquals(plain, phone.frame)
        }
        checkNotNull(foreground.bind(state, appearance, true))
        assertNull(foreground.bind(null, appearance, true))
        assertEquals(plain, phone.frame)
    }
}
