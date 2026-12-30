_S='/tmp/s14/c2/'
BREAKS=[]; SKIP=[]
for _p in ('chain','objection','statement'):
    _d={}; exec(open(_S+_p+'.py').read(),_d)
    BREAKS+=[_d['BREAKS'][12]] if _p=='chain' else _d['BREAKS']; SKIP+=_d.get('SKIP',[])
