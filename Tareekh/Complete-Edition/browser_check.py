"""Checks the offline release. Supply an installed Chromium path optionally."""
from pathlib import Path as P
from playwright.sync_api import sync_playwright
import sys,json
home=P(__file__).resolve().parent
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=sys.argv[1] if len(sys.argv)>1 else None,args=['--no-sandbox','--disable-dev-shm-usage','--disable-gpu'])
 for w in [320,390,1024]:
  context=b.new_context(viewport={'width':w,'height':780},offline=True,accept_downloads=True)
  page=context.new_page()
  err=[];page.on('pageerror',lambda e:err.append(str(e)))
  page.goto((home/'Tareekh.html').as_uri())
  N=page.evaluate('chapters.length')
  page.evaluate('document.fonts.ready')
  assert page.evaluate('document.documentElement.scrollWidth<=innerWidth+2')
  page.locator('#film1').click()
  page.locator('[data-k=go]').click()
  totals=[]
  for n in range(1,N+1):
   result=page.evaluate("""([numChapter,variant])=>{
   const check=(v,s)=>{if(!v)throw Error(s+' / '+n+' / '+current?.v.i)};
   check(n===numChapter&&current&&!reader,'entry');
   let it=0,over=0;
   while(current&&it++<220){
    const v=current.v;let opt=best(v,ctx.fs);
    if(variant===390){const opts=current.opts.filter(j=>!current.trail.includes(j));
     opt=opts.find(j=>v.o[j].look||v.retry&&v.o[j].x)??opts[opts.length-1]}
    if(variant===1024){const opts=current.opts.filter(j=>!v.o[j].look&&!(v.retry&&v.o[j].x));opt=opts[(numChapter*7+it*43)%opts.length]}
    let button=document.querySelector('#pending [data-k=select][data-i="'+opt+'"]');
    check(button,'button');button.click();
    if($('panel').open){const ok=$('panel').querySelector('[data-k=choose]');check(ok,'confirm');ok.click()}
    if(document.documentElement.scrollWidth>innerWidth+2)over++;
   }
   check(!current&&it>0,'end')
   let cp=decode({edition:'tareekh-season-one',h:mem.h,n:n});
   check(cp.h.length===ctx.idx,'save');
   action('prefs');action('close');action('kaun');action('kaun','ab');action('close');action('shelf');action('close');
   if(n===7){inspect('P709');check($('content').querySelector('select.pages'),'pages');action('panna',2);action('tab');action('close');action('openpage',2);check(mem.panna===2,'bookmark');action('close')}
   return [it,over]}""",[n,w])
   totals.append(result)
   if n==4:
    with page.expect_download(timeout=5000) as d:page.evaluate("action('export')")
    s=json.loads(d.value.path().read_bytes());assert s['n']==4
    page.reload();page.locator('[data-k=resume]').click()
    assert page.evaluate('n===4&&!current&&!reader')
    page.evaluate("action('home');action('transfer')")
    page.locator('#restore').set_input_files(dict(name="save.json",mimeType="application/json",buffer=json.dumps(s).encode()))
    page.locator('[data-k=replace]').click()
    assert page.evaluate('n===4&&!current&&!reader')
   if n<N:page.locator('button[data-k=next]').click()
  chk=page.evaluate("""()=>{
   let choices=mem.h.length;
   action('home');action('read');action('jump',chapters.length);
   if(n!==chapters.length||!reader||current)throw Error('reading');
   action('play');if(mem.h.length!==choices||reader||current)throw Error('play');
   const h=ctx.questions.find(x=>x.n===4&&x.id==='137');
   action('rewind',String(h.idx));if(n!==4||current.v.i!=='137')throw Error('rewind');
   action('wipe');if(n!==1||mem.h.length)throw Error('wipe');
   return choices
  }""")
  print(w,N,chk,totals,'errors',str(err)[:140],flush=True)
  assert not err and not any(z[1] for z in totals)
  context.close()
 b.close()
