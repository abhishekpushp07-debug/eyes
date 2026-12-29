package studio.app

/** Test inputs only. A name in this set has no authority outside this menu. */
internal class SyntheticMenu(
    french: Boolean = false,
    private val permitted: Set<String> = emptySet(),
    private val languages: List<Language> = listOf(
        Language("English", true, true),
        Language("Français", true, true),
        Language("Deutsch", true, false),
        Language("Italiano", false, true),
        Language("Español", false, false),
    ),
    edits: Map<String, String> = emptyMap(),
) : EdgeUi {
    data class Language(val name: String, val complete: Boolean, val reviewed: Boolean)

    private val words = titleLexicon(
        mapOf(
            "home" to "Home", "title" to "My game", "settings" to "Settings", "play" to "Play",
            "episodes" to "Episodes", "delivery" to "Downloads", "store" to "Purchases",
            "language" to "Language", "profile" to "Profile", "achievements" to "Achievements",
            "progress" to "Progress", "picture" to "Picture", "voice" to "Recording", "object" to "Examine",
            "episode" to "Episode {number}", "later" to "Episode {number} is not out yet.",
            "source" to "Get episodes here.", "get" to "Download episode 6",
            "purchase" to "Your store keeps your purchases.", "restore" to "Restore purchases",
            "local" to "Your profile", "awards" to "Your achievements", "saved" to "Saved on this phone.",
            "sketch" to "Sketch", "description" to "Picture description",
            "sample" to "Sample voice", "transcript" to "Written version", "flat" to "Front view",
        ) + if (french) {
            mapOf(
                "title" to "Mon jeu", "episodes" to "Épisodes", "episode" to "Épisode {number}",
                "later" to "L’épisode {number} n’est pas encore disponible.",
            ) + edits
        } else {
            edits
        },
    )
    private val menus = mapOf(
        "home" to listOf("title", "settings", "play"),
        "title" to listOf("episodes", "delivery", "store", "progress"),
        "settings" to listOf("language", "profile", "achievements"),
        "play" to listOf("picture", "voice", "object"),
    )
    private val stack = mutableListOf("home")
    private var width = 360

    override fun tap(label: String) {
        stack.add(menus.getValue(stack.last()).single { words.text(it) == label })
    }

    override fun back() {
        check(stack.size > 1)
        stack.removeAt(stack.lastIndex)
    }

    override fun resize(widthDp: Int) {
        width = widthDp
    }

    override fun advance(milliseconds: Long) {
        require(milliseconds > 0)
    }

    override fun view(): EdgeView {
        val page = stack.last()
        val buttons = menus[page]
        if (buttons != null) return EdgeView(listOf(words.text(page)), buttons.map { words.text(it) })
        return when (page) {
            "episodes" -> {
                val rows = (6..8).groupBy { it <= 6 }
                fun labels(released: Boolean, key: String) =
                    rows.getValue(released).map { words.text(key, "number" to it.toString()) }
                EdgeView(labels(false, "later"), labels(true, "episode"))
            }
            "delivery" -> EdgeView(listOf(words.text("source")), listOf(words.text("get")))
            "store" -> EdgeView(listOf(words.text("purchase")), listOf(words.text("restore")))
            "language" -> EdgeView(
                listOf(words.text(page)),
                languages.filter { it.complete && it.reviewed }.map { it.name },
            )
            "profile" -> EdgeView(listOf(words.text("local")))
            "achievements" -> EdgeView(listOf(words.text("awards")))
            "progress" -> EdgeView(listOf(words.text("saved")))
            "picture" -> sample("sketch.1", "sketch", "description")
            "voice" -> sample("voice.1", "sample", "transcript")
            "object" -> EdgeView(
                listOf(words.text("flat")),
                media = listOf("2D"),
                panes = if (width >= 600) listOf("phone-in-wide-window") else listOf("phone"),
            )
            else -> error("Invalid page")
        }
    }

    private fun sample(id: String, present: String, absent: String) =
        if (id in permitted) EdgeView(listOf(words.text(present)), media = listOf(id))
        else EdgeView(listOf(words.text(absent)))
}
