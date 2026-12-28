// Run after build.py. Uses the actual route reader in the HTML.
const fs=require('fs'),assert=require('assert'),path=require('path');
const root=__dirname,html=fs.readFileSync(path.join(root,'Tareekh-Chapter-01.html'),'utf8'),source=html.split('<script>').pop().split('</script>')[0];
const chapter=JSON.parse(fs.readFileSync(path.join(root,'assets','chapter.json')));
const testSource=source.slice(0,source.indexOf('function braced'));
const make=new Function(testSource+';return {walk,best,gate,chapters,vault,KAUN}');
const {walk,best,gate,chapters,vault,KAUN}=make();
assert.deepStrictEqual(chapters,[chapter]);
const e=chapter.ev,ids=new Set(e.map(r=>r.i));assert(ids.size===e.length);
for(let r of e)for(let k of [r.k==='paper'?r.t:null,...r.ref||[],...r.m||[],...(r.o||[]).flatMap(o=>o.p||[])].filter(Boolean))assert(vault[k],k);
for(let p of KAUN.log)for(let l of p.l)assert(ids.has(l.i),l.i)
const coverage=new Set,visited=new Set,expected=new Set,counts=new Set;let seed=44756,extra=0;
for(let r of e)if(r.k==='q')r.o.forEach((_,i)=>expected.add(r.i+'_'+i))
const ran=()=>((seed=seed*16807%2147483647)/2147483647);
for(let j=0;j<600;j++){
 let h=[],ctx;
 for(let step=0;step<95;step++){
  ctx=walk(1,false,h);let q=ctx.q;if(!q)break;let v=q.v;
  if(v.i==='371a')assert(!ctx.seen.has('A0107'));
  let options=q.opts.filter(i=>!q.trail.includes(i)),i=j===0?best(v,ctx.fs):options[Math.floor(ran()*options.length)];
  assert(Number.isInteger(i),v.i);coverage.add(v.i+'_'+i);h.push(i);if(v.retry&&v.o[i].x)extra++
 }
 assert(!ctx.q);let rows=ctx.pages[1],id=new Set(rows.map(r=>r.v.i));for(let i of id)visited.add(i);
 counts.add(ctx.questions.length);
 for(let [a,b] of [['417a','426a'],['457','460'],['481','482'],['432','433'],['327','328'],['188','192'],['54','57']])assert(id.has(a)!==id.has(b),a);
 for(let [a,f] of [['417a','WENT'],['305','RIG'],['481','FACE'],['457','SOJA'],['188','ATE'],['54','ABHI1'],['48a','UTHI'],['116','GALAT'],['399','BLESSED'],['401','FORBADE'],['442','HOME'],['328c','BADA4'],['104b','SHARP1a'],['214a','SHARP1b']])assert(id.has(a)===ctx.fs.has(f),a);
 assert.deepStrictEqual(rows.at(-1).v.i,'485');
 const play=(q)=>rows.find(r=>r.v.i===q)?.v.t;
 assert(play('372b').split('“')[1].split('”')[0]===play('467').split('"')[1]);
 if(!j){assert.deepStrictEqual(rows.map(r=>r.v.i),walk(1,true).pages[1].map(r=>r.v.i));}
}
console.log({routes:600,questions:[...counts],testedOptions:coverage.size,availableOptions:expected.size,events:ids.size,eventsSeen:visited.size,wrongRetries:extra,missingEvents:[...ids].filter(i=>!visited.has(i))});assert.deepStrictEqual(coverage,expected);assert.strictEqual(ids.size,visited.size)
