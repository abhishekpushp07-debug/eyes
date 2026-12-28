package studio.app

import android.view.View
import android.view.inspector.WindowInspector
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ir.OpContext

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = FrameApp::class, qualifiers = "w412dp-h915dp-mdpi")
internal class NoticePhotoRecipientTest {
    @get:Rule val frames = ActivityFrames()

    @Test
    fun revealedNoticePhotoOpensTheViewer() = checkNotice { checkPhoto(hold = false) }

    @Test
    fun revealedNoticePhotoHoldOpensTheMessageMenu() = checkNotice { checkPhoto(hold = true) }

    @Test
    fun clippedNoticePhotoOpensFromMore() = checkNotice { checkMore(hold = false) }

    @Test
    fun clippedNoticePhotoHoldFromMore() = checkNotice { checkMore(hold = true) }

    private class AtNotice : RuntimeException()

    // Stop before SlicePlayer presses the notice. The 118-observation audit remains passive.
    private fun checkNotice(exercise: SlicePlayer.() -> Unit) {
        var observation = BEFORE_FIRST
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(LARGE)
            SlicePlayer(frames) { stage, _ ->
                if (++observation == PHOTO_NOTICE) {
                    check(stage == "notice")
                    throw AtNotice()
                }
            }.use { player ->
                assertThrows(AtNotice::class.java) { player.playEpisodeOne() }
                check(player.state.director.mode == DirectorMode.WAITING_FOCUS)
                check(player.root === player.activity.window.decorView)
                player.exercise()
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun SlicePlayer.checkPhoto(hold: Boolean) {
        val before = state
        val thread = checkNotNull(before.viewState.openThread)
        val photo = nodes().single { it.clippedPhoto() }
        val strip = photo.boundsInWindow
        val parent = checkNotNull(photo.parent).id
        val touch = photo.touchBoundsInRoot.height
        val height = photo.size.height.toFloat()
        val description = photo.config[SemanticsProperties.ContentDescription]
        val focus = photo.config.getOrNull(SemanticsProperties.Focused) == true
        val show = words(LexKeys.MEDIA_SHOW_IN_CHAT)
        val button =
            nodes().single { it.visibleAtCheckpoint() && show in it.labels() && it.boundsInWindow.top == strip.top }
        button.checkTarget()
        check(!button.touchBoundsInRoot.overlaps(photo.boundsInRoot))
        val reveal = checkNotNull(button.action())
        System.out.appendLine("noticePath=$PHOTO_NOTICE hold=$hold")
        traceReveal(photo, reveal)
        check(!reveal())
        val anchor = checkNotNull(state.viewState.scroll[thread])
        check(anchor != before.viewState.scroll[thread] && anchor.offset >= MIN_OFFSET)
        check(state.view.items(OpContext.InThread(thread)).any { it.seq == anchor.seq })
        val opened = nodes().single { it.id == photo.id }
        val row = checkNotNull(opened.parent)
        check(row.id == parent)
        check(description.isNotEmpty())
        check(opened.config[SemanticsProperties.ContentDescription] == description)
        check((opened.config.getOrNull(SemanticsProperties.Focused) == true) == focus)
        check(opened.boundsInWindow == row.boundsInWindow && opened.boundsInWindow.top == strip.top)
        check(opened.boundsInWindow.height == height && opened.size.height.toFloat() == height)
        listOf(row, opened).forEach { it.checkTarget() }
        check(SemanticsActions.OnClick in opened.config && SemanticsActions.OnLongClick in opened.config)
        System.out.appendLine("notice=$PHOTO_NOTICE visible=${strip.height} touch=$touch revealed=$height")
        checkPendingReply(opened)
        val fresh = nodes().single { it.id == opened.id && it.parent?.id == row.id }
        fresh.checkTarget()
        val key = if (hold) SemanticsActions.OnLongClick else SemanticsActions.OnClick
        checkRecipient(hold, checkNotNull(fresh.config[key].action))
    }

    private fun SlicePlayer.traceReveal(
        photo: SemanticsNode,
        reveal: () -> Boolean,
    ) {
        val before = state
        val thread = checkNotNull(before.viewState.openThread)
        val origin = photo.positionInRoot.y
        val missing = photo.boundsInRoot.top - origin
        val axis =
            generateSequence(photo.parent) { it.parent }
                .mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange) }
                .first { it.reverseScrolling }
        val start = axis.value()
        val accepted = reveal()
        System.out.appendLine("notice=$PHOTO_NOTICE missing=$missing accepted=$accepted axis=$start")
        check(accepted)
        var previous = before.viewState.scroll[thread]
        repeat(SCROLL_FRAMES) { frame ->
            frames.step()
            val mounted = photo.takeIf { it.layoutInfo.isAttached && it.layoutInfo.isPlaced }
            val delta = mounted?.positionInRoot?.y?.minus(origin)
            val current = state
            val anchor = current.viewState.scroll[thread]
            System.out.appendLine(
                "notice=$PHOTO_NOTICE frame=$frame dy=$delta visible=${mounted?.boundsInRoot?.height} " +
                    "axis=${axis.value()} changed=${anchor != previous} seq=${anchor?.seq} offset=${anchor?.offset}",
            )
            current.checkWaiting(before)
            previous = anchor
        }
        check(photo.positionInRoot.y - origin == missing)
    }

