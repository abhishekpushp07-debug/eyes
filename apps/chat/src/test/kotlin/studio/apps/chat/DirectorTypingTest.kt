package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import kotlinx.collections.immutable.persistentMapOf
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.typingRows
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.director.Gate
import studio.engine.director.Typing
import studio.kernel.ContactId
import studio.kernel.ThreadId
import studio.script.model.Lexicons
import studio.script.model.TypingProfile
import studio.script.model.ir.OpContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

// Synthetic contacts and a single reveal position test all observer updates.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class DirectorTypingTest {
    private val group = OpContext.InThread(ThreadId("group"))
    private val other = OpContext.InThread(ThreadId("other"))
    private val person = TypingSpeaker(ContactId("guest"), "Guest", TypingProfile())
    private val presence = TypingPresence(group.id, true, Lexicons.defaults)
    private val typing = Typing(group, person.id)
    private val active = DirectorState(locked = false, typing = persistentMapOf(group to typing))

    @Test
    fun dotsUseTheSameSnapshotAsThePreviewAndLocalizedGroupHeading() {
        var count = 0
        val style = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "") { count++ }
        withConversation(content = { typingRows(presence, style) }) { view ->
            presence.update(active, true) { person }
            view.layoutChat()
            val subtitle = presence.frame.value.subtitle
            assertTrue(presence.preview.value)
            assertTrue(person.name in view.chatTexts())
            assertTrue(view.chatNodes().any { it.chatLabel() == subtitle })
            presence.update(active.copy(revealed = 1), true) { person }
            view.settleChat(15)
            assertEquals(1, count)
            presence.update(active.copy(typing = persistentMapOf()), true) { error("No sender") }
            view.layoutChat()
            assertFalse(presence.preview.value)
            assertTrue(view.chatTexts().isEmpty())
            assertFalse(view.chatNodes().any { it.chatLabel() == subtitle })
        }
    }

    @Test
    fun offThreadLockedPausedAndMismatchedSignalsClearWithoutResolvingNames() {
        for (state in listOf(
            active.copy(locked = true),
            active.copy(gate = Gate(100L, "Wait")),
            active.copy(mode = DirectorMode.PAUSED),
            active.copy(mode = DirectorMode.ENDED),
            active.copy(typing = persistentMapOf(other to Typing(other, person.id))),
            active.copy(typing = persistentMapOf(group to Typing(other, person.id))),
        )) {
            presence.update(active, true) { person }
            assertTrue(presence.preview.value)
            presence.update(state, true) { error("Hidden lookup") }
            assertFalse(presence.preview.value)
            assertTrue(
                presence.frame.value.speakers
                    .isEmpty(),
            )
        }
    }

    @Test
    fun disabledSkinMissingContactAndSilentProfilesRemainInvisible() {
        presence.update(active, false) { error("Disabled lookup") }
        assertFalse(presence.preview.value)
        presence.update(active, true) { null }
        assertFalse(presence.preview.value)
        presence.update(active, true) { person.copy(id = ContactId("other")) }
        assertFalse(presence.preview.value)
        presence.update(active, true) { person.copy(profile = TypingProfile(indicator = false)) }
        assertFalse(presence.preview.value)
    }
}
