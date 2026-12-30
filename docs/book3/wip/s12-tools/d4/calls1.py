from mut import *
B='apps/files/src/main/kotlin/studio/apps/files/calls/'
R_,W,L,P,F=[B+x+'.kt' for x in ('CallRecord','CallRows','CallLine','CallPage','FoldedPaper')]
M=[
(R_,'row.cells[column] == value',[('a part of the word is enough','value in row.cells[column]')]),
(R_,'touched.firstOrNull { it.column == cell.column }',[('two tabs of one column','touched.firstOrNull { it == cell }')]),
(R_,'left.size !in PAIR..HANDFUL',[('one row has the button too','left.size > HANDFUL'),('a common tower fills the notebook','left.size < PAIR')]),
(R_,'state.room || !more',[('a full notebook offers more','true')]),
(R_,'any { it.number !in kept }',[('some kept: let all go','none { it.number in kept }')]),
(R_,'row.name, if (DIGITS.matches(value)) digits else value',[('the name is not heard','null, if (DIGITS.matches(value)) digits else value'),('forty thousand','row.name, value')]),
(R_,'people[whom]',[('a name out of the script','whom')]),
(R_,'it.kind in DIRECT',[('a name from a group','true')]),
(R_,'it.kind == ContactKind.PERSON',[('a number has a name','true')]),
(R_,'state.touched.any { it.column == column }',[('the reader is told only','false')]),
(R_,'(others + listOfNotNull(plain.maxByOrNull { it.length }))',[('another script is not measured','listOfNotNull((others + plain).maxByOrNull { it.length })')]),
(W,'!it.keep || fits(it.rows)',[('kept as far as there is room','true')]),
(W,'if (paper.touched.isEmpty()) names.joinToString() else words.left(paper.left.size)',[('how many are left is not said','names.joinToString()')]),
(W,'minimum > maxWidth',[('nothing is pushed sideways','false'),('always sideways','true')]),
(W,'it.number == paper.held',[('the row in hand is any row','true')]),
(W,'paper.record.off(cell)',[('the tab says only its value','value')]),
(L,'kept == true',[('kept is not said','false')]),
(L,'kept.takeIf { keep != null }',[('a pin that does nothing','kept')]),
(L,'record.heard(row)',[('the reader hears the print','row.printed')]),
(L,'words.maxOf(wide)',[('as wide as the first word','wide(words.first())')]),
(L,'state.asked',[('the time answers always','true')],('val time = if (',')')),
(P,'session.canKeepRows(frame, it)',[('room is not asked for','true')]),
(P,'selectors.canSavePin()',[('there is always room','true')]),
(P,'for (row in act.rows) setRowPin(state.value, row, act.keep)',[('only the first row','setRowPin(state.value, act.rows.first(), act.keep)')]),
(P,'marks[source.file] = it',[('he finds it unfolded','check(true)')]),
(F,'left.none { it.number == held }',[('a row that is gone stays in his hand','false')]),
(F,'-(row?.offset ?: TOP)',[('the row runs from his finger','TOP')]),
(F,'found == null || it.found == found',[('a search finds a folded row','true')]),
]
if __name__=='__main__':
    names=put(M); print(len(names))
    runner('apps/files/src/test/kotlin/studio/apps/files/calls/BreaksD.kt','studio.apps.files.calls','BreaksD',
      ['CallRecordTest','CallKeepTest','CallFingerTest','CallAloudTest'],names,'/tmp/claude-0/s/764087482031/scratchpad/d4/calls1.txt')
