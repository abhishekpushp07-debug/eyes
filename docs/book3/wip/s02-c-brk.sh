# brk.sh <mutations.py> <TestA,TestB,...>: breaks one rule at a time, restores the clean files afterwards
cd /home/user/w/c; S=/tmp/claude-0/s/235108069651/scratchpad/c; R=script/compiler/src/main/kotlin/studio/script/compiler; T=script/compiler/src/test/kotlin/studio/script/compiler
rm -rf $S/clean; mkdir -p $S/clean; cp -r $R $S/clean/main
printf 'package studio.script.compiler\npublic object Zz { @Volatile public var n: Int = 0 }\n' > $R/Zz.kt
if cat $S/mutlib.py $1 > $S/mutrun.py && python3 -I $S/mutrun.py; then
N=$(python3 -I -c "import json;print(max(map(int,json.load(open('$S/names.json')))))")
{ echo '@file:Suppress("ALL")'; echo 'package studio.script.compiler'; echo 'import org.junit.Test'; echo 'import org.junit.runner.JUnitCore'
echo 'internal class ZzBreakTest { @Test fun breaks() { for (n in 0..'$N') { Zz.n = n'
echo "val result = JUnitCore.runClasses($(echo $2 | sed 's/,/::class.java, /g')::class.java)"
echo 'println("ZZ break $n: ran ${result.runCount} red ${result.failures.map { it.description.methodName }}"); Zz.n = 0 } } }'; } > $T/ZzBreakTest.kt
bash $S/br.sh > $S/br2.txt; python3 -I - <<'P'
import json,re
n=json.load(open('/tmp/claude-0/s/235108069651/scratchpad/c/names.json'))
t=open('/tmp/claude-0/s/235108069651/scratchpad/c/br2.txt').read(); print('\n'.join(l for l in t.split('\n') if not l.startswith('ZZ'))[:2500])
for m in re.finditer(r'ZZ break (\d+): ran (\d+) red \[(.*)\]',t):
    k=int(m[1]); r=[x for x in m[3].split(', ') if x]
    print(k,m[2],len(r),'GREEN '+n.get(str(k),'') if not r else r[0])
P
fi
rm -rf $R; cp -r $S/clean/main $R; rm -f $T/ZzBreakTest.kt; git status --short | grep -c Zz
