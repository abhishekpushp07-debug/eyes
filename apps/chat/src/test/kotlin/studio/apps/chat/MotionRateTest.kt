package studio.apps.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.preferredFrameRate
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.media.VoiceControls
import studio.apps.chat.media.VoiceNote
import studio.apps.chat.media.VoicePlayhead
import studio.apps.chat.media.VoiceRate
import studio.apps.chat.media.voiceBubbleView
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.typingRow
import studio.ui.kit.StudioTheme
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
internal class MotionRateTest {
    private class Screen : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

    private val screen = Screen()
    private val playing = mutableStateOf(true)
    private val still = mutableStateOf(false)
    private val reduced = mutableStateOf(false)
    private val normal =
        Modifier
            .preferredFrameRate(FrameRateCategory.Normal)
            .foldIn<Modifier>(Modifier) { _, element -> element }

    @Test
    fun onlyMovingDotsAndPlayingVoiceRequestNormalRateWhileResumed() {
        val dots = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, TYPING)
        val head = VoicePlayhead(DURATION_MS, { START }) {}
        screen.lifecycle.currentState = Lifecycle.State.RESUMED
        withConversation(content = {
            CompositionLocalProvider(LocalLifecycleOwner provides screen) {
                StudioTheme(reduceMotion = reduced.value) {
                    Column {
                        typingRow(null, dots, still = still.value)
                        val note = VoiceNote(playing.value, true, VoiceRate.NORMAL, listOf(AMPLITUDE))
                        voiceBubbleView(note, head, VoiceControls({}, {})) {}
                    }
                }
            }
        }) { view ->
            view.checkRates(true, true)
            still.value = true
            view.checkRates(false, true)
            playing.value = false
            view.checkRates(false, false)
            still.value = false
            view.checkRates(true, false)
            playing.value = true
            screen.lifecycle.currentState = Lifecycle.State.STARTED
            view.checkRates(false, false)
            screen.lifecycle.currentState = Lifecycle.State.RESUMED
            view.checkRates(true, true)
            reduced.value = true
            view.checkRates(false, false)
            reduced.value = false
            view.checkRates(true, true)
        }
    }

    private fun ComposeView.checkRates(
        dots: Boolean,
        voice: Boolean,
    ) {
        settleChat()
        val nodes = mediaNodes()
        for ((label, active) in listOf(TYPING to dots, "Seek" to voice)) {
            val node =
                nodes.single {
                    label in it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                }
            val elements = node.layoutInfo.getModifierInfo()
            val actual = elements.map { it.modifier }.filter { normal.javaClass.isInstance(it) }
            assertEquals(if (active) listOf(normal) else emptyList(), actual, label)
        }
    }

    private companion object {
        const val TYPING = "Typing"
        const val AMPLITUDE = 0.7f
        const val START = 0L
        const val DURATION_MS = 10_000L
    }
}
