package studio.ui.phone.scene

/** Scope to one director visit. Supply localized names, including the full absence notice when away. */
internal class ScenesA11y(
    place: String,
    mode: String,
    awayNotice: String?,
    var reducedMotion: Boolean,
    private val alternative: () -> String?,
) {
    private val heading = listOfNotNull(place, mode, awayNotice).joinToString(" ")
    private var next = -1

    /** Feed each new item to the polite live region. Identical text at two offsets is two beats. */
    fun polite(revealed: List<AwayScene.Beat>): List<String> = buildList {
        if (next < 0) {
            add(heading)
            next = 0
        }
        while (next < revealed.size) {
            val parts = revealed[next++].parts
            add(parts.joinToString(" ") { it.text })
        }
    }

    fun depthAllowed(permitted: Boolean) = permitted && !reducedMotion

    fun describeBackdrop(): String? = alternative()?.takeIf { it.isNotBlank() }

    class Button(val label: String, val press: () -> Boolean)

    /** Each enabled region carries the host's row action. Elsewhere carries the separate miss action. */
    class PointList(
        val label: String,
        regions: List<Button>,
        elsewhere: Button,
        private val confirmLabel: String,
    ) {
        private var mounted = true
        var confirmation: Button? = null
            private set
        val entries = (regions + elsewhere).map { option ->
            Button(option.label) { select(option) }
        }

        private fun select(option: Button): Boolean {
            if (!mounted) return false
            lateinit var action: Button
            action = Button("$confirmLabel ${option.label}") {
                if (confirmation !== action) return@Button false
                dispose()
                option.press()
            }
            confirmation = action
            return true
        }

        fun dispose() {
            mounted = false
            confirmation = null
        }
    }
}
