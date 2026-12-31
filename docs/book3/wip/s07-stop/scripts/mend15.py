R='/home/user/w2/apps/files/src/main/kotlin/studio/apps/files/'
def sub(f,pairs):
    s=open(R+f).read()
    for a,b in pairs:
        assert s.count(a)==1,(f,s.count(a),a)
        s=s.replace(a,b)
    open(R+f,'w').write(s)
sub('doc/TypedPage.kt',[
('''    private val habits: TypeHabits? = null,
) {
''','''    private val habits: TypeHabits? = null,
    /** How many paragraphs this machine has counted on the pages before. */
    private val before: Int = FIRST,
) {
'''),
('''        val result = persistentListOf<DocumentLine>().builder()
        paragraphs.forEachIndexed { paragraph, text ->
            text.lineSequence().forEachIndexed { line, content ->
                val prefix = if (line == FIRST) number(paragraph + ONE) else ""
''','''        val result = persistentListOf<DocumentLine>().builder()
        var counted = before
        paragraphs.forEachIndexed { paragraph, text ->
            text.lineSequence().forEachIndexed { line, content ->
                // A machine counts every line somebody ended, here as on the table of the tools.
                val typed = habits != null && content.isNotBlank()
                val prefix = if (typed) number(++counted) else if (habits == null && line == FIRST) number(paragraph + ONE) else ""
'''),
])
sub('DocumentSource.kt',[
('''    return raw.map {
        TypedPage(template, listOf((it as? JsonPrimitive)?.content ?: return emptyList()), habits = habits)
    }
''','''    var counted = 0
    return raw.map {
        val written = (it as? JsonPrimitive)?.content ?: return emptyList()
        val before = counted
        counted += written.lines().count(String::isNotBlank)
        TypedPage(template, listOf(written), habits = habits, before = before)
    }
'''),
])
