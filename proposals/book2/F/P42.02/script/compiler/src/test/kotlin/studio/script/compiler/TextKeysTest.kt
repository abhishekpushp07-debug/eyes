package studio.script.compiler

import studio.script.compiler.text.InventoryMatch
import studio.script.compiler.text.matchTextInventory

private data class Leaf(
    val path: String,
    val text: String,
    val episode: Int? = null,
    val speaker: String? = null,
    val kind: String = "label",
)

public object TextKeysTest {
    @JvmStatic
    public fun main(args: Array<String>) {
        val a = Leaf("line/0", "same", 1, "left", "message")
        val b = a.copy(path = "line/1")
        val title = Leaf("header", "e\u0301")
        val source = listOf("a" to a, "A" to b, "t" to title)
        val walk = listOf(title, b, a)
        val ready = matchTextInventory(source, walk, Leaf::path)
        check(ready == InventoryMatch.Ready(mapOf("line/0" to "a", "line/1" to "A", "header" to "t")))
        val aliases = listOf("a" to a, "a" to b)
        check(aliases.toMap().size == 1)
        check(matchTextInventory(aliases, listOf(b), Leaf::path) is InventoryMatch.Invalid)
        check(matchTextInventory(aliases.reversed(), listOf(a), Leaf::path) is InventoryMatch.Invalid)
        check(matchTextInventory(source + ("z" to a), walk, Leaf::path) is InventoryMatch.Invalid)
        check(matchTextInventory(source, listOf(a, b, b), Leaf::path) is InventoryMatch.Invalid)
        check(matchTextInventory(source, walk.drop(1), Leaf::path) is InventoryMatch.Invalid)
        check(matchTextInventory(source, walk + a.copy(path = "extra"), Leaf::path) is InventoryMatch.Invalid)
        val changes = listOf(
            title.copy(text = "é"), title.copy(episode = 0), title.copy(speaker = "left"), title.copy(kind = "hint"),
        )
        for (changed in changes) {
            check(matchTextInventory(source, listOf(changed, a, b), Leaf::path) is InventoryMatch.Invalid)
        }
        println("Text inventory checks passed")
    }
}
