P='studio.script.compiler.'
B='script/compiler/src/main/kotlin/studio/script/compiler/'
N=[P+'NeedsTableTest']
def n(name,f,o,w): mutate('P51.12 '+name,'compiler',B+f,o,w,N)
n('a voice note counts as a picture','report/EpisodeNeeds.kt','is Media.Voice -> add(NeedKind.SOUND, kind, ref)','is Media.Voice -> add(NeedKind.PICTURE, kind, ref)')
n('a film counts as a picture','report/EpisodeNeeds.kt','is Media.Video -> add(NeedKind.FILM, kind, ref)','is Media.Video -> add(NeedKind.PICTURE, kind, ref)')
n('a silence note asks for a fuse','report/EpisodeNeeds.kt','StoryNote.NoAnswer::class to (NeedKind.NOTE to "silence")','StoryNote.NoAnswer::class to (NeedKind.NOTE to "fuse")')
n('a model is forgotten','report/EpisodeNeeds.kt','                "model" to NeedKind.PICTURE,\n','')
n('a paper block is forgotten','report/EpisodeNeeds.kt','                "doc" to NeedKind.PAPER,\n','')
n('new things stand last on the page','report/NeedsTable.kt','''            section("Nobody knows these yet", new)
            section("These wait for their phase and play as plain text until then", planned)
            section("These play", ready)''','''            section("These wait for their phase and play as plain text until then", planned)
            section("These play", ready)
            section("Nobody knows these yet", new)''')
n('the page counts nothing bound','report/NeedsTable.kt','${rows.count { it.bound }}','${rows.count { !it.bound }}')
n('an unknown thing plays','report/NeedsTable.kt','table[kind to name]?.state ?: NeedState.New','table[kind to name]?.state ?: NeedState.Ready')
n('a search in one paper is any search','report/EpisodeNeeds.kt','if (way.within == null && way.finds == null) "how.search" else "how.search.exact"','"how.search"')
M=[P+'BranchMapTest',P+'BranchPageTest']; Q=[P+'BranchPageTest']
def b(name,f,o,w,t=None,**k): mutate('P51.15 '+name,'compiler',B+f,o,w,t or Q,**k)
b('a fork hides its condition','report/BranchPage.kt','''<summary>${road.condition.html()} ")''','''<summary>")''')
b('a fork hides its line','report/BranchPage.kt','<small class=dim>line ${road.ref.line}</small>$mark','$mark')
b('an answer hides its flags','report/BranchPage.kt','<li>$label$wrong $flags</li>','<li>$label$wrong</li>')
b('a closed road carries no mark','report/BranchPage.kt','</small>$mark</summary>','</small></summary>')
b('not is not said','report/BranchPage.kt','(if (term.negated) "not " else "")','""')
b('nothing stands under Worth a look','report/BranchPage.kt','if (roads.isEmpty() && flags.isEmpty()) return ""','return ""')
b('the flag of a button is another','report/BranchPage.kt','data-flag=\\"${value.escaped()}\\"','data-flag=\\"${value.escaped()}x\\"') if False else None
b('a click lights nothing','x','x','x') if False else None
mutate('P51.15 a click lights only itself','compiler','script/compiler/src/main/resources/studio/branches.html','const same=on&&x.dataset.flag===b.dataset.flag','const same=on&&x===b',Q)
m=lambda name,f,o,w: mutate('P51.14 '+name,'compiler',B+f,o,w,M)
m('ends are nowhere','report/BranchMap.kt','private fun LoweredEpisode.ends(): List<SourceRef> = endings().map(sources.refs::get)','private fun LoweredEpisode.ends(): List<SourceRef> = endings().map { sources.refs.first() }')
m('a setter stands at the first line','report/BranchMap.kt','episode.setters(flag).map { episode.sources.refs[it] }','episode.setters(flag).map { episode.sources.refs.first() }')
m('a reader stands at the first line','report/BranchMap.kt','.map { episode.sources.refs[it.index] }\n                    } + asked','.map { episode.sources.refs.first() }\n                    } + asked')
