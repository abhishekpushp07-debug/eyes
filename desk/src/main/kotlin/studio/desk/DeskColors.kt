package studio.desk

import studio.script.model.PhoneColors
import studio.script.model.PhoneProfile
import studio.script.model.parsePhoneColor

/** The colours of the phone itself: the title's own in the scheme it was made for, the usual ones in the other. */
internal class DeskColors(
    phone: PhoneProfile,
    dark: Boolean,
) {
    private val own = if (dark == phone.dark) phone.tokens.mapValues { parsePhoneColor(it.value) } else emptyMap()
    private val roles = PhoneColors.defaults(dark).mapValues { (role, usual) -> own[role] ?: usual }

    /** One variable of the page for each role. */
    val css: String =
        roles.entries.joinToString("", "color-scheme:${if (dark) "dark" else "light"};") { (role, color) ->
            "--$role:#%06x%02x;".format(color and COLOR, color shr ALPHA)
        }

    private companion object {
        const val COLOR = 0xFFFFFFL
        const val ALPHA = 24
    }
}
