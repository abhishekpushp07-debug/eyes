package studio.apps.chat

import studio.apps.chat.live.ChatCue
import studio.apps.chat.live.ChatCues
import studio.apps.chat.live.ChatEvent
import studio.apps.chat.live.directedOverrides
import studio.kernel.AssetId
import studio.script.model.PhoneProfile
import kotlin.test.Test
import kotlin.test.assertEquals

class ChatCuesTest {
    @Test
    fun directedRevealsStaySilentLocallyButManualPinsAndChoicesStillRespond() {
        val out = mutableListOf<String>()
        val cues = ChatCues(PhoneProfile(), directedOverrides, { _, key -> out.add(key) }, { _, key -> out.add(key) })
        cues.request(ChatEvent.SEND)
        cues.request(ChatEvent.RECEIVE)
        cues.request(ChatEvent.PIN)
        cues.request(ChatEvent.CHOOSE)
        assertEquals(listOf("ui.pin", "confirm", "tick"), out)
    }

    @Test
    fun profileSetsAndItemOverridesControlExactlyOneRequestPerChannel() {
        val sounds = AssetId("tones")
        val touch = AssetId("touch")
        val output = mutableListOf<Pair<AssetId?, String>>()
        val profile = PhoneProfile(soundSet = sounds, hapticSet = touch)
        val cues =
            ChatCues(profile, emptyMap(), { set, key -> output.add(set to key) }, { set, key ->
                output.add(set to key)
            })
        for (event in ChatEvent.entries) cues.request(event)
        val expected =
            listOf(
                sounds to "ui.send",
                touch to "confirm",
                sounds to "ui.receive",
                sounds to "ui.pin",
                touch to "confirm",
                touch to "tick",
                touch to "tick",
                touch to "tick",
            )
        assertEquals(expected, output.toList())
        output.clear()
        cues.request(ChatEvent.SEND, ChatCue("custom", null))
        cues.request(ChatEvent.PIN, ChatCue(null, null))
        assertEquals(listOf(sounds to "custom"), output.toList())
    }
}
