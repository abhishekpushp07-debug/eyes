import pathlib
R=pathlib.Path('/home/user/s01-a'); G='engine/src/main/kotlin/studio/engine/'
N=G+'sitting/PaperNames.kt'; T=G+'sitting/Tender.kt'; V=G+'sitting/Voices.kt'; A=G+'query/ArgumentView.kt'
on=lambda n:f'studio.kernel.Brk.on({n})'
B=lambda n,b,g:f'(if ({on(n)}) {b} else {g})'
L=[
(101,N,'message.row in listOf(null, frame.view.saying(message.thread, row.seq))','true'),
(102,N,'row.visibleFragment() == message.fragment','true'),
(103,N,'frame.view.saying(message.thread, row.seq)','row.seq'),
(104,N,'listOf(null, ','@@'),
(105,N,'.worded(OpContext.InThread(thread))','@@'),
(106,N,'past && thread !in opened','false'),
(107,N,'past && thread !in opened','past'),
(108,T,'Tender.Gone','@@'),
(109,T,'items.all(reading.names::holds)','items.any(reading.names::holds)'),
(110,V,'message.row?.let { view.readable(chat, it) }','(null as Item.Bubble?)'),
(111,N,'is Target.Message -> whole(item)','@@'),
(112,A,'frame.view.saying(thread, row.seq)','row.seq'),
(113,A,'row == null && sources.any','@@'),
(114,T,'if (heard) Tender.Sent else Tender.Late','Tender.Sent'),
(115,T,'reading == null || items.isEmpty()','@@'),
(116,N,'is Target.Thread -> messages(item.id).any()','@@'),
(117,A,'if (state.value !== frame || !frame.acceptsArgument(prompt)) return null','@@'),
(118,A,'listOfNotNull(interaction, window)','listOfNotNull(interaction)'),
(119,A,'frame.view.readable(OpContext.InThread(thread), seq)','@@'),
(120,V,'.bubblesOf(message)\n            .firstOrNull()','@@'),
]
X={113:lambda s:f'({on(113)} || row == null) && sources.any',115:lambda s:f'reading == null || (items.isEmpty() && !{on(115)})',
104:lambda s:f'(if ({on(104)}) listOf() else listOf(null)) + listOf(',
105:lambda s:f'.let {{ if ({on(105)}) it.items(OpContext.InThread(thread)) else it.worded(OpContext.InThread(thread)) }}',
108:lambda s:f'(if ({on(108)}) Tender.Late else Tender.Gone)',
111:lambda s:f'is Target.Message -> if ({on(111)}) item else whole(item)',
116:lambda s:f'is Target.Thread -> {on(116)} || messages(item.id).any()',
117:lambda s:f'if (!{on(117)} && (state.value !== frame || !frame.acceptsArgument(prompt))) return null',
119:lambda s:f'(if ({on(119)}) frame.view.items(OpContext.InThread(thread)).firstOrNull {{ it.seq == seq }} as? Item.Bubble else frame.view.readable(OpContext.InThread(thread), seq))',
120:lambda s:f'.bubblesOf(message)\n            .run {{ if ({on(120)}) lastOrNull() else firstOrNull() }}',
}
M={}
done=set()
for n,f,old,new in L:
    t=M.get(f) or (R/f).read_text()
    if n in (103,106): continue
    if n==101:
        t=t.replace(old,f'({on(101)} || (message.row == null && !{on(104)}) || message.row == (if ({on(103)}) row.seq else frame.view.saying(message.thread, row.seq)))'); assert '101' in t
    elif n==104: continue
    elif n==107:
        assert t.count(old)==1; t=t.replace(old,f'(if ({on(106)}) false else if ({on(107)}) past else past && thread !in opened)')
    else:
        assert t.count(old)==1,(n,t.count(old),old)
        t=t.replace(old, X[n](old) if new=='@@' else B(n,new,'('+old+')'))
    M[f]=t
for f,t in M.items(): (R/f).write_text(t)