    private fun SlicePlayer.checkMore(hold: Boolean) {
        val before = state
        val photo = nodes().single { it.clippedPhoto() }
        val row = checkNotNull(photo.parent)
        val description = photo.config[SemanticsProperties.ContentDescription].single().also { check(it.isNotBlank()) }
        check(SemanticsActions.OnClick !in photo.config && SemanticsActions.OnLongClick !in photo.config)
        checkPendingReply(photo)
        val popup = openMore(hold, FIRST_OPEN, description) { checkPending(before) }
        val items = popup.sliceNodes()
        val locked = items.item(words(LexKeys.LIVE_REPLY_ACTION), description)
        check(SemanticsProperties.Disabled in locked.config && SemanticsActions.OnClick !in locked.config)
        val key = noticeKey(hold)
        val stale = items.item(words(key), description).directClick()
        val show = items.item(words(LexKeys.CHAT_EARLIER_MESSAGE), words(LexKeys.MEDIA_SHOW_IN_CHAT)).directClick()
        popup.dismissOutside()
        check(!stale() && !show())
        advanceUntil("dismiss More") {
            checkPending(before)
            popup !in WindowInspector.getGlobalWindowViews()
        }
        check(!stale() && !show())
        checkPending(before)
        val same = nodes().single { it.clippedPhoto() }
        check(same.id == photo.id && same.parent?.id == row.id)
        check(same.config[SemanticsProperties.ContentDescription].single() == description)
        val reopened = openMore(hold, REOPEN, description) { checkPending(before) }
        check(!stale() && !show())
        val options = reopened.sliceNodes()
        val fresh = options.item(words(key), description).directClick()
        val competing = options.item(words(noticeKey(!hold)), description).directClick()
        val reveal = options.item(words(LexKeys.CHAT_EARLIER_MESSAGE), words(LexKeys.MEDIA_SHOW_IN_CHAT)).directClick()
        checkPending(before)
        checkSelection(hold, fresh, listOf(competing, reveal)) { check(!stale() && !show()) }
    }

    private fun SlicePlayer.checkSelection(
        hold: Boolean,
        fresh: () -> Boolean,
        others: List<() -> Boolean>,
        checkDismissed: () -> Unit,
    ) {
        val before = state
        checkRecipient(hold) {
            val accepted = fresh()
            check(!fresh() && others.none { it() }) { "More accepted a second selection before disposal" }
            accepted
        }
        val recipient = root
        check(!fresh() && others.none { it() })
        checkDismissed()
        val expected = words(if (hold) LexKeys.LIVE_MENU_INFO else LexKeys.MEDIA_SAVE)
        val wrong = words(if (hold) LexKeys.MEDIA_SAVE else LexKeys.LIVE_MENU_INFO)
        for (frame in BEFORE_FIRST..SETTLE_FRAMES) {
            if (frame > BEFORE_FIRST) frames.step()
            checkPending(before)
            check(root === recipient && recipient.reached(expected))
            check(!recipient.reached(wrong) && !activity.window.decorView.reached(wrong))
        }
    }

