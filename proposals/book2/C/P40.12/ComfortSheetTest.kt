package studio.ui.hub

import kotlin.test.*
import studio.ui.hub.comfort.*

class ComfortSheetTest {
    @Test fun oneInstallAcrossTitles() {
        var saved: ComfortEdits? = null
        fun open(note: String?) = ComfortSheet(saved != null, GuideChoice.Light, note) {
            if (saved != null) InstallWrite.AlreadyAccepted else {
                saved = it
                InstallWrite.Saved
            }
        }
        val first = open(null)
        val other = open("N")
        val view = checkNotNull(first.view(1.3f, true, true))
        assertEquals(1.3f, view.sampleScale)
        assertTrue(view.captions && view.lessMotion)
        assertNull(view.contentNote)
        assertTrue(first.begin(view))
        assertEquals(ComfortEdits(GuideChoice.Light), saved)
        assertFalse(first.begin(view))
        assertFalse(other.begin(checkNotNull(other.view(null, null, null))))
        assertNull(other.view(1f, false, false))
        assertNull(first.view(1f, false, false))
        assertNull(open("N").view(1f, false, false))
    }

    @Test fun previewAndPhoneReturn() {
        val edits = ComfortEdits(GuideChoice.Off, 1.5f, captions = false)
        val sheet = ComfortSheet(false, GuideChoice.Full, " N ") {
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
        sheet = ComfortSheet(false, GuideChoice.Full, "  ") {
            attempts++
            assertFalse(sheet.begin(current))
            if (attempts > 1) InstallWrite.Saved else InstallWrite.Retry
        }
        current = checkNotNull(sheet.view(Float.NaN, null, null))
        assertNull(current.contentNote)
        assertEquals(1f, current.sampleScale)
        sheet.edit(current, current.edits.copy(size = Float.POSITIVE_INFINITY))
        assertFalse(sheet.begin(current))
        assertTrue(sheet.begin(current))
        assertEquals(2, attempts)
    }
}
