package studio.ui.hub.delivery

/** Retain one instance per exact attempt through ordinary redraws. Retire it with its row on replacement. */
class DeliverySemantics(
    private val row: DeliveryRow,
    private val percent: (Int) -> String,
    private val failure: (String, String) -> String,
) {
    class Node internal constructor(
        val description: String,
        val label: String?,
        val click: (() -> Boolean)?,
        val announcement: String?,
    )

    private var quarter = -1
    private var announcedFailure = false

    /** The writer supplies failure evidence for this attempt. An ordinary missing file is silent. */
    fun read(failed: Boolean): Node? {
        val display = row.observe() ?: return null
        val action = display.button
        val click = action?.let { { row.press(display) } }
        val reached = display.progress?.let { (it * 4).toInt() }
        val announce = when {
            reached != null && reached > quarter -> {
                quarter = reached
                percent(quarter * 25)
            }
            failed && !announcedFailure && action != null && display.action == DeliveryAction.Fetch -> {
                announcedFailure = true
                failure(display.message, action)
            }
            else -> null
        }
        if (row.observe() !== display) return null
        return Node(display.message, action, click, announce)
    }
}