    private fun SlicePlayer.checkRecipient(
        hold: Boolean,
        choose: () -> Boolean,
    ) {
        val before = state
        val menu = words(LexKeys.LIVE_MENU_INFO)
        val viewer = words(LexKeys.MEDIA_SAVE)
        check(!root.reached(menu) && !root.reached(viewer))
        check(choose())
        advanceUntil("notice photo recipient") {
            checkPending(before)
            val inViewer = root !== activity.window.decorView && root.reached(viewer)
            val inMenu = root.reached(menu) || activity.window.decorView.reached(menu)
            check(!(if (hold) inViewer else inMenu))
            if (hold) inMenu && root === activity.window.decorView else inViewer
        }
    }

    private fun SlicePlayer.checkPendingReply(photo: SemanticsNode) {
        val before = state
        // The pending notice owns the next input. A Boolean alone cannot prove that a quote appeared.
        val reply = photo.messageReply(words(LexKeys.LIVE_REPLY_ACTION))
        val accepted = reply.action()
        check(!accepted)
        repeat(SETTLE_FRAMES) { frame ->
            frames.step()
            if (frame == RETRY_FRAME) check(!reply.action())
            checkPending(before)
        }
        System.out.appendLine("noticeReply accepted=$accepted dismissVisible=false")
    }

    private fun SlicePlayer.checkPending(before: SessionState) {
        state.checkWaiting(before)
        check(state.viewState.scroll == before.viewState.scroll)
        val dismiss = words(LexKeys.LIVE_QUOTE_DISMISS)
        val mounted = activity.window.decorView.sliceNodes()
        check(mounted.none { it.visibleAtCheckpoint() && dismiss in it.labels() })
    }

    private fun SessionState.checkWaiting(before: SessionState) {
        val thread = checkNotNull(before.viewState.openThread)
        check(playback == before.playback && view.revealed == before.view.revealed)
        check(viewState.openThread == thread && viewState.route == before.viewState.route)
        check(director.mode == before.director.mode && director.focus == before.director.focus)
        check(director.notices == before.director.notices && committedInputs == before.committedInputs)
        check(readThrough == before.readThrough && viewState.readThrough == before.viewState.readThrough)
        check(viewState.scroll - thread == before.viewState.scroll - thread && lastRejection == null)
    }

    private companion object {
        const val RETRY_FRAME = 1
        const val FIRST_OPEN = 1
        const val REOPEN = 2
        const val SCROLL_FRAMES = 24
        const val SETTLE_FRAMES = 5
        const val LARGE = 1.3f
        const val BEFORE_FIRST = 0
        const val PHOTO_NOTICE = 104
        const val MIN_OFFSET = 0
    }
}

internal fun SlicePlayer.words(key: String) = title.lexicon[key] ?: Lexicons.defaults.text(key)

private fun SemanticsNode.clippedPhoto() =
    visibleAtCheckpoint() && boundsInWindow.height < MIN_TARGET && size.height > boundsInWindow.height &&
        SemanticsProperties.ContentDescription in config &&
        generateSequence(parent) { it.parent }.any {
            it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.reverseScrolling == true &&
                it.boundsInWindow.top == boundsInWindow.top
        }

// A source wrapper can sit between the image and its Reply owner. Never search neighbouring messages.
private fun SemanticsNode.messageReply(label: String) =
    generateSequence(parent) { it.parent }
        .takeWhile { it.positionInRoot == positionInRoot && SemanticsProperties.VerticalScrollAxisRange !in it.config }
        .flatMap { it.config.getOrNull(SemanticsActions.CustomActions).orEmpty() }
        .single { it.label == label }

private fun SemanticsNode.checkTarget() {
    check(SemanticsProperties.Disabled !in config)
    checkSize()
}

internal fun SemanticsNode.checkSize() {
    check(visibleAtCheckpoint()) { "Hidden target id=$id" }
    check(shortSide() == null) { "Undersized target id=$id first=${shortSide()}" }
}

internal fun SemanticsNode.shortSide(): String? =
    when {
        !(boundsInWindow.width >= MIN_TARGET) -> "windowWidth"
        !(boundsInWindow.height >= MIN_TARGET) -> "windowHeight"
        !(touchBoundsInRoot.width >= MIN_TARGET) -> "touchWidth"
        !(touchBoundsInRoot.height >= MIN_TARGET) -> "touchHeight"
        else -> null
    }

internal fun SemanticsNode.directClick(): () -> Boolean {
    checkTarget()
    return checkNotNull(config[SemanticsActions.OnClick].action)
}

private const val MIN_TARGET = 48f
