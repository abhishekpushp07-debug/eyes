package studio.script.compiler.check

import studio.kernel.Problem
import studio.kernel.ProblemCode
import studio.kernel.Severity
import studio.script.model.phoneColorRoles
import studio.script.model.story.PhonesTable

/** `book/phones.toml` may say no more of the look of a phone than `title.toml` may say of its own. */
internal object PhoneFile {
    fun check(input: SeasonInput): List<Problem> {
        val file = input.books.of(PhonesTable.TABLE) ?: return emptyList()
        return file.value.devices.flatMapIndexed { row, device ->
            val look = device.profile?.validate(input.source.manifest.apps, phoneColorRoles)
            look?.problemsOrEmpty().orEmpty().filterNot(::isContrast).map { problem ->
                val key = problem.field.removePrefix(TITLE)
                problem.copy(code = ProblemCode.BIND_PHONE_INVALID, ref = file.at("$TITLE[$row].profile$key"))
            }
        }
    }

    /** The colours of a phone lie over those of the title, so only the mixture can be measured: [PhoneLooks]. */
    fun isContrast(problem: Problem): Boolean =
        problem.code == ProblemCode.PARSE_VALUE_INVALID && problem.severity == Severity.WARNING

    private val Problem.field get() = ref?.file.orEmpty()

    /** In `title.toml` the phone is a table of this name, here it is a list of them. */
    private const val TITLE = "phone"
}
