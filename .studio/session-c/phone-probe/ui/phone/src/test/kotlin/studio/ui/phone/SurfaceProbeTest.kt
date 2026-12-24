package studio.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.ui.phone.lock.LockScreen
import studio.ui.phone.lock.LockStyle
import studio.ui.phone.lock.Unlock
import studio.ui.phone.lock.lockSurface
import studio.ui.phone.notify.Badges
import studio.ui.phone.notify.BannerMotion
import studio.ui.phone.notify.NoticeGroup
import studio.ui.phone.notify.NoticeSelection
import studio.ui.phone.notify.NoticeStyle
import studio.ui.phone.notify.NotificationCenter
import studio.ui.phone.notify.ReadDwell
import studio.ui.phone.notify.ThreadReadState
import studio.ui.phone.notify.bannerOverlay
import studio.ui.phone.notify.noticeCard
import studio.ui.phone.shell.ShadeContent
import studio.ui.phone.shell.shadeGroups
import studio.ui.phone.shell.shadePanel
import kotlin.test.Test

private class SurfaceSnapshot(
    val minute: StoryInstant,
    val groups: List<List<Row>>,
    val center: NotificationCenter<ThreadId>,
)

private class History(private val opening: Opening) {
    private val remaining = mutableListOf<Row>()
    private val seen = mutableMapOf<ThreadId, MutableList<Long>>()
    private val through = mutableMapOf<ThreadId, Long>()
    private var center = NotificationCenter<ThreadId>()
    var focusVisits = 0
    var lockedChecks = 0
    var bannerChecks = 0
    var multiCountChecks = 0
    var multiGroupChecks = 0

    private fun mark(id: ThreadId, timeMs: Long) {
        val visible = remaining.filter { it.context == id }.map { it.seq }.toSet()
        val floor = through[id] ?: Long.MIN_VALUE
        val shown = ReadDwell(id).observe(timeMs, id, visible, floor)
        val read = shown.state.observe(timeMs + 300L, id, visible, floor)
        val last = checkNotNull(read.markThrough)
        check(last == visible.max())
        through[id] = last
        remaining.removeAll { it.context == id }
        focusVisits++
    }

    fun snapshot(index: Int): SurfaceSnapshot {
        val event = opening.arrivals[index]
        val row = event.row
        val timeMs = index * 4300L
        val locked = index % 7 == 0 && remaining.size < 3
        val focus = if (!locked && remaining.size >= 3) remaining.first().context else null
        remaining.add(row)
        seen.getOrPut(row.context) { mutableListOf() }.add(row.seq)
        if (focus != null) mark(focus, timeMs)
        val states = seen.map { (id, seqs) ->
            ThreadReadState(opening.hosts.getValue(id), id, seqs, through[id] ?: Long.MIN_VALUE)
        }
        val input = NoticeSelection(remaining.toList(), Badges.counts(states), focus, locked)
        center = center.advance(input, timeMs + 300L)
        val expected = remaining.asReversed().groupBy { it.context }
        val shade = shadeGroups(input.notices, input.focus, { it.seq }, { it.context })
        check(shade == expected.values.toList()) { "shade ordering" }
        val summaries = expected.values.map { NoticeGroup(it.first(), it.size) }
        check(center.lockStack == summaries) { "lock grouping" }
        check(center.banner == row.takeUnless { locked || focus == it.context }) { "banner eligibility" }
        check(center.badges.threads.values.sum() == remaining.size)
        check(center.badges.threads.all { (id, n) -> n == expected[id].orEmpty().size })
        check(center.badges.apps.values.sum() == remaining.size)
        check(center.badges.apps.all { (host, n) -> n == remaining.count { opening.hosts[it.context] == host } })
        if (locked) lockedChecks++
        if (center.banner != null) bannerChecks++
        multiCountChecks += summaries.count { it.count > 1 }
        if (summaries.size > 1) multiGroupChecks++
        return SurfaceSnapshot(event.at, shade, center)
    }
}

private fun compact(prefix: String): NoticeStyle<ThreadId> {
    val style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp)
    val palette = noticeStyle(false).palette.copy(title = style, detail = style, count = style)
    return NoticeStyle(palette, icon = {}) { "$prefix/${it.seq}" }
}

