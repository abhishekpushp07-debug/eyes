const {chromium}=require('playwright')
const Q='/tmp/claude-0/s/586396668877/scratchpad/qb/'
;(async()=>{
 const b=await chromium.launch()
 for(const [t,w,h,scheme] of [['mini',1280,900,'light'],['big',1280,900,'dark'],['big',390,844,'light']]){
  const p=await b.newPage({viewport:{width:w,height:h},colorScheme:scheme});const errs=[];p.on('pageerror',e=>errs.push(e.message));p.on('console',m=>errs.push(m.text()))
  await p.goto('file://'+Q+'desk/build/reports/titles/'+t+'/branches-s1.html')
  await p.screenshot({path:Q+`shots/br-${t}-${w}.png`})
  const r=await p.evaluate(()=>{
   const all=[...document.querySelectorAll('button[data-flag]')],nav=[...document.querySelectorAll('nav button')]
   const first=nav.map(b=>b.dataset.flag).sort((x,y)=>all.filter(a=>a.dataset.flag===y).length-all.filter(a=>a.dataset.flag===x).length)[0]
   nav.find(b=>b.dataset.flag===first).click()
   const lit=all.filter(b=>b.classList.contains('lit'))
   const same=lit.every(b=>b.dataset.flag===first)&&lit.length===all.filter(a=>a.dataset.flag===first).length
   return {first,lit:lit.length,same,forks:document.querySelectorAll('details').length,wide:document.documentElement.scrollWidth>innerWidth,links:document.querySelectorAll('.look a').length,depth:Math.max(...[...document.querySelectorAll('details')].map(d=>{let n=0;for(;d;d=d.parentElement.closest('details'))n++;return n}))}})
  console.log(t,w,JSON.stringify(r),errs.join(' '))
  // a second click takes the light away; a link to a fork opens a closed one
  await p.evaluate(()=>document.querySelector('nav button.lit').click());console.log('lit after second click',await p.locator('.lit').count())
  await p.evaluate(()=>{document.querySelectorAll('details').forEach(d=>d.open=false);document.querySelector('nav button').click()})
  console.log('opened by a flag',await p.locator('details[open]').count())
  await p.screenshot({path:Q+`shots/br2-${t}-${w}.png`})
  await p.close()}
 await b.close()})()
