"""All breaks at once behind a switch: every broken expression becomes `when (System.getProperty("mut"))`."""
import sys, os, json, importlib
R='/home/user/w4/'
def put(M):
    seen=set(); n=0; names=[]
    texts={}
    for f,a,bs,*rest in M:
        pre,post=rest[0] if rest else ('','')
        p=R+f; s=texts.get(p) or open(p).read()
        if s.count(pre+a+post)!=1: print('??',s.count(pre+a+post),f,a); sys.exit(1)
        arms=''
        for name,b in bs:
            n+=1; names.append(name); arms+=f'"{n}" -> {{ {b} }}\n'
        if len(bs)==1 and bs[0][1]=='Unit':
            texts[p]=s.replace(pre+a+post,f'{pre}if (System.getProperty("mut") != "{n}") {{ {a} }}{post}'); continue
        if a.startswith('::'):
            texts[p]=s.replace(a,f'{{ input -> when (System.getProperty("mut")) {{ "{n}" -> emptyList(); else -> {a[2:]}(input) }} }}'); continue
        texts[p]=s.replace(pre+a+post,f'{pre}(when (System.getProperty("mut")) {{\n{arms}else -> {{ {a} }}\n}}){post}')
    for p,s in texts.items(): open(p,'w').write(s)
    return names
def runner(path,pkg,name,classes,names,out,extra=''):
    lst=', '.join(c+'::class.java' for c in classes)
    ns=', '.join(json.dumps(x).replace('$','\\$') for x in names)
    os.makedirs(os.path.dirname(R+path),exist_ok=True)
    open(R+path,'w').write(f'''package {pkg}

import org.junit.Test
import org.junit.runner.JUnitCore
import java.io.File

internal class {name} {{
    @Test
    fun all() {{
        val out = File("{out}")
        out.writeText("")
        val names = listOf("none", {ns})
        for ((n, name) in names.withIndex()) {{
            System.setProperty("mut", n.toString())
            val result = JUnitCore.runClasses({lst})
            val failed = result.failures.map {{ it.description.className.substringAfterLast('.') + "." + it.description.methodName }}
            val kind = if (failed.isEmpty()) "SURVIVED" else "caught"
            out.appendText("$n $kind ${{result.runCount}} ${{failed.size}} | $name | ${{failed.take(9)}} ${{result.failures.firstOrNull()?.message?.take(160)?.replace('\\n', ' ')}}\\n")
        }}
        System.clearProperty("mut")
    }}
}}
''')
