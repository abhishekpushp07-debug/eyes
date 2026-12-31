package studio.ui.phone.shell

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import studio.engine.phone.Phones
import studio.engine.phone.on
import studio.script.model.PhoneProfile
import studio.script.model.pack.TitlePack
import studio.script.model.parsePhoneColor
import studio.script.model.story.Device
import studio.ui.kit.tokens.ColorTokens

/**
 * What tells one phone from another before a word is read. [title] is the title as this phone shows it: whoever reads the
 * look of the title reads the look of the phone in the hand, and need not know that there is another.
 */
@Immutable
internal data class PhoneLook(
    val case: Color,
    val title: TitlePack? = null,
    /** One phone alone needs no mark of its own. */
    val edge: Boolean = false,
) {
    val profile: PhoneProfile? = title?.manifest?.phone

    /** The light that is still in its screen when it has just gone out. */
    val glow: Color by lazy {
        val base = if (profile?.dark == false) ColorTokens.Light else ColorTokens.Dark
        base.withOverrides(profile?.tokens.orEmpty()).value.surface0
    }
}

/** The title as the phone in hand shows it, for a surface that knows nothing of the installation. Null where it is one phone. */
public val LocalPhoneTitle: ProvidableCompositionLocal<TitlePack?> = staticCompositionLocalOf { null }

/**
 * Its colours, and everybody under the name that is saved on it. The compiler has already filled in from the title what the
 * writer left out of the profile.
 */
internal fun Device.look(title: TitlePack): PhoneLook {
    val phones = Phones.all(title)
    val look = profile ?: title.manifest.phone
    val case = look.chosen ?: free(phones)[phones.indexOf(this)]
    return PhoneLook(case, title.on(id).copy(manifest = title.manifest.withPhone(look)), phones.size > ONE)
}

private val PhoneProfile.chosen: Color? get() = parsePhoneColor(case)?.let { Color(it) }

/** For each phone the colour of its place in the file, or one that is left where another phone has chosen that one. */
private fun free(phones: List<Device>): List<Color> {
    val chosen = phones.map { it.profile?.chosen }
    val taken = chosen.filterNotNull().toMutableSet()
    val kept = phones.indices.map { at -> cases[at.mod(cases.size)].takeIf { chosen[at] == null && taken.add(it) } }
    return kept.mapIndexed { at, case ->
        case ?: chosen[at] ?: cases.firstOrNull(taken::add) ?: cases[at.mod(cases.size)]
    }
}

private const val ONE = 1

/** For a phone without a colour of its own, in the order of the file. Each stands out on a dark and on a light screen. */
@Suppress("MagicNumber")
private val cases =
    listOf(0xFFB8683C, 0xFF3F7CB8, 0xFF4F8A4F, 0xFF8E63B5, 0xFFBF5573, 0xFF2F8C8C).map { Color(it) }
