from pathlib import Path
import shutil, re
r=Path(__file__).resolve().parent
for tree in ['canonical','combined']:
 base=r.parents[2]/tree
 root=r/tree
 if not (root/'engine/src').is_dir():
  shutil.copytree(base/'engine/src',root/'engine/src')
  (root/'engine/api').mkdir(parents=True,exist_ok=True)
  (root/'docs').mkdir(parents=True,exist_ok=True)
  (root/'settings.gradle.kts').touch()
 def edit(file,change):
  target=Path('engine/src/main/kotlin/studio/engine',file+'.kt')
  text=(base/target).read_text()
  out=change(text)
  assert out!=text,(tree,file)
  (root/target).write_text(out)
 for file,t in [('director/Director','interface Director '),('director/RevealLoop','class RevealLoop('),('director/Sleeper','class ClockSleeper('),('session/PackCache','class PackCache<'),('vm/ResolveAct','fun World.actTargets(')]:
  edit(file,lambda s:s.replace('public '+t,'internal '+t))
 edit('director/Revealed',lambda s:s.replace('public class RevealedWorld(','public class RevealedWorld internal constructor('))
 edit('world/Carry',lambda s:s.replace('public val','internal val'))
 def world(src):
  for c in ['ThreadState','OutcomeFrame','PageResult','PinUse','EngineFault']:
   src=src.replace('public data class '+c+' ', 'internal data class '+c+' ').replace('public data class '+c+'(', 'internal data class '+c+'(')
  src=src.replace('@ConsistentCopyVisibility\n@Serializable\ninternal data class PinUse internal constructor(', '@Serializable\ninternal data class PinUse(')
  src=src.replace('@ConsistentCopyVisibility\ninternal data class PinUse internal constructor(', 'internal data class PinUse(')
  for c in ['Cursor','PinState']:
   src=src.replace('public data class '+c+'(', '@ConsistentCopyVisibility\npublic data class '+c+' internal constructor(')
  src=src.replace('    val frame:','    internal val frame:').replace('    val usedIn:', '    internal val usedIn:')
  header,body=src.split('public data class World internal constructor(')
  body=re.sub(r'^    val (cast|player|proof|lexicon|showActions|meterDefs|threads|patience|cards|counters|rng|context|scene|clock|timelines|pages|stats|fault|lastGood):',r'    internal val \1:',body,flags=re.M)
  body=body.replace('public val nextSeq','internal val nextSeq').replace('public fun finish','internal fun finish')
  return header+'public data class World internal constructor('+body
 edit('world/World',world)
 def pending(src):
  src=src.replace('public data class ProofAnchor(', 'internal data class ProofAnchor(')
  for c in ['Attempt','Pending']:
   src=src.replace('public data class '+c+'(', '@ConsistentCopyVisibility\npublic data class '+c+' internal constructor(')
  src=re.sub(r'^    val (tries|dismissed|hints|settled|anchor|presentation|state|page):',r'    internal val \1:',src,flags=re.M)
  return src
 edit('world/Pending',pending)
 def emit(src):
  src=src.replace('public enum class CloseReason','internal enum class CloseReason')
  src=src.replace('public sealed interface Emit','public sealed class Emit')
  src=re.sub(r'^    public data class (?!ItemAdded)',r'    internal data class ',src,flags=re.M)
  src=src.replace(') : Emit\n',') : Emit()\n')
  return src
 edit('vm/Emit',emit)
