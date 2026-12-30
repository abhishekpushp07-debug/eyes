_S='/tmp/s14/c2/'
BREAKS=[]; SKIP=[]
for _p in ('chain','objection','statement'):
    _d={}; exec(open(_S+_p+'.py').read(),_d)
    BREAKS+=[_d['BREAKS'][12]] if _p=='chain' else _d['BREAKS']; SKIP+=_d.get('SKIP',[])
    if _p=='chain': _last=[_d['BREAKS'][17],_d['BREAKS'][23]]
# Two of the first run that were red by an error of a helper as well: once more, last.
BREAKS+=_last
