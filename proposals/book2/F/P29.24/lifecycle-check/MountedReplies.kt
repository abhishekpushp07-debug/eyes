package studio.apps.chat

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import studio.apps.chat.MessengersA11yBindingTest.Host
import studio.apps.chat.composer.BottomRequest
import studio.apps.chat.composer.ChosenLine
import studio.apps.chat.composer.InteractionView
import studio.apps.chat.composer.OpContext
import studio.apps.chat.composer.SessionControls
import studio.apps.chat.composer.SessionState
import studio.apps.chat.live.ChatPlayback
import studio.apps.chat.live.DeadlineSlot
import studio.apps.chat.live.DeadlineStrip.Site
import studio.engine.query.OptionView
import studio.engine.session.SessionActor
import studio.engine.session.TitleSession
import studio.engine.session.postTimed
import studio.engine.session.sessionMailbox
import studio.kernel.ThreadId
import studio.ui.phone.shell.Lifecycle
import studio.ui.phone.shell.ResumeAccess

/** A synthetic serial host for the patched playback, mounted tray and save-backed publisher. */
internal class MountedReplies {
    private val room = ThreadId("question")
    private val rows = listOf(OptionView(2, "Other", false), OptionView(0, "Current", false))
    val initial = SessionState(InteractionView(0, rows, OpContext.InThread(room)))
    val actor = SessionActor(initial, sessionMailbox())
    val playback = ChatPlayback(TitleSession(actor), initial.playback)
    val life = Lifecycle()
    val access = ResumeAccess(life).also { it.onRemembered() }
    val confirmed = mutableListOf<ChosenLine>()
    private val controls = SessionControls(
        playback, CoroutineScope(Dispatchers.Unconfined), { access.current() }, { 0L }, playback.deadline,
    )

    fun tray() = controls.project(actor.state.value, BottomRequest(room), room) { confirmed.add(it) }.tray

    fun mount(host: Host, frame: SessionState = actor.state.value): DeadlineSlot.Surface? {
        val previous = playback.deadline.value
        val resumed = access.current
        val source = host.view.strip
        val active = host.owner.run
        return host.queue(Site.HEADER, rows = rows).present { header ->
            val replies = host.slot.Replies(source, header, active, { host.exits++ }) { run, index, mounted, done ->
                actor.postTimed(frame, host.owner, run, index, mounted, host::now, done)
            }
            if (!playback.publishReplies(previous, frame, replies, resumed)) return@present false
            val accepted = playback.deadline.value
            host.canSpend = {
                playback.deadline.value === accepted && accepted.available() && actor.output.canSpend(frame)
            }
            true
        }
    }
}
