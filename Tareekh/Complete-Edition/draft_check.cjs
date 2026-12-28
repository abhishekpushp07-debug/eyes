/* Check all four pairs of remembered drafts, including the recipient and deletion text. */
const assert=require('node:assert/strict'),fs=require('fs'),path=require('path');
const src=fs.readFileSync(path.join(__dirname,'Tareekh.html'),'utf8').split('<script>').pop().split('</script>')[0];
const {walk,chapters}=Function(src.slice(0,src.indexOf('function braced'))+';return {walk,chapters}')();
const before=JSON.stringify(chapters[14]),seen=new Set(),purges=new Set();
let total=0,s=31415;
for(let i=0;i<1200;i++){
 const w=walk(15,false,(v,flags,row,n)=>{
  if(n===15&&v.i==='321')return [6,13,16][i%3];
  let good=row.opts.filter(j=>!v.o[j].look&&!(v.retry&&v.o[j].x));
  return good[(s=s*16807%2147483647)%good.length];
 });
 assert.equal(w.q,null);
 const pg=w.pages[15],get=id=>pg.find(r=>r.v.i===id)?.v;
 let ds=[];
 for(let c=1;c<=13;c++)for(const r of w.pages[c])if(r.v.t.includes('Draft, saved'))ds.push(r.v.t.split('"')[1]);
 assert.equal(ds.length,16);
 for(const [ix,dt] of ds.entries())assert(get('321').o[ix].a.endsWith(dt),'draft '+ix);
 const k=Number(w.fs.has('UTRI7'))*2+Number(w.fs.has('KUNDI12'));
 for(const [num,sent,received,gone] of [[7,'328','351','1018'],[14,'335','358','1025']]){
  if(w.fs.has('SEND'+num)){
   assert(get(sent).t.endsWith(ds[num-1]));assert(get(received).t.endsWith(ds[num-1]));seen.add(k+'/'+num)
  }
  if(get(gone)){assert(get(gone).t.includes(ds[num-1]));purges.add(k+'/'+num)}
 }
 total++;
 if(i>=100&&seen.size===8&&purges.size===8)break;
}
assert.equal(JSON.stringify(chapters[14]),before);assert.equal(seen.size,8);assert.equal(purges.size,8);
console.log({plays:total,deliveryChecks:seen.size,eraseChecks:purges.size})
