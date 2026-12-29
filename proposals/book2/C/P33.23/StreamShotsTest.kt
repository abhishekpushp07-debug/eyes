package studio.apps.stream

import studio.apps.stream.page.Stage
import studio.apps.stream.page.StreamPage
import studio.engine.director.RealtimeRun
import studio.engine.director.StoryInstant
import studio.render.fx.stream.StreamEffects
import studio.render.fx.stream.StreamEffects.Cue
import studio.surfaces.card.FuseChoice
import studio.ui.phone.shell.FloatDock.*
import studio.ui.phone.shell.FloatingStream
import studio.ui.phone.shell.SpanClock

/** Synthetic plans for the PhoneSmall, font scale 1.3 matrix. No pixel captures. */
fun main() {
    val plans = mutableSetOf<String>()
    for (dark in listOf(false, true)) {
        fun record(name: String) = check(plans.add("PhoneSmall/1.3/$dark/$name"))
        val field = if (dark) Stage.Field(0xff232323.toInt(), 0xff323232.toInt())
            else Stage.Field(0xffededed.toInt(), 0xfffefefe.toInt())
        val plugin = StreamPlugin("a", "App", "i", "A", "Live", "Idle", field)
        val state = OnAir(Opening("a", "s"), "a", "s", "T", "A", 2L, listOf("A", "B"), null, null)
        check(plugin.page("a", null) == StreamPage.Idle("A", "Idle"))
        record("idle")
        check(plugin.page("a", state) == StreamPage.Live("A", "T", "Live", 2L, field,
            null, listOf("A", "B"), null, false))
        record("live")

        val tray = IntRect(0, 496, 360, 640)
        val shell = FloatingStream(IntSize(360, tray.top), IntSize(100, 80), IntSize(48, 48), 48)
        val live = FloatingStream.Live(FloatingStream.Opening(), "field", "Live", state.caption)
        shell.bind(FloatingStream.Shell(live, occupied = listOf(tray)))
        val window = checkNotNull(shell.target)
        for ((corner, origin) in Corner.entries.zip(listOf(
            Offset(0, 0), Offset(260, 0), Offset(0, 416), Offset(260, 416)
        ))) {
            shell.drag(window, origin)
            shell.release(window)
            check(window.translation == origin && window.content.newest == "B")
            check(!tray.intersects(IntRect(origin.x, origin.y, origin.x + 100, origin.y + 80)))
            record("chat-tray-$corner")
        }

        for (cue in Cue.entries) {
            val frame = StreamEffects.frame(cue, if (cue == Cue.WhiteOut) 250 else 1_000, false)
            when (cue) {
                Cue.LightsDown -> check(frame.channel(1.0) == 0.1)
                Cue.WhiteOut -> check(frame.channel(0.0) == 0.8)
                Cue.Cut -> check(frame.ended && frame.channel(1.0) == 0.0)
            }
            record("stage-$cue")
        }
        val run = RealtimeRun(120_000, StoryInstant(62), emptyList())
        val owner = checkNotNull(run.restore(run.checkpoint(), 0))
        val clock = SpanClock(60, run.entered, RealtimeRun.Rate.Standard, { a, b -> "$a $b" }, {})
        check(owner.tick(30_000))
        clock.sample(run.checkpoint().span, RealtimeRun.Rate.Standard, false)
        clock.draw(false) { start, sweep, width ->
            check(start == -90f && sweep == 180f && width == 1f)
            record("ring")
        }
        for (anchor in FuseChoice.Position.entries) {
            val sheet = FuseChoice(listOf("A"), "Pass", anchor, FuseChoice.Sample(2_000, 6_000, 8_000))
            sheet.draw { position, fraction ->
                check(position == anchor && fraction == 0.75f)
                record("fuse-$position")
            }
        }
    }
    check(plans.size == 24)
    println("P33.23 24 synthetic plans, 12 per theme, zero Android screenshots")
}
