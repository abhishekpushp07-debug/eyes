package studio.app.walk

import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.ContactKind
import studio.script.model.ThreadDef
import studio.script.model.ir.OpContext
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.isAnonymousNumber
import studio.ui.phone.plugin.maskedNumber

/** The way to where the story waits: past the lock, through a notice or through the launcher. [state] only says that it waits. */
internal class Way(
    private val glass: Glass,
    private val title: TitlePack,
    private val words: Lexicon,
    private val state: () -> SessionState,
) {
    /** Until the story asks for something or has ended. */
    fun toQuestion() {
        var waited = NONE
        while (waited < LONGEST) {
            val now = state()
            now.lastRejection?.let { throw Lost("Refused: ${it.message}") }
            if (now.status == SessionStatus.FAULTED) throw Lost("The story has stopped with a fault")
            if (now.waits()) return
            if (now.isElsewhere()) follow(now) else glass.pause(STEP)
            waited += STEP
        }
        throw Lost("The story has not gone on for ${LONGEST / MINUTE} minutes")
    }

    private fun SessionState.waits(): Boolean =
        status == SessionStatus.EPISODE_ENDED || director.ready != null ||
            (director.mode == DirectorMode.IDLE && !director.locked)

    private fun SessionState.isElsewhere(): Boolean =
        director.mode == DirectorMode.WAITING_FOCUS || (director.mode == DirectorMode.IDLE && director.locked)

    private fun follow(now: SessionState) {
        val notice =
            now.director.notices
                .lastOrNull()
                ?.context
        when {
            now.director.locked -> glass.press(glass.await("a way past the lock") { onLock() })
            notice is OpContext.InThread -> toThread(notice.id)
            notice is OpContext.InApp -> toApp(notice.id)
            else -> throw Lost("The story waits in a place that nothing leads to")
        }
        glass.pause(STEP)
    }

    /** The newest card, or the door itself when nobody has written. */
    private fun Glass.onLock(): Seen? =
        shown.lastOrNull { Can.PRESS in it.can && Can.DISMISS in it.can } ?: button(word("lock.unlock", "Unlock"))

    /** Through the launcher, which is always there: home, the app, the row of the conversation. */
    fun toThread(id: ThreadId) {
        if (state().director.focus == OpContext.InThread(id)) return
        val thread = title.cast.threads.single { it.id == id }
        toApp(thread.host)
        val shown = title.shownName(thread)
        glass.press(
            glass.find("the row of the conversation \"$shown\"") { row ->
                Can.PRESS in row.can && row.words.any { it.startsWith(shown) }
            },
        )
        glass.pause(STEP)
    }

    /** Home, and from there the app. */
    private fun toApp(id: AppId) {
        val app = title.manifest.apps.single { it.id == id }
        glass.press(glass.await("the home button") { button(word("phone.home", "Home")) })
        glass.pause(STEP)
        glass.press(
            glass.await("the app \"${app.label}\"") {
                button(app.label)
                    ?: shown.firstOrNull { Can.PRESS in it.can && it.words.any { w -> w.startsWith(app.label) } }
            },
        )
        glass.pause(STEP)
    }

    /** The phone writes dots where he does not know a number. */
    private fun TitlePack.shownName(thread: ThreadDef): String {
        val strangers = cast.contacts.filter { it.kind == ContactKind.UNKNOWN_NUMBER }.mapTo(mutableSetOf()) { it.id }
        return if (thread.isAnonymousNumber(strangers)) maskedNumber(thread.title) else thread.title
    }

    private fun word(
        key: String,
        usual: String,
    ): String = words.snapshot()[key]?.takeIf { it.isNotBlank() } ?: usual

    private companion object {
        const val NONE = 0L
        const val STEP = 352L
        const val MINUTE = 60_000L
        const val LONGEST = 6 * MINUTE
    }
}
