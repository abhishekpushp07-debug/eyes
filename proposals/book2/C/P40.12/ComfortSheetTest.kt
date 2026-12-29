package studio.ui.hub

import kotlin.test.*
import studio.ui.hub.comfort.*

class ComfortSheetTest {
    @Test fun cappedPreviewRetiresActionsWhenThePhoneScaleChanges() {
        var saved: ComfortEdits? = null
        val sheet = ComfortSheet({ saved != null }, GuideChoice.Full, null) {
            saved = it
            InstallWrite.Saved
        }
        val first = checkNotNull(sheet.view(1.3f, true, false))
        val draft = ComfortEdits(GuideChoice.Light, 1.5f)
        sheet.edit(first, draft)
        val old = checkNotNull(sheet.view(1.5f, true, false))
        val current = checkNotNull(sheet.view(1.8f, true, false))
        assertEquals(2f, old.sampleScale)
        assertEquals(2f, current.sampleScale)
        assertSame(current, sheet.view(1.8f, true, false))
        assertFalse(sheet.begin(old))
        sheet.edit(old, first.edits)
        assertNull(saved)
        assertTrue(sheet.begin(current))
        assertEquals(draft, saved)
    }

    @Test fun hiddenSaveResumesFromTheAcceptedChoicesAndANewPhoneReading() {
        for (mode in GuideChoice.entries) {
            var screen: Any? = Any()
            val writes = mutableListOf<ComfortEdits>()
            fun open() = ComfortSheet({ writes.isNotEmpty() }, GuideChoice.Full, null, presentation = { screen }) {
                screen = null
                writes.add(it)
                InstallWrite.Saved
            }
            val sheet = open()
            val first = checkNotNull(sheet.view(1.3f, true, false))
            val draft = ComfortEdits(mode, 1.5f, lessMotion = true)
            sheet.edit(first, draft)
            val shown = checkNotNull(sheet.view(1.8f, true, false))
            assertEquals(2f, shown.sampleScale)
            assertFalse(sheet.begin(shown))
            assertEquals(draft, writes.single())
            screen = Any()
            assertFalse(sheet.begin(shown))
            assertNull(open().view(1f, false, false))
            val reloaded = writes.single().copy()
            assertEquals(shown.settings, reloaded.resolve(1.8f, true, false))
            val resumed = reloaded.resolve(1f, false, false)
            assertEquals(mode, resumed.edits.guidance)
            assertEquals(1.5f, resumed.sampleScale)
            assertFalse(resumed.captions)
            assertTrue(resumed.lessMotion)
            assertEquals(2f, reloaded.resolve(2f, null, null).sampleScale)
        }
    }

    @Test fun readerAndPolicyChangesRetireEqualViewsButKeepTheDraft() {
        var saved: ComfortEdits? = null
        var screen: Any? = Any()
        fun open() = ComfortSheet({ saved != null }, GuideChoice.Full, null, presentation = { screen }) {
            assertNull(saved)
            saved = it
            InstallWrite.Saved
        }
        var sheet = open()
        fun render() = sheet.view(1.3f, true, false)
        val initial = checkNotNull(render())
        val draft = ComfortEdits(GuideChoice.Off, 1.25f, lessMotion = true)
        sheet.edit(initial, draft)
        val old = checkNotNull(render())
        screen = Any()
        sheet.edit(old, initial.edits)
        assertFalse(sheet.begin(old))
        val reader = checkNotNull(render())
        assertEquals(old, reader)
        assertNotSame(old, reader)
        assertEquals(draft, reader.edits)
        sheet = checkNotNull(sheet.restore())
        val policy = checkNotNull(render())
        screen = null
        assertNull(render())
        assertFalse(sheet.begin(policy))
        screen = Any()
        val skip = checkNotNull(render())
        assertFalse(sheet.begin(policy))
        assertTrue(sheet.begin(skip))
        assertEquals(draft, saved)
        assertNull(open().view(1f, false, false))
    }

    @Test fun replacementDuringReceiptReadOrSaveCannotStealLaunch() {
        for (replace in listOf(false, true)) {
            var screen = Any()
            var nested = false
            var saved: ComfortEdits? = null
            lateinit var sheet: ComfortSheet
            lateinit var shown: ComfortView
            sheet = ComfortSheet({
                if (nested) {
                    nested = false
                    assertFalse(sheet.begin(shown))
                    assertNull(sheet.restore())
                }
                saved != null
            }, GuideChoice.Light, null, presentation = { screen }) {
                assertNull(saved)
                saved = it
                if (replace) screen = Any()
                InstallWrite.Saved
            }
            shown = checkNotNull(sheet.view(1f, false, false))
            nested = true
            assertEquals(!replace, sheet.begin(shown))
            assertEquals(shown.edits, saved)
            assertNull(sheet.view(1f, false, false))
        }
    }

