#!/usr/bin/env python3
"""python3 tools/drawn.py [out folder]     Photographs every picture the web game draws in code (papers, screens, maps, drawn scenes), in both languages,
so a player that cannot run this code (Kotlin) still has a picture for it. Name = FNV-1a hash of the picture's data + language."""
import json, pathlib, subprocess, sys, http.server, socketserver, threading, os, io
from PIL import Image
from playwright.sync_api import sync_playwright
ROOT = pathlib.Path(__file__).resolve().parent.parent; OUT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else ROOT/'cache/drawn'); OUT.mkdir(parents=True,exist_ok=True)
site = pathlib.Path('/tmp/tk-drawn'); subprocess.run(['node',str(ROOT/'tools/build.cjs')],env={**os.environ,'OUT':str(site),'LINK':'1'},check=True,capture_output=True)
class H(http.server.SimpleHTTPRequestHandler):
    def __init__(self,*a,**k): super().__init__(*a,directory=str(site),**k)
    def log_message(self,*a): pass
class S(socketserver.ThreadingMixIn,http.server.HTTPServer): daemon_threads = True
srv = S(('127.0.0.1',0),H); threading.Thread(target=srv.serve_forever,daemon=True).start()
JS = r'''() => { const TK = TAREEKH, c = TK.debug.chapter, seen = new Map()
 const fnv = s => { let h = 0x811c9dc5; for (const b of new TextEncoder().encode(s)) { h ^= b; h = Math.imul(h,0x01000193) >>> 0 } return h.toString(16).padStart(8,'0') }
 const add = (a,at) => { if (!a || typeof a !== 'object' || a.art || a.film) return; const k = fnv(JSON.stringify(a)); if (!seen.has(k)) seen.set(k,{k,a,at,kind:Object.keys(a)[0]}) }
 for (const s of c.scenes) { add(s.art,s.id); for (const v of s.variants || []) add(v.art,s.id) } for (const e in c.evidence || {}) add(c.evidence[e].art,'diary '+e)
 window.LIST = seen; return [...seen.values()].map(x => ({k:x.k,at:x.at,kind:x.kind})) }'''
SHOW = r'''k => { document.getElementById('shot')?.remove(); const TK = TAREEKH, x = LIST.get(k), f = document.createElement('div'); f.id = 'shot'; f.className = 't-frame'; f.style.cssText = 'position:fixed;left:0;top:0;width:1200px;height:900px;z-index:99999;background:#0b0b0b;aspect-ratio:auto;max-height:none;margin:0;border-radius:0'; const n = TK.visual(x.a,TK.debug.chapter,{}); f.append(n); const g = document.createElement('div'); g.id = 'shot'; f.id = ''; g.className = 't-page framed'; g.dataset.ch = String(TK.debug.chapter.n).padStart(2,'0'); g.style.cssText = 'position:fixed;inset:0;z-index:99999;display:block;padding:0;margin:0;background:#0b0b0b;transform:none;animation:none'; g.append(f); document.getElementById('app').append(g); return n.childElementCount }'''
index = {}; bad = []
with sync_playwright() as p:
    b = p.chromium.launch(args=['--force-prefers-reduced-motion']); pg = b.new_page(viewport={'width':1200,'height':900}); pg.on('pageerror',lambda e: bad.append(str(e)[:160]))
    for lang in ('hi','en'):
        pg.goto(f'http://127.0.0.1:{srv.server_port}/index.html'); pg.wait_for_function('window.TAREEKH && TAREEKH.debug'); pg.evaluate("l => { TAREEKH.lang = l; window.TAREEKH_FAST = true }",lang)
        for n in range(1,16):
            pg.evaluate('''async n => { if (!TAREEKH.chapters[n]) for (const f of CHAPTERS[n].files) await new Promise((yes,no) => { const css = f.endsWith('.css'), s = document.createElement(css ? 'link' : 'script'); if (css) { s.rel = 'stylesheet'; s.href = f } else { s.async = false; s.src = f } s.onload = yes; s.onerror = no; document.head.append(s) }); await TAREEKH.debug.start(n) }''',n); pg.wait_for_function('n => TAREEKH.debug.chapter?.n === n',arg=n)
            for x in pg.evaluate(JS):
                if not pg.evaluate(SHOW,x['k']): bad.append(f"{n} {x['at']} draws nothing")
                pg.wait_for_timeout(650 if x['kind'] == 'draw' else 120); im = Image.open(io.BytesIO(pg.screenshot())).convert('RGB'); name = x['k']+'-'+lang+'.webp'; im.save(OUT/name,quality=80,method=6)
                e = index.setdefault(x['k'],{'kind':x['kind'],'chapter':n,'at':x['at'],'files':{}}); e['files'][lang] = name
                if len(im.resize((40,30)).getcolors(1200) or []) < 4: bad.append(f"{n} {x['at']} {lang} looks empty")
    b.close()
for k,e in index.items(): # one file is enough when both languages look the same
    f = e['files']
    if len(f) == 2 and (OUT/f['hi']).read_bytes() == (OUT/f['en']).read_bytes(): (OUT/f['en']).unlink(); f['en'] = f['hi']
(OUT/'index.json').write_text(json.dumps(index,ensure_ascii=False,indent=0)); size = sum(x.stat().st_size for x in OUT.glob('*.webp'))
print(len(index),'drawings,',len(list(OUT.glob('*.webp'))),'files,',round(size/1048576,1),'MB'); print('\n'.join(bad[:20]) or 'clean')
