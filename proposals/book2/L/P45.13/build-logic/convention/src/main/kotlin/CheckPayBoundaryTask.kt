/** Pure predicates for the proposed build task. The :app host is separate from :apps:* story modules. */
object CheckPayBoundaryTask {
    private val restricted = setOf("kernel", "engine", "sim", "apps", "surfaces")
    // The coordinator, hub, access row and fake can expose payment types without a direct pay import.
    private val paymentReference = Regex(
        """\bstudio\.(?:(?:services\.(?:core|play)|app|ui\.hub)\.pay|""" +
            """services\.core\.(?:access\.NeedsPass|fake\.FakeStore))\b"""
    )
    private val dotted = Regex("""\s*\.\s*""")
    private val productType = Regex("""\b(Product|ProductId|ProductDetails|Entitlements?)\b""")

    private fun restricted(module: String) = module.removePrefix(":").substringBefore(':') in restricted

    private fun service(module: String) = module.removePrefix(":").substringBefore(':') == "services"

    fun forbiddenEdge(from: String, to: String) = restricted(from) && service(to)

    // Check each resolved variant separately. Even an allowed host edge is forbidden on a story path.
    fun forbiddenPath(graph: Map<String, Collection<String>>): List<String>? {
        val parent = mutableMapOf<String, String?>()
        val queue = ArrayDeque<String>()
        for (module in graph.keys) if (restricted(module)) {
            parent[module] = null
            queue.addLast(module)
        }
        while (queue.isNotEmpty()) {
            val module = queue.removeFirst()
            for (dependency in graph[module].orEmpty()) {
                if (dependency in parent) continue
                parent[dependency] = module
                if (service(dependency)) {
                    return generateSequence(dependency) { parent[it] }.toList().asReversed()
                }
                queue.addLast(dependency)
            }
        }
        return null
    }

    fun forbiddenSource(module: String, source: String): Boolean {
        if (!restricted(module)) return false
        val code = StringBuilder()
        // Template expressions contain Kotlin code. Each nested brace saves the surrounding quote, if any.
        val templates = ArrayDeque<String>()
        var quote = ""
        var depth = 0
        var i = 0
        while (i < source.length) {
            when {
                quote.isNotEmpty() -> when {
                    quote != "\"\"\"" && source[i] == '\\' -> i += 2
                    source.startsWith(quote, i) -> {
                        i += quote.length
                        // In a raw string, the last three quotes of a run close the literal.
                        if (quote == "\"\"\"") while (i < source.length && source[i] == '"') i++
                        quote = ""
                    }
                    quote != "'" && source.startsWith("\${", i) -> {
                        templates.addLast(quote)
                        quote = ""
                        i += 2
                    }
                    else -> i++
                }
                source.startsWith("/*", i) -> {
                    if (depth++ == 0) code.append(' ')
                    i += 2
                }
                depth > 0 && source.startsWith("*/", i) -> {
                    depth--
                    i += 2
                }
                depth > 0 -> i++
                source.startsWith("//", i) -> {
                    while (i < source.length && source[i] != '\n' && source[i] != '\r') i++
                }
                source[i] == '{' && templates.isNotEmpty() -> {
                    templates.addLast("")
                    code.append(source[i++])
                }
                source[i] == '}' && templates.isNotEmpty() -> {
                    quote = templates.removeLast()
                    code.append(source[i++])
                }
                source[i] == '"' || source[i] == '\'' -> {
                    quote = if (source.startsWith("\"\"\"", i)) "\"\"\"" else source[i].toString()
                    i += quote.length
                    code.append(' ')
                }
                source[i] == '`' -> {
                    val end = source.indexOf('`', i + 1)
                    if (end < 0) return true
                    code.append(source, i + 1, end)
                    i = end + 1
                }
                else -> code.append(source[i++])
            }
        }
        if (depth > 0 || quote.isNotEmpty() || templates.isNotEmpty()) return true
        return paymentReference.containsMatchIn(code.toString().replace(dotted, "."))
    }

    fun forbiddenApi(dump: String): Boolean {
        val names = dump.replace('/', '.').replace("Lstudio.", " studio.")
        return paymentReference.containsMatchIn(names) || productType.containsMatchIn(names)
    }
}
