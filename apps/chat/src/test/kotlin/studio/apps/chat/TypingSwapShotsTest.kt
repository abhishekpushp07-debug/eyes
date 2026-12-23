package studio.apps.chat

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.timeline.BubbleInk
import studio.apps.chat.timeline.BubbleInput
import studio.apps.chat.timeline.BubbleSpec
import studio.apps.chat.timeline.BubbleStyle
import studio.apps.chat.timeline.DotExit
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.PixelSize
import studio.apps.chat.timeline.RowCacheBudget
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.conversationBubble
import studio.apps.chat.timeline.fadingDots
import studio.apps.chat.timeline.rememberBubblePaths
import studio.apps.chat.timeline.rememberRowLayouts
import studio.apps.chat.timeline.typingLayers
import studio.apps.chat.timeline.typingRow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

// Frame samples use the published 160 ms interval and mdpi dimensions of an unnamed typing row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class TypingSwapShotsTest {
    private val elapsed = mutableLongStateOf(0L)
    private val dots = TypingStyle(PillStyle(Color.Red, TextStyle.Default), Color.White, "Typing")
    private val previous = DotExit(null, PixelSize(56, 36), 1)
    private val clock = { elapsed.longValue }

    @Test
    fun measuredBoundsGrowToTheFullBubbleWithoutRemeasuringTheLine() {
        val origin = mutableStateOf<DotExit?>(previous)
        val fill = Color.Blue.value.toLong()
        val ink = BubbleInk(fill, 0, 0, 0, 0)
        var composed = 0
        var full = 0
        val style = BubbleStyle(BubbleSpec.corners(false, true, 1f), ink, "Message", onComposed = { composed++ })
        val input = BubbleInput(1, "Measured message", null, "09:00")
        withConversation(content = {
            val cache = rememberRowLayouts(360, 0, RowCacheBudget(2, 4), style = { TextStyle(fontSize = 16.sp) })
            val layout = cache.prepare(input)
            val paths = rememberBubblePaths()
            full = layout.layout.size.width
            Box { typingLayers(origin.value, dots, clock) { conversationBubble(layout, style, paths, it) } }
        }) { view ->
            assertEquals(56, view.captureChat().paintedWidth())
            assertTrue(view.chatNodes().none { it.chatLabel() == dots.description })
            elapsed.longValue = 80
            view.settleChat()
            val middle = view.captureChat().paintedWidth()
            assertTrue(middle in (full + 56) / 2 - 1..(full + 56) / 2 + 1, "width=$middle full=$full")
            elapsed.longValue = 160
            view.settleChat()
            assertEquals(1, composed)
            val finalLayer = view.captureChat()
            origin.value = null
            view.settleChat()
            val ordinary = view.captureChat()
            assertTrue(finalLayer.sameAs(ordinary))
            finalLayer.recycle()
            ordinary.recycle()
        }
    }

    @Test
    fun hesitationShrinksToNothingAndDoesNotAnnounceTypingAgain() {
        val stopping = DotExit(null, previous.size, null)
        withConversation(content = { Box { fadingDots(stopping, dots, Modifier, clock) } }) { view ->
            val widths =
                listOf(0L, 80L, 160L).map {
                    elapsed.longValue = it
                    view.settleChat()
                    assertTrue(view.chatNodes().none { node -> node.chatLabel() == dots.description })
                    view.captureChat().paintedWidth()
                }
            assertEquals(listOf(56, 28, 0), widths)
        }
    }

    @Test
    fun reducedMotionKeepsTheSameDotPixelsAcrossAnEntireCycle() {
        withConversation(content = { Box { typingRow(null, dots, still = true) } }) { view ->
            val initial = view.captureChat()
            view.settleChat(60)
            val later = view.captureChat()
            assertTrue(initial.sameAs(later))
            initial.recycle()
            later.recycle()
        }
    }

    private fun Bitmap.paintedWidth(): Int {
        val pixels = IntArray(width)
        val painted = BooleanArray(width)
        for (y in 0 until height) {
            getPixels(pixels, 0, width, 0, y, width, 1)
            pixels.forEachIndexed { x, color -> if (color ushr 24 != 0) painted[x] = true }
        }
        recycle()
        return painted.count { it }
    }
}
