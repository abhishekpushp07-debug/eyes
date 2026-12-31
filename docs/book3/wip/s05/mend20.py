def edit(p,*rs):
    s=open(p).read()
    for a,b in rs:
        assert s.count(a)==1,(p,s.count(a),a[:90]); s=s.replace(a,b)
    open(p,'w').write(s)
edit('app/src/main/kotlin/studio/app/book3/PanelStepScreen.kt',
('''    when (step) {
        is PanelStep.Door''','''    // While his title is being read nothing stands here yet, and what lies underneath is not to be changed unseen.
    if (step !is PanelStep.Door) BackHandler {}
    when (step) {
        is PanelStep.Door'''),
('''            BackHandler { step.state.run { reply?.let(::putAway) } }
            InWordsOf(host, step.title) {
''','''            InWordsOf(host, step.title) {
                BackHandler { step.state.run { reply?.let(::putAway) } }
'''),
('''            InWordsOf(host, step.title) { AfterEpisode(step.state) }
''','''            InWordsOf(host, step.title) {
                BackHandler {
                    step.state.putOff()
                    steps.done(step)
                }
                AfterEpisode(step.state)
            }
'''))
edit('ui/settings/src/main/kotlin/studio/ui/settings/panel/AfterState.kt',('''    /** One tap and he is out, however''','''    /** Back is no answer: what is open is asked another time, and what he has written stays on his phone. */
    public fun putOff() {
        if (words.text.isNotBlank()) finish()
    }

    /** One tap and he is out, however'''))
edit('panel/src/main/kotlin/studio/panel/PanelDesk.kt',
('''    private var noticed: SessionNotice? = null
''','''    private var noticed: SessionNotice? = null
    private var putAway: List<String> = seen.textOrNull()?.lines().orEmpty()
'''),
('''        val read = seen.textOrNull()?.lines().orEmpty()
''',''),('reply.key() !in read &&','reply.key() !in putAway &&'),
('''    public fun read(reply: PanelReply): Unit = append(seen, "\\n" + reply.key())
''','''    public fun read(reply: PanelReply) {
        putAway = putAway + reply.key()
        attempt(::writeSeen)
    }

    private fun writeSeen() {
        if (putAway.isNotEmpty()) seen.replace(putAway.joinToString("\\n"))
    }
'''),
('listOf(::writePage, ::writeWords, ::writeTap)) part()','listOf(::writePage, ::writeWords, ::writeTap, ::writeSeen)) part()'))
