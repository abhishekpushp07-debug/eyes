package studio.app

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
    fun revealedNoticePhotoOpensTheViewer() = checkNotice(hold = false)

    @Test
    fun revealedNoticePhotoHoldOpensTheMessageMenu() = checkNotice(hold = true)

    private class AtNotice : RuntimeException()

    // Stop before SlicePlayer presses the notice. The 118-observation audit remains passive.
    private fun checkNotice(hold: Boolean) {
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
                player.checkPhoto(hold)
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun SlicePlayer.checkPhoto(hold: Boolean) {
        val before = state
        val thread = checkNotNull(before.viewState.openThread)
        check(before.director.mode == DirectorMode.WAITING_FOCUS && root === activity.window.decorView)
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
        check(reveal())
        repeat(SCROLL_FRAMES) {
            frames.step()
            state.checkWaiting(before)
        }
        check(!reveal())
        val anchor = checkNotNull(state.viewState.scroll[thread])
        check(anchor != before.viewState.scroll[thread] && anchor.offset >= MIN_OFFSET)
        check(state.view.items(OpContext.InThread(thread)).any { it.seq == anchor.seq })
        val opened = nodes().single { it.id == photo.id }
        val row = checkNotNull(opened.parent)
        check(row.id == parent)
        check(description.isNotEmpty() && opened.config[SemanticsProperties.ContentDescription] == description)
        check((opened.config.getOrNull(SemanticsProperties.Focused) == true) == focus)
        check(opened.boundsInWindow == row.boundsInWindow && opened.boundsInWindow.top == strip.top)
        check(opened.boundsInWindow.height == height && opened.size.height.toFloat() == height)
        listOf(row, opened).forEach { it.checkTarget() }
        check(SemanticsActions.OnClick in opened.config && SemanticsActions.OnLongClick in opened.config)
        System.out.appendLine("notice=$PHOTO_NOTICE visible=${strip.height} touch=$touch revealed=$height")
        checkPhotoAction(opened, hold)
    }

    private fun SlicePlayer.checkPhotoAction(
        photo: SemanticsNode,
        hold: Boolean,
    ) {
        val before = state
        val row = checkNotNull(photo.parent)
        checkPendingReply(row)
        val fresh = nodes().single { it.id == photo.id && it.parent?.id == row.id }
        fresh.checkTarget()
        val key = if (hold) SemanticsActions.OnLongClick else SemanticsActions.OnClick
        val menu = words(LexKeys.LIVE_MENU_INFO)
        val viewer = words(LexKeys.MEDIA_SAVE)

        check(!reached(menu) && !reached(viewer))
        check(fresh.config[key].action?.invoke() == true)
        advanceUntil("notice photo recipient") {
            state.checkWaiting(before)
            check(state.viewState.scroll == before.viewState.scroll)
            val inViewer = root !== activity.window.decorView && reached(viewer)
            val inMenu = reached(menu)
            check(!(if (hold) inViewer else inMenu))
            if (hold) inMenu && root === activity.window.decorView else inViewer
        }
    }

    private fun SlicePlayer.reached(result: String) =
        nodes().any {
            it.visibleAtCheckpoint() && result in it.labels() &&
                SemanticsProperties.Disabled !in it.config &&
                it.config.getOrNull(SemanticsActions.OnClick)?.action != null
        }

    private fun SlicePlayer.checkPendingReply(row: SemanticsNode) {
        val before = state
        val reply = row.config[SemanticsActions.CustomActions].single { it.label == words(LexKeys.LIVE_REPLY_ACTION) }
        // The pending notice owns the next input. A Boolean alone cannot prove that a quote appeared.
        val accepted = reply.action()
        check(!accepted)
        repeat(SETTLE_FRAMES) {
            frames.step()
            state.checkWaiting(before)
            check(state.viewState.scroll == before.viewState.scroll)
        }
        val dismiss = words(LexKeys.LIVE_QUOTE_DISMISS)
        check(nodes().none { it.visibleAtCheckpoint() && dismiss in it.labels() })
        System.out.appendLine("noticeReply accepted=$accepted dismissVisible=false")
    }

    private fun SessionState.checkWaiting(before: SessionState) {
        val thread = checkNotNull(before.viewState.openThread)
        check(viewState.openThread == thread && viewState.route == before.viewState.route)
        check(director.mode == before.director.mode && director.focus == before.director.focus)
        check(director.notices == before.director.notices && committedInputs == before.committedInputs)
        check(readThrough == before.readThrough && viewState.readThrough == before.viewState.readThrough)
        check(viewState.scroll - thread == before.viewState.scroll - thread && lastRejection == null)
    }

    private companion object {
        const val SCROLL_FRAMES = 24
        const val SETTLE_FRAMES = 5
        const val LARGE = 1.3f
        const val BEFORE_FIRST = 0
        const val PHOTO_NOTICE = 104
        const val MIN_OFFSET = 0
    }
}

private fun SlicePlayer.words(key: String) = title.lexicon[key] ?: Lexicons.defaults.text(key)

private fun SemanticsNode.clippedPhoto() =
    visibleAtCheckpoint() && boundsInWindow.height < MIN_TARGET && size.height > boundsInWindow.height &&
        SemanticsProperties.ContentDescription in config &&
        generateSequence(parent) { it.parent }.any {
            it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.reverseScrolling == true &&
                it.boundsInWindow.top == boundsInWindow.top
        }

private fun SemanticsNode.checkTarget() {
    check(visibleAtCheckpoint() && SemanticsProperties.Disabled !in config)
    check(boundsInWindow.width >= MIN_TARGET && boundsInWindow.height >= MIN_TARGET)
    check(touchBoundsInRoot.width >= MIN_TARGET && touchBoundsInRoot.height >= MIN_TARGET)
}

private const val MIN_TARGET = 48f
