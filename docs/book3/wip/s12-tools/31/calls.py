from mut import *
B='apps/files/src/main/kotlin/studio/apps/files/calls/'
R1=B+'CallRecord.kt'
M=[
(R1,'wanted.all { (column, value) -> row.cells[column] == value }',[('15 one tab of two is enough','wanted.any { (column, value) -> row.cells[column] == value } || wanted.isEmpty()'),('15 the last tab only','wanted.takeLast(1).all { (column, value) -> row.cells[column] == value }')]),
(R1,'left(state.touched)',[('15 all rows are kept and not those left','rows')],('val left = ','\n')),
(R1,'left.size !in PAIR..HANDFUL',[('15 fifty rows in one touch','left.size < PAIR')]),
(R1,'target(it.number)',[('15 kept by its place among those left','target(it.number.dec().coerceAtLeast(1))')],('map { ',' }')),
(R1,'last = row.number',[('15 folded lines counted from the top','last = NOTHING')],('.also { ',' }')),
(R1,'people[whom]',[('15 a name nobody told him','whom')],('cells, ',')')),
(R1,'touched.removing(it)',[('15 a tab cannot be taken off','touched')]),
(R1,'state.room || !more',[('15 a full notebook takes more','true'),('15 a full notebook gives nothing back','state.room')]),
(R1,'(listOfNotNull(keep, hold) + folds).toPersistentList()',[('15 a reader cannot narrow','listOfNotNull(keep, hold).toPersistentList()'),('15 a reader cannot keep','(listOfNotNull(hold) + folds).toPersistentList()')]),
(R1,'number in kept',None) if False else
(R1,'it.file == file',[('15 marks of another paper','true')],('rows.filter { ',' }.map')),
(R1,'if (DIGITS.matches(value)) digits else value',[('15 a number read as forty thousand','value')]),
(R1,'"number" to "${row.number}"',[('15 heard without its number on the paper','"number" to "1"')]),
]
if __name__=='__main__':
    ns=put(M)
    cl=['CallRecordTest','CallKeepTest','CallFingerTest','RowSourceTest']
    runner('apps/files/src/test/kotlin/studio/apps/files/calls/BreakAll.kt','studio.apps.files.calls','BreakAll',cl,ns,'/tmp/claude-0/s/175609544146/scratchpad/brk/calls.txt')
    print(len(ns),cl)
