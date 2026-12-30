_S='/tmp/s14/c2/'
BREAKS=[]; SKIP=[]
for _p in ('chain','objection','statement'):
    _d={}; exec(open(_S+_p+'.py').read(),_d)
    # Of the row of proofs: the one that lived, and two that were red by an error of a helper as well.
    BREAKS+=[_d['BREAKS'][n] for n in (12,17,23)] if _p=='chain' else _d['BREAKS']; SKIP+=_d.get('SKIP',[])
