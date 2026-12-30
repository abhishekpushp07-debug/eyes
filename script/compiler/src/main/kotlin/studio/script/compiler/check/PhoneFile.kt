package studio.script.compiler.check

import studio.kernel.Outcome
import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.compiler.bind.fileDeclarations
import studio.script.compiler.lower.Written
import studio.script.model.phoneColorRoles
import studio.script.model.story.PhonesTable

/** `book/phones.toml` by itself. It may say no more of the look of a phone than `title.toml` may say of its own. */
internal object PhoneFile {
    fun check(input: SeasonInput): List<Problem> {
        val file = input.books.of(PhonesTable.TABLE) ?: return emptyList()
        return guests(file) + names(file) + folders(input, file) + looks(input, file)
    }

    /** What is wrong in files.toml itself is told there. */
    private fun folders(
        input: SeasonInput,
        file: Written<PhonesTable>,
    ): List<Problem> {
        val files = input.source.fileDeclarations()
        if (files is Outcome.Err) return emptyList()
        val known =
            files
                .getOrNull()
                ?.folders
                .orEmpty()
                .map { it.id }
        return file.value.devices.flatMapIndexed { row, device ->
            device.folders.mapIndexedNotNull { place, folder ->
                if (folder in known) return@mapIndexedNotNull null
                val message = "'$folder' is no folder of files.toml: ${known.joinToString().ifEmpty { "it has none" }}."
                fault(ProblemCode.BIND_PHONE_INVALID, message, file.at("$TITLE[$row].folders[$place]"))
            }
        }
    }

    /** A name in a note means one phone: its own, or the one on which it is a guest. */
    private fun guests(file: Written<PhonesTable>): List<Problem> {
        val taken = file.value.devices.mapTo(mutableSetOf()) { it.owner }
        return file.value.devices.flatMapIndexed { row, device ->
            device.guests.mapIndexedNotNull { place, guest ->
                if (taken.add(guest)) return@mapIndexedNotNull null
                val message =
                    "'$guest' in a note means another phone already. Take the guest out and write " +
                        "'# PHONE: ${device.id}, held by $guest' in the script."
                fault(ProblemCode.BIND_PHONE_INVALID, message, file.at("$TITLE[$row].guests[$place]"))
            }
        }
    }

    /** A chat without a name could not be found in the list, and nobody could be told by voice whose it is. */
    private fun names(file: Written<PhonesTable>): List<Problem> =
        file.value.devices.flatMapIndexed { row, device ->
            device.names.filterValues(String::isBlank).keys.map { who ->
                val message = "Write the name under which this phone has saved '$who', or take '$who' out of names."
                fault(ProblemCode.BIND_PHONE_INVALID, message, file.at("$TITLE[$row].names.$who"))
            }
        }

    private fun looks(
        input: SeasonInput,
        file: Written<PhonesTable>,
    ): List<Problem> =
        file.value.devices.flatMapIndexed { row, device ->
            val look = device.profile?.validate(input.source.manifest.apps, phoneColorRoles)
            look?.problemsOrEmpty().orEmpty().filterNot(::isContrast).map { problem ->
                val key = problem.field.removePrefix(TITLE)
                problem.copy(code = ProblemCode.BIND_PHONE_INVALID, ref = file.at("$TITLE[$row].profile$key"))
            }
        }

    /** The colours of a phone lie over those of the title, so only the mixture can be measured: [PhoneLooks]. */
    fun isContrast(problem: Problem): Boolean =
        problem.code == ProblemCode.PARSE_VALUE_INVALID && problem.severity == Severity.WARNING

    private val Problem.field get() = ref?.file.orEmpty()

    /** In `title.toml` the phone is a table of this name, here it is a list of them. */
    private const val TITLE = "phone"
}
