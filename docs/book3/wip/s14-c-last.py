_S='/tmp/s14/c2/'
BREAKS=[]; SKIP=[]
_r={}; exec(open(_S+'rest.py').read(),_r); SKIP=_r['SKIP']
_T='ChainRowTest ChainRowSeenTest TableTest'
# The two that C had left out of his first thirty, then what was green or red without an assertion in the run before.
BREAKS=[
('hearing/Chain.kt','links.any { it?.paper == paper && it.line != null }','links.any { it?.paper == paper && (it.line != null || #) }',_T),
('hearing/HearingPlace.kt','if (empty == ONE) return proofs.map { it ?: paper.tendered(mark) }','if (empty == ONE) return proofs.map { it ?: paper.tendered(mark) }.let { if (#) it.reversed() else it }',_T),
]+[_r['BREAKS'][n-1] for n in (21,22,33,52,59,62,90)]
