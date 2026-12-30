package studio.app

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowSystemClock
import studio.engine.director.DirectorMode
import studio.engine.director.DirectorState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.TitleId
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import java.time.Duration

internal class SlicePlayer(
    private val frames: ActivityFrames,
    start: Intent? = null,
    private val finger: Boolean = false,
    private val inspect: (String, View) -> Unit = { _, _ -> },
) : AutoCloseable {
    internal var owner = Robolectric.buildActivity(StudioActivity::class.java, start).setup()
    val activity: StudioActivity get() = owner.get()
    val host: RootHost get() = checkNotNull(activity.host)
    internal var afterBlank: ((Int) -> Unit)? = null
    internal var progress: (() -> Unit)? = null
    val session: TitleSession get() = (host.state.value as RootState.InTitle).session
    val state get() = session.state.value
    val title: TitlePack get() = checkNotNull(host.title.value)
    val root: View
        get() =
            ShadowDialog
                .getLatestDialog()
                ?.takeIf { it.isShowing }
                ?.window
                ?.decorView ?: activity.window.decorView

    private val reference = referenceId()
    val episode by lazy { EpisodeOne() }

    fun boot(wanted: TitleId = reference) {
        advanceUntil("catalog") { host.startup.value != null }
        if (host.state.value !is RootState.InTitle) {
            val label =
                host.startup.value
                    ?.catalog
                    ?.getOrNull()
                    ?.single { it.entry.id == wanted }
                    ?.entry
                    ?.name
            // Every crew's test title stands in this library, so the first title may lie below the edge.
            advanceUntil("library") { nodes().any { it.action() != null } }
            select("library", checkNotNull(label))
            tap("play", "Play")
        }
        advanceUntil("player") { host.state.value is RootState.InTitle && host.title.value != null }
    }

    fun settle(count: Int = 5) = repeat(count) { frames.step() }

    fun advanceUntil(
        stage: String,
        ready: () -> Boolean,
    ) {
        val deadline = System.nanoTime() + TIMEOUT.toNanos()
        while (System.nanoTime() < deadline) {
            frames.step()
            if (ready()) return
            Thread.yield()
        }
        error("Timeout at $stage")
    }

    /** The clock on the wall and the clock of the story go on together, and a frame is drawn. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun pass() {
        ShadowSystemClock.advanceBy(Duration.ofMillis(INTERVAL))
        (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler.advanceTimeBy(INTERVAL)
        frames.step()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun reachDecision() {
        val scheduler = (RuntimeEnvironment.getApplication() as FrameApp).tasks.scheduler
        var deadline = scheduler.currentTime + MAX_REVEAL
        while (scheduler.currentTime < deadline) {
            val start = scheduler.currentTime
            progress?.invoke()
            deadline += scheduler.currentTime - start
            val before = state
            check(before.lastRejection == null && before.status != SessionStatus.FAULTED)
            val director = before.director
            when {
                director.ready != null || before.status == SessionStatus.EPISODE_ENDED -> {
                    return
                }

                director.mode == DirectorMode.WAITING_FOCUS -> {
                    openNotice()
                }

                director.mode == DirectorMode.IDLE -> {
                    return
                }

                else -> {
                    pass()
                }
            }
        }
        error("No boundary at input ${state.committedInputs}")
    }

    private fun openNotice() {
        val before = state.director
        val locked = before.locked
        val stage = if (locked) "lock" else "notice"

        fun findNotice() =
            root.sliceNodes(includeBanner = !locked).lastOrNull { node ->
                val semantics = node.config
                val live = semantics.contains(SemanticsProperties.LiveRegion)
                val descriptions = semantics.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                val lockCard = locked && descriptions.isNotEmpty()
                val pill = !locked && descriptions.any { title.isLeadingAlert(it) }
                (live || lockCard || pill) && node.action() != null && node.visibleAtCheckpoint()
            }
        advanceUntil("$stage at input ${state.committedInputs}, reveal ${before.revealed}") { findNotice() != null }
        settle(ARRIVAL_FRAMES)
        val dismissed = state.viewState.player.dismissedNotices
        press(stage, checkNotNull(findNotice()))
        openUnchangedThread(before)
        advanceUntil("focus at input ${state.committedInputs}, reveal ${before.revealed}") {
            val after = state.director
            // A dismiss-only burst can cover the waiting chat. Re-enter the decision loop for its next alert.
            state.viewState.player.dismissedNotices != dismissed || !after.waitingAt(before)
        }
    }

    private fun DirectorState.waitingAt(before: DirectorState): Boolean =
        mode == DirectorMode.WAITING_FOCUS && revealed == before.revealed && focus == before.focus

    private fun openUnchangedThread(before: DirectorState) {
        val target = before.notices.singleOrNull()?.context
        if (!before.locked && target is OpContext.InThread && before.focus != target) {
            settle(ARRIVAL_FRAMES)
            val next = state.director
            if (next.waitingAt(before) && next.notices == before.notices) {
                System.out.appendLine("Opened via launcher at input ${state.committedInputs}")
                chat(target.id)
            }
        }
    }

    fun mark(stage: String) = inspect(stage, root)

    fun nodes() = root.sliceNodes()

    fun tap(
        stage: String,
        label: String,
    ) {
        var button: SemanticsNode? = null
        advanceUntil(stage) {
            button = nodes().firstOrNull { label in it.labels() && it.action() != null }
            button != null
        }
        press(stage, checkNotNull(button))
    }

    fun press(
        stage: String,
        target: SemanticsNode,
    ) {
        mark(stage)
        if (finger) {
            activity.tapAt(target.boundsInWindow.center, stage) { settle(SHORT_PRESS) }
        } else {
            check(target.action()?.invoke() == true) { "No action at $stage" }
        }
        settle()
    }

    override fun close() = owner.close()

    private companion object {
        const val ARRIVAL_FRAMES = 26
        const val SHORT_PRESS = 3
        const val MAX_REVEAL = 360_000L
        const val INTERVAL = 352L
        val TIMEOUT: Duration = Duration.ofSeconds(DEADLINE_SECONDS)
    }
}

// The persistent pill stays actionable after a banner leaves. It must not announce the message twice.
private fun TitlePack.isLeadingAlert(label: String): Boolean {
    val turn = lexicon["notice.yourTurn"] ?: "Your turn"
    if (label.startsWith("$turn, ")) return true
    val pattern = lexicon["notice.from"] ?: "New message from {sender}"
    val prefix = pattern.substringBefore("{sender}")
    val suffix = pattern.substringAfter("{sender}", "")
    return label.startsWith(prefix) && label.endsWith(suffix) && label.length > prefix.length + suffix.length
}

// Compose still publishes OnClick while the double-tap guard has disabled confirmation.
internal fun SemanticsNode.action(): (() -> Boolean)? {
    for (node in generateSequence(this) { it.parent }) {
        if (node.config.contains(SemanticsProperties.Disabled)) return null
        node.config
            .getOrNull(SemanticsActions.OnClick)
            ?.action
            ?.let { return it }
    }
    return null
}

internal fun SemanticsNode.labels(): List<String> =
    config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
        config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
        listOfNotNull(config.getOrNull(SemanticsActions.OnClick)?.label)

private fun View.roots(): List<RootForTest> =
    when (this) {
        is RootForTest -> listOf(this)
        is ViewGroup -> (FIRST_CHILD until childCount).flatMap { getChildAt(it).roots() }
        else -> emptyList()
    }

internal fun SlicePlayer.scroll(delta: Float) {
    val action = nodes().firstNotNullOfOrNull { it.config.getOrNull(SemanticsActions.ScrollBy)?.action }
    check(action?.invoke(NO_SHIFT, delta) == true) { "No more rows" }
    settle(SCROLL_SETTLE)
}

internal fun SlicePlayer.select(
    stage: String,
    option: String,
) {
    repeat(MAX_SCROLLS) {
        val row = nodes().firstOrNull { option in it.labels() && it.action() != null }
        if (row != null) {
            press(stage, row)
            return
        }
        scroll(LIST_STEP)
    }
    error("No matching option at $stage")
}

internal const val LIST_STEP = 420f
private const val DEADLINE_SECONDS = 35L
private const val FIRST_CHILD = 0
internal const val NO_SHIFT = 0f
private const val SCROLL_SETTLE = 24
private const val MAX_SCROLLS = 20

internal fun View.sliceNodes(includeBanner: Boolean = false): List<SemanticsNode> {
    val nested = includeBanner && context.getSystemService(AccessibilityManager::class.java)?.isEnabled == true
    return buildList {
        for (root in roots()) {
            addAll(root.measuredNodes())
            if (nested && root is ViewGroup) root.addBannerButtons(this)
        }
    }
}

private fun RootForTest.measuredNodes(): List<SemanticsNode> {
    measureAndLayoutForTest()
    return semanticsOwner.getAllSemanticsNodes(true)
}

// The accessibility bridge owns a second Compose root. Never add the rest of an embedded screen.
private fun ViewGroup.addBannerButtons(nodes: MutableList<SemanticsNode>) {
    for (index in FIRST_CHILD until childCount) {
        for (root in getChildAt(index).roots()) {
            if (root is View && root.isShown) root.measuredNodes().filterTo(nodes) { it.isBannerButton() }
        }
    }
}

internal fun SemanticsNode.isBannerButton(): Boolean =
    config.getOrNull(SemanticsProperties.Role) == Role.Button &&
        SemanticsProperties.LiveRegion in config && SemanticsActions.Dismiss in config &&
        action() != null && visibleAtCheckpoint()
