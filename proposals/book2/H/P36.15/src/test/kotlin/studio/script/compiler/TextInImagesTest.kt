package studio.script.compiler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import studio.script.compiler.check.TextInImages.Binding.CAPTURE
import studio.script.compiler.check.TextInImages.Binding.PHOTO
import studio.script.compiler.check.TextInImages.Binding.SCAN
import studio.script.compiler.check.TextInImages.Finding
import studio.script.compiler.check.TextInImages.check

class TextInImagesTest {
    private fun words(count: Int) = List(count) { "w$it" }.joinToString(" ")
    private val pin = "prefix \"${words(40)}\" suffix"

    @Test fun fortyWordsInAPinWarnThenFailRelease() {
        val warning = check(PHOTO, release = false, pinDescription = pin)
        assertEquals("probably a paper", warning?.message)
        assertEquals(Finding(false), warning)
        assertEquals(Finding(true), check(PHOTO, release = true, pinDescription = pin))
    }

    @Test fun confirmedPhotoRequiresBothFlagAndReason() {
        assertNull(check(PHOTO, true, pinDescription = pin, plainPhoto = true, reason = "fixture"))
        assertEquals(Finding(true), check(PHOTO, true, pinDescription = pin, reason = "fixture"))
        for (reason in listOf(null, "", " \n\t", "\u00a0\u200b\u3164")) {
            assertEquals(Finding(true), check(PHOTO, true, pinDescription = pin, plainPhoto = true, reason = reason))
        }
    }

    @Test fun scanAndCaptureLeaveDocumentValidationToTheBinder() {
        for (kind in listOf(SCAN, CAPTURE)) assertNull(check(kind, true, brief = pin, pinDescription = pin))
    }

    @Test fun briefAloneCanTriggerAndTwoSourcesYieldOneFinding() {
        assertEquals(Finding(true), check(PHOTO, true, brief = pin))
        assertEquals(Finding(true), check(PHOTO, true, brief = pin, pinDescription = pin))
        assertNull(check(PHOTO, true))
    }

    @Test fun trailingPossessivesDoNotOpenSingleQuotes() {
        val pin = "readers' notes\n'${words(20)}\n${words(20)}'"
        assertEquals(Finding(true), check(PHOTO, true, pinDescription = pin))
        assertNull(check(PHOTO, true, brief = "readers' ${words(40)} authors' notes"))
        val short = "readers' notes '${words(39)}'"
        assertNull(check(PHOTO, true, pinDescription = short))
        assertNull(check(PHOTO, true, pinDescription = "$short 'extra'"))
    }

    @Test fun thresholdAppliesToEachClosedPassageWithinOneField() {
        val short = "“${words(39)}”"
        assertNull(check(PHOTO, true, brief = "$short $short", pinDescription = words(80)))
        assertNull(check(PHOTO, true, brief = "“${words(40)}", pinDescription = "${words(40)}”"))
        assertEquals(Finding(false), check(PHOTO, false, brief = "$short $pin"))
    }

    @Test fun countsUnicodeWordsAcrossLinesAndRecognizesNestedQuotes() {
        val body = List(40) { "e\u0301’x-β" }.joinToString(",\n")
        for (quote in listOf("‘$body’", "'$body'", "«$body»", "“$body”")) {
            assertEquals(Finding(true), check(PHOTO, true, brief = quote))
        }
        assertEquals(Finding(true), check(PHOTO, true, brief = "«${words(20)} “${words(20)}”»"))
        assertNull(check(PHOTO, true, brief = "‘${words(38)} e\u0301’x-β !!! …’"))
    }

    @Test fun nestedGuillemetsKeepTheOuterWordCount() {
        val nested = "«${words(20)} «${words(10)}» ${words(10)}»"
        assertEquals(Finding(true), check(PHOTO, true, brief = nested))
        assertNull(check(PHOTO, true, brief = nested.dropLast(1)))
    }

    @Test fun reportedDelimitersMatchTranscription() {
        for ((left, right) in listOf('‹' to '›', '「' to '」', '『' to '』')) {
            val quote = "$left${words(40)}$right"
            assertEquals(Finding(true), check(PHOTO, true, pinDescription = quote))
            assertEquals(Finding(false), check(PHOTO, false, brief = quote))
            assertNull(check(PHOTO, true, brief = "$left${words(39)}$right"))
            assertNull(check(PHOTO, true, brief = quote.dropLast(1)))
            assertNull(check(PHOTO, true, brief = quote, plainPhoto = true, reason = "fixture"))
            assertNull(check(SCAN, true, pinDescription = quote))
        }
    }
}
