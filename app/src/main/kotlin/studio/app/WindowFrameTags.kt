package studio.app

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import studio.engine.session.SessionState
import studio.render.fx.watch.FrameTag
import studio.script.model.ir.OpContext
import studio.ui.phone.shell.PhoneFrameTag

/** Combine the last committed shell with the director. A detached phone clears its contribution. */
internal class WindowFrameTags {
    private val page = MutableStateFlow<PhoneFrameTag?>(null)
    val publish: (PhoneFrameTag?) -> Unit = { page.value = it }

    fun observe(states: Flow<FrameTag>): Flow<FrameTag> =
        states
            .distinctUntilChanged()
            .combine(page) { story, phone -> story.withPhone(phone) }
            .distinctUntilChanged()
}

private fun FrameTag.withPhone(phone: PhoneFrameTag?): FrameTag {
    if (phone == null) return this
    return FrameTag(phone.screen.name.lowercase(), surface ?: phone.surface?.name?.lowercase())
}

internal fun SessionState.frameTag(): FrameTag {
    val screen =
        when {
            director.locked -> "lock"
            director.scene != null -> "scene"
            director.focus is OpContext.InThread -> "chat"
            director.focus is OpContext.InApp -> "app"
            else -> "home"
        }
    val surface =
        when {
            director.gate != null -> "gate"
            director.recap != null -> "recap"
            director.ending != null -> "ending"
            else -> null
        }
    return FrameTag(screen, surface)
}
