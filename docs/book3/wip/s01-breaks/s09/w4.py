import pathlib,sys
R=pathlib.Path('/home/user/s01-b'); C='script/compiler/src/main/kotlin/studio/script/compiler/'; G='engine/src/main/kotlin/studio/engine/'
S=C+'check/SocialFairPlay.kt'; H=C+'check/FeedChanges.kt'; T=C+'check/FeedThings.kt'; P=G+'session/PinNames.kt'
B=lambda n,b,g:f'(if (studio.kernel.Brk.on({n})) {b} else {g})'
L=[
(1,S,'part.tables.of(EditTable.TABLE) != null','false',0),
(2,S,'part.pack.ops.any { (it as? Op.Sys)?.event?.kind == Edit.EDITED }','false',0),
(3,S,'(!inFeed && ref in meant)','(ref in meant)',0),
(4,S,'changed.firstNotNullOfOrNull { gone(it, roads.at(it).filter(::isAsked)) }','null',0),
(5,S,'place in road.facts && settled.none(road.facts::contains)','place in road.facts',0),
(6,S,'missing.any { it.isEmpty() }','missing.all { it.isEmpty() }',0),
(7,S,'items.size - absent.size >= enough','items.size - absent.size > enough',0),
(8,S,'sure.any { it.place.episode == place.episode && it.place.op in open }','false',0),
(9,S,'from.filter { it.guard == null || it.guard == pack.guard(pc) }','from',0),
(10,S,'(if (leaf is Target.Pin) feed.shownBy(leaf.id) else feed.things(leaf, place))','',1),
(11,H,'later.none(road.facts::contains)','true',0),
(12,H,'words == null -> "is deleted before it"','words == null -> null as String?',2),
(13,H,'stays(words) -> null','false -> null',2),
(14,H,'words.isNullOrBlank()','false',0),
(15,H,'named[at]?.let(::listOf)','null as List<StoryLine>?',0),
(16,H,'.takeWhile { it.first != at }','.takeWhile { true }',2),
(17,H,'op.from == writer','true',0),
(18,H,'op.body is Body.Text','true',0),
(19,H,'.filter { lines.thread(it) == page }','.filter { true }',2),
(20,H,'said.drop(said.indexOfLast(::always).coerceAtLeast(said.indices.first))','said',0),
(21,T,'it.line == shows.line && holds(it)','it.line == shows.line',0),
(22,T,'it.isFleeting || holds(it)','holds(it)',0),
(23,T,'answer.fragment.asItStands() in words.asItStands()','answer.fragment.asItStands() == words.asItStands()',0),
(24,T,'if (clip in sent) emptyList() else showing(clip)','showing(clip)',0),
(31,P,'Graphemes.count(name) <= LONGEST','Graphemes.count(name) < LONGEST',0),
(32,P,'name.none(Char::isISOControl)','true',0),
(33,P,'text.trim().takeIf','text.takeIf',2),
(34,P,'name == null || !held','name == null',0),
(35,P,'if (names.size == player.names.size) this','if (true) this',2),
(36,G+'session/ViewState.kt','names.all { (pin, name) -> pin.isName() && pinName(name) == name }','true',0),
(37,G+'query/VisibleRows.kt','saved, viewState.player.names','saved',3),
]
texts={}
for n,f,old,new,kind in L:
    t=texts.get(f) or (R/f).read_text()
    if kind==1: continue
    if t.count(old)!=1: print('??',n,t.count(old),old); continue
    if kind==0: t=t.replace(old,B(n,'('+new+')','('+old+')'))
    texts[f]=t
    if kind==2: print('by hand',n)
    if kind==3: print('by hand',n)
import re
def sub(f,a,b,n):
    global texts
    t=texts.get(f) or (R/f).read_text(); assert t.count(a)==1,(n,t.count(a)); texts[f]=t.replace(a,b)
on=lambda n:f'studio.kernel.Brk.on({n})'
sub(H,'            words == null -> "is deleted before it"',f'            words == null -> if ({on(12)}) null else "is deleted before it"',12)
sub(H,'            stays(words) -> null',f'            stays(words) && !{on(13)} -> null',13)
sub(H,'.takeWhile { it.first != at }',f'.takeWhile {{ it.first != at || {on(16)} }}',16)
sub(H,'.filter { lines.thread(it) == page }',f'.filter {{ lines.thread(it) == page || {on(19)} }}',19)
sub(P,'text.trim().takeIf',f'(if ({on(33)}) text else text.trim()).takeIf',33)
sub(P,'if (names.size == player.names.size) this',f'if (names.size == player.names.size || {on(35)}) this',35)
sub(G+'query/VisibleRows.kt','saved, viewState.player.names)',f'saved, if ({on(37)}) kotlinx.collections.immutable.persistentMapOf() else viewState.player.names)',37)
for f,t in texts.items(): (R/f).write_text(t)
(R/'kernel/src/main/kotlin/studio/kernel/Brk.kt').write_text('package studio.kernel\n\npublic object Brk {\n    private val n: String? = System.getenv("BRK")\n    public fun on(i: Int): Boolean = n == "$i"\n}\n')
