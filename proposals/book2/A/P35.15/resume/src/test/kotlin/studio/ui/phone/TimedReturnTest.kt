package studio.ui.phone

import org.junit.Assert.*
import org.junit.Test
import studio.apps.stream.StreamVisit
import studio.engine.director.RealtimeRun
import studio.engine.director.RealtimeRun.*
import studio.engine.director.StoryInstant
import studio.engine.session.*
import studio.script.model.AppId
import studio.script.model.StreamDef
import studio.script.model.ir.StreamCue
import studio.script.model.ir.StreamCueKind.*
import studio.ui.phone.lock.MidEpisodeReturn.*
import studio.ui.phone.lock.MidEpisodeReturn.Question
import studio.ui.phone.lock.TimedReturn

class TimedReturnTest {
    @Test fun retainedVisitResumesOnlyAfterTheHeading() {
        val stream = StreamDef("s", AppId("a"), listOf(StreamCue(0, Open), StreamCue(1, Caption), StreamCue(1, End)))
        val selector = StreamSelector(stream) {
            if (it == 0) StreamSource(listOf("N"), "T", "A") else StreamSource(listOf("B0", "B1", "B2"))
        }
        val run = RealtimeRun(60_000, StoryInstant(4), listOf(Cue(0, 1), Cue(1, 2)))
        val visit = StreamVisit(selector, run)
        val first = checkNotNull(visit.attach(0))
        check(first.open(0, 5, 1_000, 2) && first.change(333, Rate.Extended))
        check(visit.reveal(first, 1, 1, inScene = true))
        val before = checkNotNull(first.fuse(334, 5))
        assertEquals(4_000L, before.remainingUnits)
        assertEquals(2_000L, before.prompt.remainingMs)
        check(visit.pause(first, 334))
        val saved = Saved(
            listOf(Notice(0, true), Notice(1, true), Notice(2, true), Notice(3, false), Notice(4, true)),
            Question(listOf(4), listOf(null, 7)), Page(listOf(2, null, 1), listOf(null, 6)),
            Scene(8, 3, 1), Windows(before.prompt.remainingMs, run.checkpoint().span.remainingMs)
        )
        var stored: Snapshot? = null
        val slot = object : Handoff {
            override fun publish(snapshot: Snapshot): Boolean {
                check(stored == null)
                stored = snapshot
                return true
            }
            override fun claim() = stored.also { stored = null }
        }
        check(visit.replace(slot) && slot.claim() == null)
        var now = 334L + 3 * 86_400_000L
        var sampled = 0
        val back = TimedReturn(saved, "N") {
            sampled++
            visit.attach(now)
        }
        val recap = back.screen as Recap
        assertEquals(listOf(1, 2, 4), recap.ids)
        now += 60_000
        check(back.dismiss(recap) && !back.dismiss(recap))
        val notice = back.screen as ResumeNotice
        assertEquals("N", notice.line)
        now += 120_000
        check(back.dismiss(notice))
        val heading = back.screen as Heading
        assertEquals(8, heading.id)
        now += 300_000
        check(!back.dismiss(Heading(8)) && !back.dismiss(notice))
        check(back.host == null && back.revealNext() == null && sampled == 0)
        check(!first.tick(now) && !visit.reveal(first, 1, 2, true))
        check(back.dismiss(heading) && !back.dismiss(heading) && sampled == 1)
        val host = checkNotNull(back.host)
        assertEquals(before, host.fuse(now, 5))
        assertEquals(saved.question, (back.screen as Playing).question)
        assertEquals(saved.page, (back.screen as Playing).page)
        check(!visit.reveal(host, 1, 2, inScene = false))
        for (offset in 1..2) {
            val next = checkNotNull(back.revealNext())
            assertEquals(offset, next)
            check(visit.reveal(host, 1, next + 1, inScene = true))
            if (offset == 1) assertEquals(emptyList<String>(), visit.current()?.caption)
        }
        assertNull(back.revealNext())
        assertEquals(StreamProjection.Ended("s", 2L), visit.state())
        assertEquals(1L, host.prompt(now + 1_999, 5)?.remainingMs)
        check(!host.choose(now + 2_000, 5, 1))
        val pause = checkNotNull(host.pause(now + 2_000))
        assertEquals(2_334L, pause.activeMs)
        assertEquals(saved.windows.spanMs!! - 2_000, pause.span.remainingMs)
    }

    @Test fun cancellationOrFailedSelectionKeepsThePausedDeadline() {
        val run = RealtimeRun(60_000, StoryInstant(2), emptyList())
        val old = checkNotNull(run.restore(run.checkpoint(), 400))
        check(old.open(400, 9, 10))
        val point = checkNotNull(old.pause(409))
        val saved = Saved(windows = Windows(deadlineMs = 1))
        val interrupted = TimedReturn(saved, "N") { error("early attach") }
        check(interrupted.dismiss(interrupted.screen))
        val stale = interrupted.screen
        assertEquals(saved, interrupted.cancel())
        check(!interrupted.dismiss(stale))
        var origin = -1L
        lateinit var retry: TimedReturn<RealtimeRun.Host>
        retry = TimedReturn(saved, "N") {
            check(!retry.dismiss(retry.screen) && retry.cancel() == null)
            run.restore(point, origin)
        }
        check(retry.dismiss(retry.screen))
        val current = retry.screen as ResumeNotice
        check(!retry.dismiss(stale) && !retry.dismiss(current))
        assertSame(current, retry.screen)
        origin = 0
        check(retry.dismiss(current) && retry.cancel() == null)
        val host = checkNotNull(retry.host)
        assertEquals(1L, host.prompt(0, 9)?.remainingMs)
        check(!host.choose(1, 9))
        assertEquals(listOf(Decision(9, 10, null)), run.journal())
    }
}
