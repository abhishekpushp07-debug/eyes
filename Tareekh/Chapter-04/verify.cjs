const fs=require('fs'),assert=require('assert'),path=require('path');
const load=f=>fs.readFileSync(path.join(__dirname,f),'utf8'),html=load('Tareekh-Chapter-04.html'),source=html.split('<script>').pop().split('</script>')[0];
new Function(source);
const api=new Function(source.slice(0,source.indexOf('function braced'))+';return {walk,best,gate,chapters,vault,KAUN,FFT}')();
const {walk,best,gate,chapters,vault,KAUN,FFT}=api;
const N=chapters.length, all=new Set, options=new Set, visited=new Set, chosen=new Set, outcomes=new Set,bridges=[],trials=Number(process.env.TRIALS||160);
for(const c of chapters){
 const ids=new Set(c.ev.map(e=>e.i)),n=c.n;
 assert.deepStrictEqual(c,JSON.parse(load('assets/'+String(n).padStart(2,'0')+'.json')));
 assert.equal(ids.size,c.ev.length);
 for(const v of c.ev){
  const k=n+'/'+v.i;all.add(k);
  for(const a of [v.k==='paper'?v.t:null,...v.ref||[],...v.m||[],...(v.o||[]).flatMap(o=>o.p||[])].filter(Boolean))assert(vault[a],k+' missing '+a);
  if(v.k=='q'){assert(v.o.length);v.o.forEach((o,i)=>options.add(k+'/'+i))}
 }
 for(const p of KAUN.log)for(const l of p.l)if(l.c===n&&!ids.has(l.i))bridges.push([n,l.i,p.id])
}
let seed=25062028;const ran=()=>((seed=seed*16807%2147483647)/2147483647);
const pref=walk(N,true);assert(!pref.q);
let first=0,ret=0,min=Infinity,max=0
for(let t=0;t<trials;t++){
 let h=[],mode=t%10;
 const pick=(v,flags,r,j)=>{
  const valid=r.opts.filter(i=>!r.trail.includes(i)),finish=valid.filter(i=>!v.o[i].look&&!(v.retry&&v.o[i].x));assert(finish.length,j+'/'+v.i);
  const misses=valid.filter(i=>!finish.includes(i)),pool=mode===0?finish:mode===1&&misses.length?misses:valid;
  let i=t===0?best(v,flags):pool[Math.floor(ran()*pool.length)];
  if(v.retry&&v.o[i].x)ret++;
  h.push(i);chosen.add(j+'/'+v.i+'/'+i);return i;
 };
 const w=walk(N,false,pick);assert(!w.q&&w.idx===h.length);
 if(t%25===0){const replay=walk(N,false,h);assert(!replay.q);assert.deepStrictEqual(w.fs,replay.fs)}
 for(let j=1;j<=N;j++)for(const row of w.pages[j]){
  const v=row.v;visited.add(j+'/'+v.i);if(v.k==='ending')outcomes.add(v.t.split('\n')[0].split('·').pop().trim())
 }
 min=Math.min(min,w.questions.length);max=Math.max(max,w.questions.length)
}
const missing=(a,b)=>[...a].filter(x=>!b.has(x))
console.log(JSON.stringify({chapters:N,trials,events:visited.size,totalEvents:all.size,options:chosen.size,totalOptions:options.size,missedEvents:missing(all,visited).slice(0,35),missedOptions:missing(options,chosen).slice(0,35),endings:[...outcomes],retryAttempts:ret,min,max,bridges,FFT}));
assert.equal(bridges.length,0)
assert.equal(all.size,visited.size);assert.equal(options.size,chosen.size);
assert.equal(chapters[3].ev.length,884);assert.equal(chapters[3].ev.filter(v=>v.k==='q').length,38);
assert.equal(chapters[3].ev.flatMap(v=>v.o||[]).length,77);
