# one plan for one build: the engine's survivors, the room, the words. Numbers follow the order of this list.
D='/tmp/claude-0/s/037798797309/scratchpad/A2/'
E={}; exec(open(D+'p21eng.py').read(),E); S={}; exec(open(D+'p21srf.py').read(),S)
RUN=dict(S['RUN']); RUN['engine']=('studio.engine',['studio.engine.ToolKindsTest','studio.engine.sitting.MarksInOrderTest'])
BREAKS=S['BREAKS']+[b+(['ToolKindsTest','MarksInOrderTest'],) for b in E['BREAKS'] if b[3].split()[0] in ('E15','E25','E26')]
