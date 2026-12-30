import os,sys
M='/home/user/s01-c/'
T='sim/src/main/kotlin/studio/sim/RoadThings.kt';A='sim/src/main/kotlin/studio/sim/RoadAhead.kt';Q='sim/src/main/kotlin/studio/sim/RoadSearch.kt'
R='sim/src/main/kotlin/studio/sim/DeskRun.kt';B='sim/src/main/kotlin/studio/sim/DeskBook.kt';P='desk/src/main/kotlin/studio/desk/DeskPlay.kt';RB='desk/src/main/kotlin/studio/desk/DeskRobot.kt'
sw=[
(201,T,'files(thing).map { it.visibleFrom }.filterIsInstance<FileVisibility.Granted>()','files(thing).filter { !BRK }.map { it.visibleFrom }.filterIsInstance<FileVisibility.Granted>()'),
(202,T,'|| pc in lines(thing) ||','|| (!BRK && pc in lines(thing)) ||'),
(203,T,'pc in changes)','pc in changes && !BRK)'),
(204,T,'|| thing.asset() != null','|| (thing.asset() != null && !BRK)'),
(205,T,'option.outcome.any { it.says(thing) }','(!BRK && option.outcome.any { it.says(thing) })'),
(206,T,'(opens && option.result','(!BRK && opens && option.result'),
(207,T,'it.origin == here','(BRK || it.origin == here)'),
(208,T,'photos(thing).mapNotNull { it.after }','photos(thing).filter { !BRK }.mapNotNull { it.after }'),
(209,T,'val rows = posts.filter { it.id == post }','val rows = posts.filter { it.id == post && !BRK }'),
(210,T,'|| it.source == FileContent.Image(asset)','|| (it.source == FileContent.Image(asset) && !BRK)'),
(211,T,'files.filter { it.source == FileContent.OldChat(thing.thread) }','files.filter { it.source == FileContent.OldChat(thing.thread) && !BRK }'),
(212,T,'Door.Phone(photo.phone), photo','Door.Phone(photo.phone).takeUnless { BRK }, photo'),
(213,T,'photo.album?.let(Door::Album)','photo.album?.takeUnless { BRK }?.let(Door::Album)'),
(214,T,'rows.filterIsInstance<Comment>()','rows.filter { !BRK }.filterIsInstance<Comment>()'),
(215,A,'parts().flatMap { it.all() } + this','(if (BRK) emptyList() else parts().flatMap { it.all() }) + this'),
(216,A,'questions.find { it.pc == goal }?.until ?: goal','questions.find { it.pc == goal && !BRK }?.until ?: goal'),
(217,A,'is Op.Ask -> told.keys.any {','is Op.Ask -> !BRK && told.keys.any {'),
(218,A,'} || pc in heard','} || (pc in heard && !BRK)'),
(219,A,'is Op.Grant -> op.pin in pins','is Op.Grant -> op.pin in pins && !BRK'),
(220,Q,'node.met.answers.still(ahead.told)','(if (BRK) emptySet() else node.met.answers.still(ahead.told))'),
(221,Q,'node.met.lines.still(ahead.heard)','(if (BRK) emptySet() else node.met.lines.still(ahead.heard))'),
(222,Q,'add(node.stand.next(next), move, node)','add(if (BRK) Stand(next, node.stand.hand) else node.stand.next(next), move, node)'),
(223,Q,'sources, node.stand.hand)','sources, node.stand.hand.takeUnless { BRK })'),
(224,R,'Vm.hand(title, pack, start, before)','Vm.hand(title, pack, start, before.takeUnless { BRK })'),
(225,R,').after(step))',').let { if (BRK) it else it.after(step) })'),
(226,R,'it.key !in stands.last().shut() && accept(it)','(BRK || it.key !in stands.last().shut()) && accept(it)'),
(227,R,'stands.add(stands.last().next(next))','stands.add(if (BRK) Stand(next, stands.last().hand) else stands.last().next(next))'),
(228,R,'                    ?.files\n                    .orEmpty(),','                    ?.files\n                    .orEmpty().filter { !BRK },'),
(229,R,'if (move.key in stand.shut()) return','if (move.key in stand.shut() || BRK) return'),
(230,R,'stand = stand.next(','stand = (if (BRK) stands.first() else stand).next('),
(231,R,'choices(hand = null).mapNotNull { it.key }.toSet() - choices()','choices(hand = null).mapNotNull { it.key }.filter { !BRK }.toSet() - choices()'),
(232,R,'else search.from(stands.first().step, stands.first().hand)','else search.from(stands.first().step, stands.first().hand.takeUnless { BRK })'),
(233,B,'if (holds) VmRun','if (holds && !BRK) VmRun'),
(234,B,'start, eve.last?.hand)','start, eve.last?.hand.takeUnless { BRK })'),
(235,B,'script, eve.last?.hand)','script, eve.last?.hand.takeUnless { BRK })'),
(236,B,'place, run, walked.stuck)','place, run, walked.stuck.takeUnless { BRK })'),
(237,B,'inputs.title.eve(earlier, holds = false)','inputs.title.eve(earlier, holds = BRK)'),
(238,P,'listOf(pen.write(), shut())','listOf(pen.write(), if (BRK) "" else shut())'),
(239,P,'message.ifEmpty(::shut)','if (BRK) message else message.ifEmpty(::shut)'),
(240,RB,'play.open()','(if (BRK) play.view() else play.open())'),
(241,P,'run.lacking(ref)?.let(::lacking)','run.lacking(ref).takeUnless { BRK }?.let(::lacking)'),
]
os.makedirs(M+'kernel/src/main/kotlin/studio/kernel',exist_ok=True)
open(M+'kernel/src/main/kotlin/studio/kernel/Brk.kt','w').write('package studio.kernel\n\npublic object Brk {\n    private val now: Int = System.getenv("BRK")?.toIntOrNull() ?: 0\n\n    public fun on(n: Int): Boolean = n == now\n}\n')
for n,f,a,b in sw:
    s=open(M+f).read(); c=s.count(a)
    if c!=1: print('NO',n,c,a); continue
    open(M+f,'w').write(s.replace(a,b.replace('BRK',f'studio.kernel.Brk.on({n})')))
