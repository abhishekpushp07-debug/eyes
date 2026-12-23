package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.typingRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Sample the first dot on the fixed mdpi canvas over sixty simulated frames.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TypingRowShotsTest {
    @Test
    fun threePhasesProduceDistinctPixelsWithoutRecomposing() {
        var composed = 0
        val style = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "Typing") { composed++ }
        withConversation(content = { typingRow(null, style) }) { view ->
            val baseline = composed
            val colors =
                buildSet {
                    repeat(3) {
                        view.settleChat(20)
                        val bitmap = view.captureChat()
                        add(bitmap.getPixel(16, 18))
                        bitmap.recycle()
                    }
                }
            assertEquals(1, baseline)
            assertEquals(baseline, composed)
            assertTrue(colors.size > 1)
        }
    }
}