private class Panels {
    val state = mutableStateOf<SurfaceSnapshot?>(null)
    val banner = mutableStateOf<Row?>(null)
    var shadeOpen: ThreadId? = null
    var lockOpen: ThreadId? = null
    private val shadeCard = compact("shade")
    private val bannerCard = compact("banner")
    private val lockCard = LockStyle(compact("lock"), TextStyle.Default, TextStyle.Default, 0, wallpaper = {})

    @Composable
    fun render() {
        val input = state.value ?: return
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) {
                lockSurface(LockScreen(input.minute, input.center.lockStack), lockCard) {
                    if (it is Unlock.Open) lockOpen = it.context
                }
            }
            Box(Modifier.weight(1f)) {
                val shade = ShadeContent(input.minute.date.format(), "Empty", input.groups, Color.White, TextStyle.Default)
                shadePanel(shade, { 1f }, { it.seq }, { shadeOpen = it.context }) {
                    noticeCard(NoticeGroup(it, 1), shadeCard, onTap = null)
                }
            }
            Box(Modifier.height(80.dp)) {
                bannerOverlay(banner, bannerCard, BannerMotion(0, true)) {}
            }
        }
    }

    fun verify(view: ComposeView, snapshot: SurfaceSnapshot, step: Int) {
        shadeOpen = null
        lockOpen = null
        state.value = snapshot
        banner.value = snapshot.center.banner
        view.settleShell(12)
        val nodes = view.shellNodes()
        fun find(prefix: String) = nodes.filter { it.noticeDescription()?.startsWith("$prefix/") == true }
        fun read(prefix: String) = find(prefix).map { it.noticeDescription()?.substringAfter('/')?.toLong() }
        val locked = snapshot.center.lockStack
        val shade = snapshot.groups.flatten()
        check(read("lock") == locked.map { it.newest.seq }) { "lock order at $step" }
        check(read("shade") == shade.map { it.seq }) { "shade order at $step" }
        check(read("banner") == listOfNotNull(snapshot.center.banner?.seq)) { "banner at $step" }
        check(snapshot.minute.clock.format() in view.shellText()) { "lock clock at $step" }
        if (locked.isEmpty()) return
        check(find("lock").first().config[SemanticsActions.OnClick].action?.invoke() == true)
        check(find("shade").first().config[SemanticsActions.OnClick].action?.invoke() == true)
        check(lockOpen == locked.first().newest.context && lockOpen == shadeOpen) { "routing at $step" }
        val cards = view.rawCards()
        check(cards.size == locked.size) { "raw lock rows at $step" }
        for ((card, group) in cards.zip(locked)) {
            val texts = card.nestedText()
            val expected = listOf(group.newest.sender, group.newest.preview) +
                listOfNotNull(group.count.takeIf { it > 1 }?.toString())
            check(texts == expected) { "rendered lock count at $step nodes=${texts.size}" }
        }
    }
}

private fun SemanticsNode.tree(): Sequence<SemanticsNode> = sequence {
    yield(this@tree)
    children.forEach { yieldAll(it.tree()) }
}

private fun SemanticsNode.nestedText() =
    tree().flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }.map { it.text }.toList()

private fun ComposeView.rawCards(): List<SemanticsNode> =
    (getChildAt(0) as RootForTest).semanticsOwner.unmergedRootSemanticsNode.tree()
        .filter { it.noticeDescription()?.startsWith("lock/") == true }.toList()

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], qualifiers = "w412dp-h915dp-mdpi")
internal class SurfaceProbeTest {
    @Test
    fun fiftyLiveDeliveriesShareRenderedGroupsAndCounts() {
        val history = History(episodeProbe())
        val screen = Panels()
        withShell({ screen.render() }) { view ->
            repeat(50) { index -> screen.verify(view, history.snapshot(index), index) }
        }
        check(history.multiCountChecks > 0 && history.multiGroupChecks > 0)
        writeCounts("surface-ui", mapOf(
            "same-state-steps" to 50,
            "focus-visits" to history.focusVisits,
            "locked-steps" to history.lockedChecks,
            "banners" to history.bannerChecks,
            "grouped-counts" to history.multiCountChecks,
            "multi-group-steps" to history.multiGroupChecks,
        ))
    }
}
