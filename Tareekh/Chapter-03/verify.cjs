// Run after build.py. Uses the actual route reader in the HTML.
const fs=require('fs'),assert=require('assert'),path=require('path');
const root=__dirname,html=fs.readFileSync(path.join(root,'Tareekh-Chapter-03.html'),'utf8'),source=html.split('<script>').pop().split('</script>')[0];
const chapter=JSON.parse(fs.readFileSync(path.join(root,'assets','chapter.json')));
const testSource=source.slice(0,source.indexOf('function braced'));
const make=new Function(testSource+';return {walk,best,gate,chapters,vault,KAUN,names,decodeLast}');
const {walk,best,gate,chapters,vault,KAUN,names,decodeLast}=make();
assert.deepStrictEqual(chapters,[chapter]);
const e=chapter.ev,ids=new Set(e.map(r=>r.i));assert(ids.size===e.length);
for(let r of e)for(let k of [r.k==='paper'?r.t:null,...r.ref||[],...r.m||[],...(r.o||[]).flatMap(o=>o.p||[])].filter(Boolean))assert(vault[k],k);
for(let p of KAUN.log)for(let l of p.l)if(l.c===3)assert(ids.has(l.i),l.i)
const coverage=new Set,visited=new Set,expected=new Set,counts=new Set;let seed=44756,extra=0;
for(let r of e)if(r.k==='q')r.o.forEach((_,i)=>expected.add(r.i+'_'+i))
const ran=()=>((seed=seed*16807%2147483647)/2147483647);

const prior=names.reduce((a,x)=>a.flatMap(r=>x.map((_,j)=>[...r,j])),[[]]);
assert.equal(prior.length,1152);
const cross=new Set,routeAreas=new Set;let total=0;
for(let k=0;k<3;k++)for(let a of prior){
 let h=[],ctx;
 for(let j=0;j<95;j++){
  ctx=walk(1,false,h,a);
  if(!ctx.q)break;
  const q=ctx.q,v=q.v;

  if(v.i==='19')assert(ctx.seen.has('P301'));
  if(v.i==='42')assert(!ctx.seen.has('P0302'));
  if(v.i==='163')assert(!ctx.seen.has('P309'));
  if(v.i==='257')assert(!ctx.seen.has('P0306'));
  if(v.i==='379')assert(!ctx.seen.has('P318'));
  if(v.i==='584')assert(!ctx.seen.has('P324'));
  const os=q.opts.filter(i=>!q.trail.includes(i));
  let i=k===0?best(v,ctx.fs):os[Math.floor(ran()*os.length)];assert(Number.isInteger(i),v.i);
  coverage.add(v.i+'_'+i);h.push(i);if(v.retry&&v.o[i].x)extra++;
 }
 assert(!ctx.q);
 const rows=ctx.pages[1],id=new Set(rows.map(r=>r.v.i));
 for(let i of id)visited.add(i);
 counts.add(ctx.questions.length);

 assert(id.has('538b')===ctx.fs.has('WENT'));
 assert(id.has('538e')!==ctx.fs.has('WENT'));
 assert.equal(rows.at(-1).v.i,'590');
 assert(id.has('429'));assert(id.has('379a'));
 if(total===0)assert.deepStrictEqual(rows.map(r=>r.v.i),walk(1,true).pages[1].map(r=>r.v.i));
 cross.add(a.join(''));routeAreas.add(['WENT','LATE2','ALARM2','HOLD3','ASKSHOT','PING3','IRAKHOLA3','CAR3'].map(v=>Number(ctx.fs.has(v))).join(''));total++;
}
console.log({total,priorStates:cross.size,branchIntersections:routeAreas.size,steps:[...counts],options:coverage.size,possible:expected.size,events:ids.size,visited:visited.size,retries:extra,missing:[...ids].filter(i=>!visited.has(i))});
assert.deepStrictEqual(coverage,expected);assert.deepStrictEqual(ids,visited);
