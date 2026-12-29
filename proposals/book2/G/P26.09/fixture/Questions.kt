package studio.script.model.ir

import studio.kernel.AppId

sealed interface Target {
    data class App(val id: AppId) : Target
}

data class Details(val of: Target) : Target
enum class Presentation { TOOL, ACTION }
enum class Resolution { RETRY }
data class OptionDef(val key: String, val targets: List<Target>)
data class InteractionDef(
    val present: Presentation,
    val key: String,
    val resolution: Resolution,
    val label: String,
    val hint: String?,
    val options: List<OptionDef>,
)