    @Test fun restoreKeepsTheDraftAndRetiresEachOldView() {
        var saved: ComfortEdits? = null
        var sheet = ComfortSheet({ saved != null }, GuideChoice.Full, " N ") {
            assertNull(saved)
            saved = it
            InstallWrite.Saved
        }
        val first = checkNotNull(sheet.view(1f, true, false))
        val draft = ComfortEdits(GuideChoice.Off, 1.5f, captions = false)
        sheet.edit(first, draft)
        repeat(3) {
            val old = sheet
            val shown = checkNotNull(old.view(1f, true, false))
            sheet = checkNotNull(old.restore())
            assertNull(old.restore())
            assertNull(old.view(1f, true, false))
            assertFalse(old.begin(shown))
            assertEquals(shown, sheet.view(1f, true, false))
            sheet.edit(shown, first.edits)
            assertFalse(sheet.begin(shown))
        }
        val last = checkNotNull(sheet.view(1.5f, true, true))
        assertEquals(draft, last.edits)
        assertEquals(" N ", last.contentNote)
        assertEquals(2f, last.sampleScale)
        assertTrue(last.lessMotion && !last.captions)
        assertTrue(sheet.begin(last))
        assertEquals(draft, saved)
        assertNull(sheet.restore())
    }

    @Test fun ownerSwitchBeforeReadDuringReadOrInsideSaveCannotLaunch() {
        for (phase in 0..2) for (result in InstallWrite.entries) {
            var current = true
            var switchOnRead = false
            var attempts = 0
            lateinit var sheet: ComfortSheet
            sheet = ComfortSheet({
                if (switchOnRead) current = false
                false
            }, GuideChoice.Full, null, { current }) {
                attempts++
                assertNull(sheet.restore())
                current = false
                result
            }
            val shown = checkNotNull(sheet.view(1f, null, null))
            if (phase == 0) current = false
            switchOnRead = phase == 1
            assertFalse(sheet.begin(shown))
            current = true
            switchOnRead = false
            assertNull(sheet.restore())
            assertNull(sheet.view(null, null, null))
            assertEquals(if (phase == 2) 1 else 0, attempts)
        }
    }

    @Test fun oneInstallAcrossTitles() {
        var saved: ComfortEdits? = null
        fun open(note: String?) = ComfortSheet({ saved != null }, GuideChoice.Light, note) {
            check(saved == null) { "Stale presenter invoked the writer" }
            saved = it
            InstallWrite.Saved
        }
        val first = open(null)
        val other = open("N")
        val stale = checkNotNull(other.view(null, null, null))
        val unopened = open("N")
        val view = checkNotNull(first.view(1.3f, true, true))
        assertEquals(1.3f, view.sampleScale)
        assertTrue(view.captions && view.lessMotion)
        assertNull(view.contentNote)
        assertTrue(first.begin(view))
        assertEquals(ComfortEdits(GuideChoice.Light), saved)
        assertFalse(first.begin(view))
        assertFalse(other.begin(stale))
        assertNull(unopened.view(1f, false, false))
        assertNull(other.view(1f, false, false))
        assertNull(first.view(1f, false, false))
        assertNull(open("N").view(1f, false, false))
    }

    @Test fun previewAndPhoneReturn() {
        val edits = ComfortEdits(GuideChoice.Off, 1.5f, captions = false)
        val sheet = ComfortSheet({ false }, GuideChoice.Full, " N ") {
            assertEquals(edits, it)
            InstallWrite.Saved
        }
        val first = checkNotNull(sheet.view(1f, true, false))
        sheet.edit(first, edits)
        assertFalse(sheet.begin(first))
        val changed = checkNotNull(sheet.view(1f, true, false))
        assertEquals(1.5f, changed.sampleScale)
        assertFalse(changed.captions)
        val last = checkNotNull(sheet.view(1.5f, true, true))
        assertFalse(sheet.begin(changed))
        assertTrue(last.lessMotion)
        assertEquals(2f, last.sampleScale)
        assertEquals(" N ", last.contentNote)
        assertTrue(sheet.begin(last))
    }

    @Test fun refusalReentryAndInvalidInput() {
        var attempts = 0
        lateinit var sheet: ComfortSheet
        lateinit var current: ComfortView
        sheet = ComfortSheet({ false }, GuideChoice.Full, "  ") {
            attempts++
            assertFalse(sheet.begin(current))
            if (attempts > 1) InstallWrite.Saved else InstallWrite.Retry
        }
        current = checkNotNull(sheet.view(Float.NaN, null, null))
        assertNull(current.contentNote)
        assertEquals(1f, current.sampleScale)
        sheet.edit(current, current.edits.copy(size = Float.POSITIVE_INFINITY))
        assertEquals(1f, current.edits.copy(size = Float.NaN).resolve(null, null, null).sampleScale)
        assertFalse(sheet.begin(current))
        assertTrue(sheet.begin(current))
        assertEquals(2, attempts)
    }

    @Test fun replacementInsideWriterDoesNotLaunchOldTitle() {
        for (result in InstallWrite.entries) {
            var saved: ComfortEdits? = null
            lateinit var old: ComfortSheet
            old = ComfortSheet({ saved != null }, GuideChoice.Off, null) {
                old.close()
                if (result != InstallWrite.Retry) saved = it
                result
            }
            val view = checkNotNull(old.view(null, null, null))
            assertFalse(old.begin(view))
            assertFalse(old.begin(view))
            assertNull(old.view(null, null, null))
            val next = ComfortSheet({ saved != null }, GuideChoice.Full, null) { error("Preview only") }
            assertEquals(result == InstallWrite.Retry, next.view(null, null, null) != null)
        }
    }

    @Test fun anotherWriterWonDuringCommit() {
        val sheet = ComfortSheet({ false }, GuideChoice.Full, null) { InstallWrite.AlreadyAccepted }
        val view = checkNotNull(sheet.view(null, null, null))
        assertFalse(sheet.begin(view))
        assertNull(sheet.view(null, null, null))
    }
}
