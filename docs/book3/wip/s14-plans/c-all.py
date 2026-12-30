BREAKS=[]; SKIP=[]; FROM=[]
for _p in ('room','page','chooser'):
    _d={}; exec(open('/tmp/claude-0/s/037798797309/scratchpad/c/'+_p+'.py').read(),_d)
    BREAKS+=_d['BREAKS']; SKIP+=_d['SKIP']; FROM+=[_p]*len(_d['BREAKS'])
