// Run after build.py. Uses the actual route reader in the HTML.
const fs=require('fs'),assert=require('assert'),path=require('path');
const root=__dirname,html=fs.readFileSync(path.join(root,'Tareekh-Chapter-02.html'),'utf8'),source=html.split('<script>').pop().split('</script>')[0];
const chapter=JSON.parse(fs.readFileSync(path.join(root,'assets','chapter.json')));
const testSource=source.slice(0,source.indexOf('function braced'));
const make=new Function(testSource+';return {walk,best,gate,chapters,vault,KAUN}');
const {walk,best,gate,chapters,vault,KAUN}=make();
assert.deepStrictEqual(chapters,[chapter]);
const e=chapter.ev,ids=new Set(e.map(r=>r.i));assert(ids.size===e.length);
for(let r of e)for(let k of [r.k==='paper'?r.t:null,...r.ref||[],...r.m||[],...(r.o||[]).flatMap(o=>o.p||[])].filter(Boolean))assert(vault[k],k);
for(let p of KAUN.log)for(let l of p.l)if(l.c===2)assert(ids.has(l.i),l.i)
const coverage=new Set,visited=new Set,expected=new Set,counts=new Set;let seed=44756,extra=0;
for(let r of e)if(r.k==='q')r.o.forEach((_,i)=>expected.add(r.i+'_'+i))
const ran=()=>((seed=seed*16807%2147483647)/2147483647);
const prior=[];
for(let opt=0;opt<6;opt++)for(let i=0;i<96;i++)prior.push([i%2,i>>1&1,i>>2&1,i>>3&1,Math.floor(i/32),i>>4&1,opt%2,Math.floor(opt/2)]);
assert.equal(new Set(prior.map(q=>q.join(''))).size,576);
const cross=new Set,routeAreas=new Set;let total=0;
for(let k=0;k<4;k++)for(let a of prior){
 let h=[],ctx;
 for(let j=0;j<95;j++){
  ctx=walk(1,false,h,a);
  if(!ctx.q)break;
  const q=ctx.q,v=q.v;
  if(v.i==='116b'){assert(!ctx.seen.has('P204'));assert(ctx.seen.has('P205'))}
  if(v.i==='308')assert(!ctx.seen.has('P212'));
  if(v.i==='148')assert(!ctx.seen.has('P207'));
  if(v.i==='157')assert(ctx.seen.has('P207'));
  if(v.i==='447')assert(ctx.seen.has('P0205'));
  if(v.i==='508Q')assert(!ctx.seen.has('P0205'));
  const os=q.opts.filter(i=>!q.trail.includes(i));
  let i=k===0?best(v,ctx.fs):os[Math.floor(ran()*os.length)];assert(Number.isInteger(i),v.i);
  coverage.add(v.i+'_'+i);h.push(i);if(v.retry&&v.o[i].x)extra++;
 }
 assert(!ctx.q);
 const rows=ctx.pages[1],id=new Set(rows.map(r=>r.v.i));
 for(let i of id)visited.add(i);
 counts.add(ctx.questions.length);
 assert.equal(ctx.questions.length,37);
 for(let [i,f] of [['490ate','ATE'],['554i','BHINDI'],['508i','BHINDI'],['554o','LINEOPEN'],['594a','LINEOPEN'],['508h','OTHERPLATE'],['485dab','DABBA2'],['406r11pen12','WENT']])assert.strictEqual(id.has(i),ctx.fs.has(f),i);
 for(let [u,v] of [['508i','508j'],['554n','554p'],['554i','554j'],['594a','594b'],['508h','508g'],['490ate','490no'],['406r11pen12','406r11pen13']])assert(id.has(u)!==id.has(v));
 assert.equal(['608p0','608p1','608p2'].filter(k=>id.has(k)).length,1);assert(id.has('608p'+a[7]));
 assert(id.has('406proof')&&id.has('406r11pen19'));
 assert.equal(rows.at(-1).v.i,'626');
 assert(!ctx.seen.has('P0205'));assert(ctx.hidden.has('P0205'));
 for(let [x,f] of [['3','RIG'],['86','WENT'],['125a','BADA5'],['125b','BADA4'],['190i','SOJA'],['220','BLESSED'],['429a','REMOVED1'],['349c','WENT'],['341','CHAUTHI2'],['318a','INKAAR2'],['449','LATE2'],['587','SAATH_M'],['361','SLOW']])assert.equal(id.has(x),ctx.fs.has(f),x+' '+f);
 for(let [x,y] of [['3','5'],['86','91'],['125a','125b'],['190i','190m'],['252','254'],['340b','334'],['449','450'],['589','592']])assert(id.has(x)!==id.has(y),x+'/'+y);
 if(total===0)assert.deepStrictEqual(rows.map(r=>r.v.i),walk(1,true).pages[1].map(r=>r.v.i));
 cross.add(a.join(''));routeAreas.add(['SOJA','WENT','SLOW','CHAUTHI2','SAATH_M'].map(v=>Number(ctx.fs.has(v))).join(''));total++;
}
console.log({total,priorStates:cross.size,branchIntersections:routeAreas.size,steps:[...counts],options:coverage.size,possible:expected.size,events:ids.size,visited:visited.size,retries:extra,missing:[...ids].filter(i=>!visited.has(i))});
assert.deepStrictEqual(coverage,expected);assert.deepStrictEqual(ids,visited);assert.equal(routeAreas.size,32);
