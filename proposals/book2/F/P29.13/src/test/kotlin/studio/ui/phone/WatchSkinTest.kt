package studio.ui.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import studio.script.model.WatchAppearance
import studio.script.model.WatchCondition
import studio.script.model.WatchDef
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
}
