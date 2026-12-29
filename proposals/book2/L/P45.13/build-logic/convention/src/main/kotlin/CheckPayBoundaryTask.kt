/** Pure predicates for the proposed build task. The :app host is separate from :apps:* story modules. */
object CheckPayBoundaryTask {
    private val restricted = setOf("kernel", "engine", "sim", "apps", "surfaces")
    private val payPackage = Regex("""\bstudio\.services\.(core|play)\.pay\b""")
    private val dotted = Regex("""\s*\.\s*""")
    private val productType = Regex("""\b(Product|ProductId|ProductDetails|Entitlements?)\b""")

    private fun restricted(module: String) = module.removePrefix(":").substringBefore(':') in restricted

    fun forbiddenEdge(from: String, to: String) =
        restricted(from) && to.removePrefix(":").substringBefore(':') == "services"

    fun forbiddenSource(module: String, source: String): Boolean {
        if (!restricted(module)) return false
        val code = StringBuilder()
        var depth = 0
        var i = 0
        while (i < source.length) {
            when {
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
                source.startsWith("\"\"\"", i) -> {
                    val end = source.indexOf("\"\"\"", i + 3)
                    if (end < 0) return true
                    code.append(' ')
                    i = end + 3
                }
                source[i] == '"' || source[i] == '\'' -> {
                    val quote = source[i++]
                    while (i < source.length && source[i] != quote) i += if (source[i] == '\\') 2 else 1
                    i++
                    code.append(' ')
                }
                source[i] == '`' -> i++
                else -> code.append(source[i++])
            }
        }
        return payPackage.containsMatchIn(code.toString().replace(dotted, "."))
    }

    fun forbiddenApi(dump: String): Boolean {
        val names = dump.replace('/', '.').replace("Lstudio.", "studio.")
        return payPackage.containsMatchIn(names) || productType.containsMatchIn(names)
    }
}
