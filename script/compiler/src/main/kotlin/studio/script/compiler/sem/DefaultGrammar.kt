package studio.script.compiler.sem

import studio.script.model.TitleManifest

public object EventKinds {
    public const val NARRATION: String = "narration"
    public const val CARD: String = "card"
    public const val REMINDER: String = "reminder"
}

@Suppress("UNUSED_PARAMETER")
internal fun defaultRules(title: TitleManifest): List<EventRule> =
    listOf(EventRule(EventKinds.REMINDER, "Reminder · \"(?<label>.+)\""))
