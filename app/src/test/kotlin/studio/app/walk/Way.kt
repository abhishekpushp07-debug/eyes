package studio.app.walk

import studio.engine.director.DirectorMode
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.kernel.AppId
import studio.kernel.Lexicon
import studio.kernel.ThreadId
import studio.script.model.AppDef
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
    private val eyes = Eyes(glass, title)

    /** Until the story asks for something or has ended. He reads what is told on the way. */
    fun toQuestion() {
        var waited = NONE
        while (waited < LONGEST) {
            val now = state()
            now.lastRejection?.let { throw Lost("Refused: ${it.message}") }
            if (now.status == SessionStatus.FAULTED) throw Lost("The story has stopped with a fault")
            if (now.waits()) return eyes.rest(now)
            eyes.look(now)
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
            now.director.locked -> glass.openLock()
            notice is OpContext.InThread -> byBanner(title.shownName(title.thread(notice.id))) { toThread(notice.id) }
            notice is OpContext.InApp -> byBanner(title.app(notice.id).label) { toApp(notice.id) }
            else -> throw Lost("The story waits in a place that nothing leads to")
        }
        glass.pause(STEP)
    }

    /** Who sees the banner taps it. It does not stay, so [launcher] is the other way. */
    private fun byBanner(
        name: String,
        launcher: () -> Unit,
    ) {
        val card = glass.shown.firstOrNull { it.isCard && it.words.last() == name }
        if (card != null) glass.press(card) else launcher()
    }

    /** The newest card that leads somewhere. Without one he swipes the lock away and looks for himself. */
    private fun Glass.openLock() {
        val leads = word("notice.opens", "opens chat")
        val card = shown.lastOrNull { Can.PRESS in it.can && it.tells(leads) }
        if (card != null) press(card) else swipeUp()
    }

    /** Through the launcher, which is always there: home, the app, the row of the conversation. */
    fun toThread(id: ThreadId) {
        if (state().director.focus == OpContext.InThread(id)) return
        val thread = title.thread(id)
        toApp(thread.host)
        // The app opens where he left it, and that can be this very conversation. Its head is no row of the list.
        if (title.isPage(thread) || state().director.focus == OpContext.InThread(id)) return
        val shown = title.shownName(thread)
        glass.press(
            glass.find("the row of the conversation \"$shown\"") { row ->
                Can.PRESS in row.can && row.words.any { it.startsWith(shown) }
            },
        )
        glass.pause(STEP)
    }

    /** The first app of that kind on this phone. */
    fun toAppOf(kind: String) =
        toApp((title.manifest.apps.firstOrNull { it.kind == kind } ?: throw Lost("No app of the kind \"$kind\"")).id)

    /** A sheet that has just come up lies over it. He puts the sheet away first. */
    private fun homeButton(): Seen {
        val name = word("phone.home", "Home")
        repeat(SHEETS) {
            glass.pause(STEP)
            glass.button(name)?.let { return it }
            glass.back()
        }
        return glass.await("the home button") { button(name) }
    }

    /** Home, and from there the app. */
    private fun toApp(id: AppId) {
        val app = title.app(id)
        glass.press(homeButton())
        glass.pause(STEP)
        glass.press(
            glass.await("the app \"${app.label}\"") {
                val icons = shown.filter { Can.PRESS in it.can && !it.isCard }
                icons.firstOrNull { it.says(app.label) }
                    ?: icons.firstOrNull { it.words.any { word -> word.startsWith(app.label) } }
            },
        )
        glass.pause(STEP)
    }

    /** A card can be put away, with a finger or under a name. */
    private val Seen.isCard: Boolean
        get() = Can.PRESS in can && (Can.DISMISS in can || word("notice.dismiss", "dismiss") in actions)

    private fun TitlePack.thread(id: ThreadId): ThreadDef = cast.threads.single { it.id == id }

    private fun TitlePack.app(id: AppId): AppDef = manifest.apps.single { it.id == id }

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
        const val SHEETS = 2
        const val MINUTE = 60_000L
        const val LONGEST = 6 * MINUTE
    }
}
