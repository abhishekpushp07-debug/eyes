const fs=require('fs'),path=require('path');
const load=f=>fs.readFileSync(path.join(__dirname,f),'utf8'),html=load('Tareekh-Chapter-04.html'),src=html.split('<script>').pop().split('</script>')[0];
const {chapters,walk,vault,illustrate}=new Function(src.slice(0,src.indexOf('function braced'))+';return {chapters,walk,vault,illustrate}')();
const w=walk(chapters.length,true)
if(w.q)throw Error('reading route stopped early');
const book=chapters.map(c=>({n:c.n,title:c.title,date:c.date,lead:c.lead,art:illustrate(c.n),rows:w.pages[c.n].map(r=>{const v=r.v,a=v.o?.[r.sel];return {i:v.i,k:v.k,t:v.t,time:v.time,who:v.who=='ME'?r.pov:v.who,own:v.who=='ME',a:a?.a,r:a?.r,docs:[...new Set([...v.k==='paper'?[v.t]:[],...v.m||[],...v.ref||[],...a?.p||[]])].map(k=>[k,vault[k]])}})}))
process.stdout.write(JSON.stringify(book.slice(-1)))
