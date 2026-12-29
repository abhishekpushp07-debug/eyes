package studio.script.compiler.read

import java.nio.file.Files
import java.nio.file.Path

// Only the synthetic layouts in ReadingBindingTest. Production positions come from Tomlj.
internal fun fixtureLines(path: Path): Map<String, Int> = buildMap {
    var choice = -1
    var option = -1
    var item = -1
    Files.readAllLines(path).forEachIndexed { index, raw ->
        val line = raw.trim()
        val row = "choice[$choice].option[$option]"
        when {
            line.isBlank() -> Unit
            line == "[[choice]]" -> {
                choice++
                option = -1
                put("choice[$choice]", index + 1)
            }
            line == "[[choice.option]]" -> {
                option++
                put("choice[$choice].option[$option]", index + 1)
            }
            line == "]" -> item = -1
            item >= 0 -> put("$row.targets[${item++}]", index + 1)
            else -> {
                check(choice >= 0 && " = " in line)
                val table = if (option < 0) "choice[$choice]" else row
                put("$table.${line.substringBefore(" = ")}", index + 1)
                if (line == "targets = [") item = 0
            }
        }
    }
}
