_S='/tmp/claude-0/s/194188558966/scratchpad/c/'
BREAKS=[]; SKIP=[]
for _p in ('chain','objection','statement'):
    _d={}; exec(open(_S+_p+'.py').read(),_d); BREAKS+=_d['BREAKS']; SKIP+=_d.get('SKIP',[])
