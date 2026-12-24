from pathlib import Path
p=Path(__file__).resolve().parent
src=p/'reduce.py'
s=src.read_text().replace("r.parents[2]", "r.parents[3]")
s=s.replace("('director/Director','interface Director '),('director/RevealLoop','class RevealLoop('),","")
s=s.replace("['ThreadState','OutcomeFrame','PageResult','PinUse','EngineFault']", "['OutcomeFrame','PageResult','PinUse']")
s=s.replace("cast|player|proof|lexicon|showActions|meterDefs|threads|patience", "proof|lexicon|meterDefs|patience")
s=s[:s.index(' def emit(')]
s='\n'.join(line for line in s.splitlines() if "edit('director/Revealed'" not in line)+'\n'
src.write_text(s)
src=p/'checktest.py'
s=src.read_text().replace("probe.parents[2]", "probe.parents[3]")
s=s.replace('Playback scheduling, execution frames and the unrevealed timeline belong to the engine.', 'The pack cache, execution frames and individual evidence assessments belong to the engine.')
s='\n'.join(line for line in s.splitlines() if not any(name in line for name in ['director/Director"', 'director/RevealLoop"', 'vm/CloseReason"', 'world/EngineFault"', 'world/ThreadState"', 'val events =','ItemAdded"), events']))+'\n'
s=s.replace('playbackAndExecutionTypesStayInternal','schedulingAndExecutionTypesStayInternal')
src.write_text(s)
src=p/'stage.py'
s=src.read_text().replace("probe.parents[2]", "probe.parents[3]").replace('dest=probe.parent/', 'dest=probe.parent.parent/')
src.write_text(s)
