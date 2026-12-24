package studio.apps.chat

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.apps.chat.live.TypingPresence
import studio.apps.chat.live.TypingSpeaker
import studio.apps.chat.timeline.PillStyle
import studio.apps.chat.timeline.TypingStyle
import studio.apps.chat.timeline.typingRows
import studio.engine.director.RevealLoop
import studio.engine.referenceId
import studio.engine.sample
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.script.model.Lexicons
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.testkit.VirtualDirector
import java.io.File
import kotlin.test.Test

// Exercise the upstream TypingTest excerpt with a real public RevealLoop and mounted row.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK])
@Suppress("MagicNumber")
class LiveDirectorTypingTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val ops = fixture.second.ops
    private val start = ops.indexOfFirst { it is Op.Sys && it.event.kind == "typing.start" }
    private val enter = ops.take(start).filterIsInstance<Op.Enter>().last()
    private val context = enter.context as OpContext.InThread
    private val passage = listOf(enter) + ops.subList(start, start + 4) + Op.Lock("End", true)
    private val pack = EpisodePack(fixture.second.header, passage)
    private val presence = TypingPresence(context.id, true, Lexicons.defaults)

    @Test
    fun realHesitationAndBothRepliesDriveAllThreeObservers() {
        val simulation = VirtualDirector(
            { scope, clock -> RevealLoop(scope, title, pack, clock, locked = false) },
            { it.state },
        )
        val style = TypingStyle(PillStyle(Color.White, TextStyle.Default), Color.Black, "")
        simulation.use { run ->
            run.director.focus(context)
            run.director.onStep(Vm.run(pack, World.start(title, pack)))
            run.advanceUntilIdle()
            val changes = mutableListOf<Boolean>()
            withConversation(content = { typingRows(presence, style) }) { view ->
                for (entry in run.timeline()) {
                    val expected = context in entry.state.typing
                    presence.update(entry.state, true) { id ->
                        val from = title.cast.contacts.single { it.id == id }
                        TypingSpeaker(id, from.name, from.typing)
                    }
                    view.layoutChat()
                    val frame = presence.frame.value
                    check(expected == presence.preview.value && expected == frame.active)
                    check(expected == (frame.subtitle != null))
                    check(expected == view.chatNodes().any { it.chatLabel() != null && it.chatLabel() == frame.subtitle })
                    if (changes.lastOrNull() != expected) changes.add(expected)
                }
            }
            check(changes == listOf(false, true, false, true, false, true, false))
            val file = File("build/reports/director/typing.txt")
            checkNotNull(file.parentFile).mkdirs()
            file.writeText("transitions=${changes.size - 1}\ntyping_bursts=${changes.count { it }}\n")
        }
    }
}
