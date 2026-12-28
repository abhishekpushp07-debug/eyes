/* Every ending gets a replay check. Deterministic, chooses new answers with a fixed seed. */
const assert=require('node:assert/strict'),fs=require('fs'),path=require('path');
const source=fs.readFileSync(path.join(__dirname,'Tareekh.html'),'utf8').split('<script>').pop().split('</script>')[0];
const {walk,best,chapters,gate}=Function(source.slice(0,source.indexOf('function braced'))+';return {walk,best,chapters,gate}')();
assert.equal(chapters.length,15);
let s=114501;
const rand=()=>((s=s*16807%2147483647)/2147483647),seen=new Map,rows=new Set,answers=new Set,expected=new Set,keys=new Set,panels=new Set,ids=new Set;
const shelf=chapters.at(-1).shelf.items;
for(const c of chapters){
 for(const v of c.ev){
  ids.add(c.n+'/'+v.i);if(v.k==='ending')expected.add(v.i)
  for(let j=0;j<(v.o||[]).length;j++)keys.add(c.n+'/'+v.i+'/'+j)
 }
}
// With exactly one core decision, even overapproximating other flags must leave exactly one ending.
const terminal=chapters.at(-1).ev.filter(v=>v.k==='ending');
const flags=['REPLY15','VOICE15','DIYA','SCREW','FILE','BENCH','WHOLE','NAME'];
let count=0;
for(const route of ['ROW15','OWN15','CHAIR15','PRAISE15']){
 for(let m=0;m<256;m++){
  const fs=new Set([route,...flags.filter((_,i)=>m&(1<<i))]);
  assert.equal(terminal.filter(v=>gate(v.g,fs)).length,1);count++;
 }
}
console.log(count,'ending guard combinations');
for(const item of shelf)for(const [n,q,label,ok] of item.at){
 const source=chapters[n-1].ev.find(v=>v.i===q);assert.equal(source.k,'q');
 assert(ok.every(i=>source.o[i]),label);
}
const checked=new Set();
for(let run=0;run<6500;run++){
 const h=[],choose=(v,f,r,n)=>{
  const good=r.opts.filter(i=>!r.trail.includes(i));
  const i=run===0?best(v,f):good[Math.floor(rand()*good.length)];
  assert(Number.isInteger(i));h.push(i);answers.add(n+'/'+v.i+'/'+i);return i;
 };
 let c=walk(15,false,choose);
 assert.equal(c.q,null);
 const which=c.pages[15].filter(r=>r.v.k==='ending');
 assert.equal(which.length,1,'ending count');
 const end=which[0].v, label=end.t.split('\n')[0].split('·').pop().trim();
 assert(shelf.some(x=>x.title===label));panels.add(end.i);
 for(let j=1;j<=15;j++)for(const r of c.pages[j])rows.add(j+'/'+r.v.i)
 if(!checked.has(end.i)){
  checked.add(end.i);
  seen.set(label,h);
  let again=walk(15,false,h);assert.deepEqual(again.fs,c.fs);
  assert.equal(again.pages[15].find(x=>x.v.k==='ending').v.i,end.i);
 }
 if(run>=200&&answers.size===keys.size&&rows.size===ids.size&&seen.size===9){
  console.log('Trials',run+1);break
 }
}
console.log({branches:seen.size,panels:panels.size,expected:expected.size,answers:answers.size,options:keys.size,events:rows.size,all:ids.size,missed:[...ids].filter(x=>!rows.has(x)).slice(0,25),unplayed:[...keys].filter(x=>!answers.has(x)).slice(0,25)});
assert.equal(seen.size,shelf.length);assert.deepEqual(expected,panels);
assert.deepEqual(answers,keys);assert.deepEqual(rows,ids);
