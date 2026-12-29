package studio.surfaces

import studio.ui.phone.pick.WordConfirmation.Selection

/** One retained picker slot. Touch and speech both use the same selection text and answer action. */
internal class WordReading(startHere: String, endHere: String, useAsAnswer: String) {
    private val semantics = ReadingSemantics(startHere, endHere, useAsAnswer)
    private var active = Any()

    class Page internal constructor(
        private val page: ReadingSemantics.Page,
        private val current: () -> Boolean,
        val dismiss: () -> Unit,
    ) {
        val rows get() = if (current()) page.rows else emptyList()
        val selection get() = if (current()) page.selection else null
        val answer get() = if (current()) page.answer else null
    }

    /** Rebind after each gesture or semantic edit. Read selection at announcement time. */
    fun bind(picker: Selection): Page? {
        val previous = active
        val state = picker.state
        fun unmarked() = picker.live() && state.range == null
        val preview = if (state.range == null) null else picker.preview() ?: return null
        val text = if (preview == null) {
            if (!unmarked()) return null
            null
        } else preview.text ?: return null
        if (active !== previous) return null

        val token = Any()
        active = token
        fun current(): Boolean {
            if (active !== token) return false
            val live = if (preview == null) unmarked() else preview.text != null
            return live && active === token
        }

        val page = semantics.words(
            state.words, text, ::current,
            start = {
                state.beginDrag(it)
                true
            },
            end = {
                state.dragTo(it)
                true
            },
            confirm = { preview?.press { active === token } == true },
        )
        return Page(page, ::current) {
            page.dismiss()
            if (active === token) active = Any()
        }
    }
}
