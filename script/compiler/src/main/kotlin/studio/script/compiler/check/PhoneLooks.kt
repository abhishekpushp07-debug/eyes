package studio.script.compiler.check

import studio.kernel.PhoneId
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.lower.Written
import studio.script.compiler.resolve.PhoneCast
import studio.script.model.PhoneProfile
import studio.script.model.phoneColorRoles
import studio.script.model.story.PhonesTable

/** Whether every phone can be read, as closely as title.toml, whose own faults are told there. [PhoneFile] has the rest. */
internal object PhoneLooks {
    fun check(
        input: SeasonInput,
        phones: PhoneCast,
    ): List<Problem> {
        val file = input.books.of(PhonesTable.TABLE) ?: return emptyList()
        return pale(input, phones, file) + alike(phones, file)
    }

    private fun pale(
        input: SeasonInput,
        phones: PhoneCast,
        file: Written<PhonesTable>,
    ): List<Problem> {
        val manifest = input.source.manifest

        fun faults(look: PhoneProfile) =
            look.validate(manifest.apps, phoneColorRoles).problemsOrEmpty().filter(PhoneFile::isContrast)
        val told = faults(manifest.phone).map { it.message }
        return phones.table(file.value).devices.flatMapIndexed { index, device ->
            faults(device.profile ?: return@flatMapIndexed emptyList()).filter { it.message !in told }.map {
                val key =
                    it.ref
                        ?.file
                        .orEmpty()
                        .removePrefix("phone")
                it.copy(ref = file.at("phone[$index].profile$key"))
            }
        }
    }

    /** Who takes up another phone sees its wall before he reads a word. Two that are the same leave him in doubt whose it is. */
    private fun alike(
        phones: PhoneCast,
        file: Written<PhonesTable>,
    ): List<Problem> {
        val seen = mutableMapOf<Any, PhoneId>()
        return phones.table(file.value).devices.mapIndexedNotNull { index, device ->
            val look = device.profile ?: return@mapIndexedNotNull null
            val ground = look.dark to look.tokens.filterKeys(GROUND::contains)
            val first = seen.getOrPut(look.lockWallpaper ?: look.wallpaper ?: ground) { device.id }
            val message =
                "The phone '${device.id}' has the same lock screen as '$first', so the player cannot see whose phone " +
                    "he holds. Give it a 'wallpaper' of its own under [phone.profile]"
            // Not STORY_PHONE_UNSURE: that one asks the writer whose phone it is, and until it is answered no season moves in.
            Problem(ProblemCode.BIND_PHONE_INVALID, Severity.WARNING, message, file.at("phone[$index]"))
                .takeIf { first != device.id }
        }
    }

    /** What stands behind the clock of a phone without a picture. */
    private val GROUND = setOf("surface0", "surface3")
}
