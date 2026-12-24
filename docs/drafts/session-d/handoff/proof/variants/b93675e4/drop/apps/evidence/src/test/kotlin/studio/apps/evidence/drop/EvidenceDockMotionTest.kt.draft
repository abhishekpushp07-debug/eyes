package studio.apps.evidence.drop

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import studio.engine.director.RevealedWorld
import studio.engine.vm.Vm
import studio.engine.world.Item
import studio.engine.world.World
import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PinDef
import studio.script.model.pack.TitlePack
import studio.ui.kit.tokens.HapticSpec
import studio.ui.kit.tokens.Haptics
import studio.ui.kit.tokens.MotionTokens
import kotlin.test.Test

internal class EvidenceDockMotionTest {
    private val chat = ThreadDef(ThreadId("source"), "A", ThreadKind.CHAT, "A", AppId("chat"))
    private val context = OpContext.InThread(chat.id)
    private val world = granted()
    private val rows = RevealedWorld(world, world.seq).items(context)
    private val first = rows.first() as Item.PinDrop
    private val next = rows.last() as Item.PinDrop
    private val events = mutableListOf<HapticSpec>()
    private val dock = EvidenceDock(BEFORE, NONE, events::add)
    private val flight = Flight(Point(START, HEIGHT), Point(WIDTH, HEIGHT), HEIGHT)

    @Test
    fun revealGatesFeedbackAndTheRealTweenDrivesTheFourArcSamples() {
        val prefix = RevealedWorld(world, first.seq.dec()).items(context)
        check(!dock.receive(prefix, first, ONE, flight, MotionTokens.Default))
        check(!dock.receive(rows, first.copy(), ONE, flight, MotionTokens.Default))
        check(dock.arrival == null && dock.count == NONE && events.isEmpty())
        check(dock.receive(rows, first, ONE, flight, MotionTokens.Default))
        val current = checkNotNull(dock.arrival)
        check(current.token === MotionTokens.Default.pinDrop && current.pin == first.pin)
        val frames = listOf(BEFORE, EARLY, LATE, END).map { current.at(it) }
        check(frames.first().center == flight.source && frames.last().center == flight.dock)
        check(frames.zipWithNext().all { (a, b) -> a.center.x < b.center.x })
        check(frames.all { it.alpha == FULL })
        check(frames[ONE].center.y < HEIGHT && frames[TWO].center.y < HEIGHT)
        check(frames[ONE].center != flight.position(EARLY))
        check(!dock.receive(rows, first, NONE, null, MotionTokens.Reduced))
        check(dock.arrival === current && dock.count == ONE && events.single() === Haptics.confirm)
    }

    @Test
    fun reducedMotionNeverTravelsAndOldDisposalCannotDismissItsReplacement() {
        check(dock.receive(rows, first, ONE, flight, MotionTokens.Default))
        val old = checkNotNull(dock.arrival)
        check(dock.receive(rows, next, TWO, flight, MotionTokens.Reduced))
        val reduced = checkNotNull(dock.arrival)
        dock.finish(old)
        check(dock.arrival === reduced && reduced.pin == next.pin)
        check(reduced.token === MotionTokens.Reduced.pinDrop)
        val frames = listOf(BEFORE, HALF_FADE, END_FADE).map { reduced.at(it) }
        check(frames.all { it.center == flight.dock })
        check(frames.first().alpha == FULL && frames.last().alpha == START)
        check(frames.zipWithNext().all { (a, b) -> a.alpha > b.alpha })
        dock.finish(reduced)
        check(dock.arrival == null && dock.count == TWO && events == listOf(Haptics.confirm, Haptics.confirm))
    }

    @Test
    fun offscreenGrantReplacesTravelWithoutLeavingASourceLabelOnAnotherApp() {
        check(dock.receive(rows, first, ONE, flight, MotionTokens.Default))
        check(dock.arrival?.pin == first.pin)
        check(dock.receive(rows, next, TWO, null, MotionTokens.Default))
        check(dock.arrival == null && dock.count == TWO && events.size == TWO)
        val restored = EvidenceDock(next.seq.toLong(), TWO, events::add)
        check(!restored.receive(rows, next, TWO, flight, MotionTokens.Default))
        check(restored.arrival == null && events.size == TWO)
    }

    private fun DockArrival.at(ms: Long): DockFrame {
        val animation = TargetBasedAnimation(token.spec, Float.VectorConverter, START, FULL)
        return frame(animation.getValueFromNanos(ms * NANOS_PER_MS))
    }

    private fun granted(): World {
        val manifest = TitleManifest(TitleId("sample"), "B", ONE, ONE, seasons = emptyList())
        val self = Contact(ContactId("self"), "B", kind = ContactKind.ME)
        val cast = Cast(listOf(self), listOf(chat))
        val title = TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
        val header = PackHeader(manifest.id, SeasonId("s"), ONE, "", StoryDate(YEAR, ONE, ONE), "")
        val pins = listOf("first", "next").map { PinDef(PinId(it), "", "") }
        val ops = listOf(Op.Enter(context)) + pins.map { Op.Grant(it.id, GrantMode.AUTO) } + Op.Lock("", true)
        val episode = EpisodePack(header, ops, pins = pins)
        return Vm.run(episode, World.start(title, episode)).world
    }

    private companion object {
        const val YEAR = 2024
        const val NONE = 0
        const val ONE = 1
        const val TWO = 2
        const val BEFORE = 0L
        const val EARLY = 140L
        const val LATE = 280L
        const val END = 420L
        const val HALF_FADE = 50L
        const val END_FADE = 100L
        const val NANOS_PER_MS = 1_000_000L
        const val START = 0f
        const val FULL = 1f
        const val HEIGHT = 24f
        const val WIDTH = 120f
    }
}
