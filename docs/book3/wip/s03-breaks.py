"""s03-breaks.py: the deliberate breaks of S03. Run it in the root of a worktree of your own, never land a break.

  python3 docs/book3/wip/s03-breaks.py check          which breaks still find their line in this tree
  python3 docs/book3/wip/s03-breaks.py B1 T3 ...      puts breaks in; then run the tests, one or a few breaks a round
  git checkout -q -- <files it named>                 takes them out (commit or save your own work in those files first)

Only N2, N3, N4 and H1 have run (30 December, :engine and :script:compiler): each was caught, with the tests of s03-second-reader.patch.
A page for outside apps, F S kept pages in apps/files and the clock, E N kept pages in compiler and engine, T touch audit, U audit at rest,
B arrow of the chat (B7 to B11 need s03-arrow-counts.patch), O more on the kept pages, H1 who hears a phone, 1 2 3 the rounds for P53.15 to .20 and P61.18.
"""
import sys
U='ui/phone/src/main/kotlin/studio/ui/phone/'; F='apps/files/src/main/kotlin/studio/apps/files/'
C='apps/chat/src/main/kotlin/studio/apps/chat/'; T='ui/testkit/src/main/kotlin/studio/ui/testkit/audit/'
E='engine/src/main/kotlin/studio/engine/'; S='script/compiler/src/main/kotlin/studio/script/compiler/'
A='app/src/test/kotlin/studio/app/'
M={
'A1':(U+'shell/InstalledDesktop.kt','apps.keys - unknown.value','(apps.keys - unknown.value) + apps.keys'),
'A2':(U+'outside/OutsideApp.kt','rememberScrollState(Int.MAX_VALUE)\n        LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { scroll.scrollTo(it) } }','rememberScrollState(NONE)\n        LaunchedEffect(scroll) { snapshotFlow { scroll.maxValue }.collect { scroll.scrollTo(NONE) } }'),
'A3':(U+'notify/SessionNotices.kt','if (current.director.locked) session.intent(Intent.Unlock(notice))','if (current.director.locked && notice != null) session.intent(Intent.Unlock(notice))'),
'A4':(U+'outside/OutsidePage.kt','return view.sentBy(app.label).count { it.seq !in seen } +','return view.items(OpContext.InThread(studio.kernel.ThreadId("chat"))).count { it is Item.Pill && it.seq !in seen } +'),
'A5':(U+'shell/AskedPermission.kt',' && event.fields["app"] == app',''),
'A6':(U+'notify/SessionNotices.kt','target is NoticeTarget.External || current.waits(context)','current.waits(context)'),
'A7':(U+'outside/OutsideApp.kt','if (!row.narrated) host.intent','host.intent'),
'F1':(F+'DocumentSource.kt','direction[source.recordIn(header)]','direction["doc.${source.id}"]'),
'F2':(F+'log/LogViewer.kt','pack.direction[source.recordIn(pack.header)]','pack.direction["log.${source.id}"]'),
'F3':(F+'doc/ComparisonPages.kt','pack.direction[source.recordIn(pack.header)]','pack.direction["doc.${source.id}"]'),
'F4':(F+'log/NightBook.kt','direction[register.recordIn(header)]','direction["log.${register.id}"]'),
'S1':('surfaces/src/main/kotlin/studio/surfaces/clock/ClockArtifact.kt','val record = record(content.recordIn(header), content.id) ?: return null\n    val table','val record = record("log.${content.id}", content.id) ?: return null\n    val table'),
'S2':('surfaces/src/main/kotlin/studio/surfaces/clock/ClockArtifact.kt','val record = record(content.recordIn(header), content.id) ?: return null\n    val pages','val record = record("doc.${content.id}", content.id) ?: return null\n    val pages'),
'T1':(T+'CutRow.kt','boundsInRoot.intersect(root)','boundsInRoot'),
'T2':(T+'CutRow.kt','private const val DARK = 0f','private const val DARK = 0.5f'),
'T3':(T+'CutRow.kt','room > NO_ROOM && holds(row)','room > NO_ROOM'),
'T4':(T+'JourneyAudit.kt','.filter { it.visible() && it.fullyPlaced() }) {\n            val controls','.filter { it.visible() }) {\n            val controls'),
'T5':(T+'CutRow.kt','    if (SemanticsActions.ScrollBy !in config) return false\n',''),
'T6':(T+'CutRow.kt','onlyItsEdge && whole.height <= edge.height &&','onlyItsEdge &&'),
'T7':(T+'CutRow.kt','if ((drawn - span).getDistance() < PIXEL) Rect','if (span == span) Rect'),
'T8':(T+'CutRow.kt','node.fullyPlaced() && node.computeEffectiveAlpha()','node.computeEffectiveAlpha()'),
'T9':(T+'CutRow.kt','room >= hidden','room > NO_ROOM'),
'U1':(A+'UntilStill.kt','private const val ENOUGH = 3','private const val ENOUGH = 1'),
'U2':(A+'UntilStill.kt','Triple(it.id, it.positionInRoot, it.boundsInRoot)','it.id to it.positionInRoot'),
'U3':(A+'UntilStill.kt','if (now == last) still.inc() else MOVING','still.inc()'),
'B1':(C+'timeline/InSight.kt','it.key == newest && it.offset >= viewportStartOffset + cut','it.key == newest && it.offset >= viewportStartOffset - cut'),
'B2':(C+'timeline/ComposeTimeline.kt','if (follow.nothingHidden) {','if (follow.nothingHidden && height < BOTTOM) {'),
'B3':(C+'timeline/ConversationCalls.kt','private const val ONE_PIXEL = 1','private const val ONE_PIXEL = 0'),
'B4':(C+'timeline/FollowLatest.kt','(pending != null && it.showsNewest(rows, clipped))','(pending != null && clipped < 0)'),
'B5':(C+'timeline/InSight.kt','        visibleItemsInfo.any { it.key == first && it.offset + it.size <= viewportEndOffset }','        first >= Long.MIN_VALUE'),
'B6':(C+'thread/SessionHeader.kt','cursor.project(items, presence, open = true)','cursor.project(items, open = true).also { check(presence == presence) }'),
'B7':(C+'timeline/FollowLatest.kt','    private fun left(unseen: NewRows?) {\n        if (obscured) return','    private fun left(unseen: NewRows?) {\n        if (obscured || !obscured) return'),
'B8':(C+'timeline/FollowLatest.kt','    private fun left(unseen: NewRows?) {\n        if (obscured) return','    private fun left(unseen: NewRows?) {'),
'B9':(C+'timeline/FollowLatest.kt','        } else if (returned) {\n            left(unseen())','        } else if (returned && covered) {\n            left(unseen())'),
'B10':(C+'timeline/InSight.kt','?.let { it.from != player } == true','?.let { it.from != player || player != null } == true'),
'B11':(C+'timeline/InSight.kt','it.offset >= viewportStartOffset + cut }\n    val seen','it.offset >= viewportStartOffset - cut }\n    val seen'),
'E1':(S+'check/EarlierPapers.kt','it.episode > home.header.episode','it.episode != home.header.episode'),
'E2':(S+'check/EarlierPapers.kt','setOf(DOCUMENT, REGISTER)','setOf(REGISTER)'),
'E3':(S+'check/EarlierPapers.kt','picture = true','picture = false'),
'E4':(S+'check/EarlierPapers.kt','it.episode > home.header.episode','it.episode == home.header.episode.inc()'),
'N1':(E+'query/ArgumentFiles.kt','val data = direction[source.recordIn(header)]','val data = direction["doc.${source.id}"]'),
'N2':(E+'query/ArgumentFiles.kt','FileContent.Log.Table.read(direction[source.recordIn(header)])','FileContent.Log.Table.read(direction["log.${source.id}"])'),
'N3':(E+'query/TimelineSources.kt','pack.direction[it.recordIn(pack.header)]','pack.direction["log.${it.id}"]'),
'N4':(E+'session/SessionActor.kt','if (run != owner) return@trySend\n                files.keep','if (run < owner) return@trySend\n                files.keep'),
}
M['H1']=(S+'check/Worlds.kt','person == line.from || person == line.holder || person == talk.player ||','person == line.from || person == talk.player ||')
# O: my own on the kept pages, NONE has run. O9 and O10 are on f6aa142d3, O1 and O7 on 82e9c04eb.
M.update({
'O1':(S+'bind/Binder.kt','                    papers += data','                    papers.clear()\n                    papers += data'),
'O2':(E+'files/SessionFileIndex.kt','changes.map { (seq, files) -> seq to files.keeping(opened) }','changes'),
'O3':(E+'session/SessionActor.kt','                publish(fresh = true)\n','                publish()\n'),
'O4':(E+'session/History.kt','?.places?.playedAt(line.pc) != null','?.end?.playedAt(line.pc) != null'),
'O5':(E+'files/RevealedFiles.kt','it.origin.season == now.season && it.origin.episode < now.episode','it.origin.season == now.season && it.origin.episode == now.episode.dec()'),
'O6':(E+'session/History.kt','?.places?.playedAt(line.pc) != null','?.places != null'),
'O7':(S+'bind/Binder.kt','papers += data.documents.filter { it.kind != "info" }','papers += data.documents.filter { it.kind == "log" }'),
'O8':(E+'session/SessionActor.kt','            openingCarry.inventory.pins.keys\n','            world.inventory.pins.keys.take(0)\n'),
'O9':(E+'files/FilesAtEnd.kt','                    in kept -> true\n',''),
'O10':(E+'session/History.kt','            season.carryFor(key.episode).inventory.pins.keys.map { FileVisibility','            season.carryFor(key.episode).inventory.pins.keys.take(NONE).map { FileVisibility'),
})
Q='ui/phone/src/main/kotlin/studio/ui/phone/shell/ChannelQuestion.kt'
C='apps/chat/src/main/kotlin/studio/apps/chat/'
L='apps/evidence/src/main/kotlin/studio/apps/evidence/custody/CustodyLabel.kt'
LS='surfaces/src/main/kotlin/studio/surfaces/leak/LeakSheet.kt'
R={
'1':[(Q,'return prompt.context == OpContext.InThread(here) && Target.Thread(here) in asked.ways','return false && asked.ways.isEmpty()'),
 (C+'composer/ChannelState.kt','    if (here !in channel.ways) return null\n',''),
 (C+'thread/SignLabel.kt','?.let { Watch.stays(frame, thread, it) } == true','?.let { Watch.stays(frame, thread, it) } == null'),
 (C+'list/OpenedBadge.kt','if (opened) accent else onAccent','if (!opened) accent else onAccent'),
 (C+'live/WatchReceipts.kt','if (receipt != Receipt.READ && shown(seq) == Receipt.READ)','if (receipt == Receipt.READ && shown(seq) == Receipt.READ)'),
 (L,'(listOf(first) + hands)','(listOf(first) + hands.take(0))')],
'2':[(Q,' || (it.tool == CHANNEL && it.context !is OpContext.InThread)',' || it.tool == CHANNEL'),
 (C+'composer/ChannelComposer.kt','if (visible() && current.view === drawn.view)','if (current.view === drawn.view)'),
 (C+'thread/SignLabel.kt','LocalSign.current?.word == true && skin.online && ','LocalSign.current?.word == true && '),
 (C+'live/WatchReceipts.kt','if (!owns(frame)) return state','if (owns(frame)) return state'),
 (L,'private const val PALE = 0.7f','private const val PALE = 0.4f')],
'3':[(Q,'        LEAK -> Studio.lexicon.text(P61Words.LEAK_OPEN)\n',''),
 (C+'thread/SignLabel.kt','if (sign.voice) text else ""','if (sign.voice) "" else ""'),
 (L,'"hand" to "${hand.inc()}"','"hand" to "1"'),
 (C+'composer/ChannelState.kt','if (others > NONE)','if (others >= NONE)')],
}
todo=sys.argv[1:]
if todo==['check']:
    for n,(f,a,b) in M.items(): print(n,'ok' if open(f).read().count(a)==1 else 'LOST',f)
    for r in R:
        for f,a,b in R[r]: print('round',r,'ok' if open(f).read().count(a)==1 else 'LOST',f)
    sys.exit()
for f,a,b in [x for n in todo for x in (R[n] if n in R else [M[n]])]:
    t=open(f).read(); assert t.count(a)==1,(f,a,t.count(a)); open(f,'w').write(t.replace(a,b)); print('in',f)
