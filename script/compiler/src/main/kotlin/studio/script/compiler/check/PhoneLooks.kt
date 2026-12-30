package studio.script.compiler.check

import studio.kernel.Problem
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
        val manifest = input.source.manifest

        fun faults(look: PhoneProfile) =
            look.validate(manifest.apps, phoneColorRoles).problemsOrEmpty().filter(PhoneFile::isContrast)
        val told = faults(manifest.phone).map { it.message }
        return phones.table(file.value).devices.flatMapIndexed { index, device ->
            val look = device.profile?.takeIf { phones.looksItsOwn(device.id) } ?: return@flatMapIndexed emptyList()
            faults(look).filter { it.message !in told }.map {
                val key =
                    it.ref
                        ?.file
                        .orEmpty()
                        .removePrefix("phone")
                it.copy(ref = file.at("phone[$index].profile$key"))
            }
        }
    }
}
