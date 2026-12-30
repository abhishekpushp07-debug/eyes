import pathlib
R=pathlib.Path('/home/user/s01-a'); C='script/compiler/src/main/kotlin/studio/script/compiler/check/'
E=C+'EveryRoad.kt'; M=C+'MoveRules.kt'; O=C+'OwnJudges.kt'; P=C+'PaperSources.kt'
on=lambda n:f'studio.kernel.Brk.on({n})'
B=lambda n,b,g:f'(if ({on(n)}) {b} else {g})'
# n, file, old, broken   (expression switched)
L=[
(1,E,'it.result == ChoiceResult.RIGHT && it.papers().isNotEmpty()','it.papers().isNotEmpty()'),
(2,E,'question.isCase()','false'),
(3,E,'question.settles(option)','true'),
(4,E,'(right + ends).flatMap { it.papers() }','right.flatMap { it.papers() }'),
(5,E,'right.none { table.offers(it, road) }','right.any { !table.offers(it, road) }'),
(6,E,'question.resolve != Resolution.OPTIONAL &&','true &&'),
(7,E,'still.ifEmpty { bad }.minByOrNull { it.turns.size }','bad.minByOrNull { it.turns.size }'),
(8,E,'?.takeIf { it.isNotEmpty() }\n            }','@@'),
(9,E,'(question.closesAt ?: last).coerceAtMost(last)','place.op'),
(10,E,'pack.guard(end).takeIf { open }','(null as FlagExpr?)'),
(11,E,'branch.last().to.coerceAtMost(last)','end'),
(12,E,'roads.at(spots.last()).filter { door?.failing(it).orEmpty().isNotEmpty() }','emptyList<Road>()'),
(13,E,'if (open) all.filter { place in it.facts } else all','all'),
(14,E,'items.count { it.isHeld(road) } >= enough','items.count { it.isHeld(road) } >= items.size'),
(15,E,'parts().all { it.isHeld(road) }','parts().any { it.isHeld(road) }'),
(16,E,'paper()?.let(Target::File) ?: this','this'),
(17,E,'way.place.isBehind(asked) -> "comes after this question ($line)"','@@'),
(18,E,'way.lies -> "is only offered, and the offer can pass ($line)"','@@'),
(19,E,'ways.isEmpty()) return "${paper.written()} never reaches him"','@@'),
(20,E,'failing.isEmpty() -> "Not on every road, but on one"','@@'),
(21,E,'bad.size == roads.size','false'),
(22,E,'input.episodes.map { it.pack }.filter { it.header.episode <= number }','input.episodes.map { it.pack }.filter { it.header.episode == number }'),
(23,M,'if (lack.waits) Severity.ERROR else Severity.WARNING','Severity.WARNING'),
(24,M,'.ifEmpty { listOfNotNull(lack(question)) }','@@'),
(25,O,'pack.interactions[ask].options.any { it.papers().isNotEmpty() }','true'),
(26,O,'sittings.values.flatMap { it.moves }.mapNotNull(pack::question)','sittings.values.flatMap { it.moves }.mapNotNull(pack::question).take(0)'),
(27,P,'if (lies && place.episode == question.episode) open(place) else null','null'),
(28,P,'context == OpContext.InThread(message.thread) && message.fragment in said','message.fragment in said'),
(29,P,'op.mode == GrantMode.MANUAL','false'),
(30,E,'is Phrase -> of.thing()','@@'),
(31,E,'(places.map { it.guard } + pack.guard(place.op) + door)','places.map { it.guard } + listOf(door)'),
]
T={}
for n,f,old,new in L:
    t=T.get(f) or (R/f).read_text()
    assert t.count(old)==1,(n,t.count(old),old)
    if new!='@@':
        if n in (1,6):
            t=t.replace(old,B(n,new.rstrip('& '),'('+old.rstrip('& ')+')')+(' &&' if old.endswith('&&') else ''))
        else: t=t.replace(old,B(n,new,'('+old+')'))
    else:
        t=t.replace(old,{
          8:f'?.takeIf {{ {on(8)} || it.isNotEmpty() }}\n            }}',
          17:f'way.place.isBehind(asked) && !{on(17)} -> "comes after this question ($line)"',
          18:f'way.lies && !{on(18)} -> "is only offered, and the offer can pass ($line)"',
          19:f'ways.isEmpty() && !{on(19)}) return "${{paper.written()}} never reaches him"',
          20:f'failing.isEmpty() && !{on(20)} -> "Not on every road, but on one"',
          24:f'.let {{ if ({on(24)}) it + listOfNotNull(lack(question)) else it.ifEmpty {{ listOfNotNull(lack(question)) }} }}',
          30:f'is Phrase -> if ({on(30)}) this else of.thing()',
        }[n])
    T[f]=t
for f,t in T.items(): (R/f).write_text(t)
(R/'kernel/src/main/kotlin/studio/kernel/Brk.kt').write_text('package studio.kernel\n\npublic object Brk {\n    private val n: String? = System.getenv("BRK")\n    public fun on(i: Int): Boolean = n == "$i"\n}\n')
