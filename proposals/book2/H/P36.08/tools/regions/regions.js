"use strict";
const $=id=>document.getElementById(id);
const layers=[...document.querySelectorAll("svg")];
let saved="", rows=[], prefix="", points=[], scan=false;
function check(ok,msg){ if(!ok) throw Error(msg); }
function bind(id,fn){
  $(id).onclick=()=>{try{fn();}catch(e){$("notice").textContent=e.message;}};
}
function validate(r,list){
  const {id,shape,coords:c,altLabel}=r;
  check(typeof altLabel==="string" && Array.isArray(c) && (scan || typeof id==="string"),
        "Check region ID, coordinates and label.");
  check(altLabel.trim(),"Enter a label or words.");
  check(scan || (id.trim() && !list.some(p=>p.id===id)),"Use a unique region ID.");
  check(c.every(n=>Number.isFinite(n)&&n>=0&&n<=1),"Use numbers from 0 to 1.");
  const [x,y,w,h]=c;
  if(shape==="rect") check(c.length===4&&w>0&&h>0&&x+w<=1&&y+h<=1,"Check rectangle bounds.");
  else if(shape==="circle") check(c.length===3&&w>0&&w<=Math.min(x,y)&&Math.max(x,y)+w<=1,"Check circle bounds.");
  else {
    check(shape==="polygon"&&c.length>=6&&c.length%2===0,"Enter at least three vertices.");
  }
  check(geometry.area(r)>0,"Region needs area.");
}
function draw(extra=[]){
  for(const svg of layers){
    svg.replaceChildren();
    for(const {shape,coords:c} of [...rows,...extra]){
      const el=document.createElementNS(svg.namespaceURI,shape);
      const [x,y,w,h]=c;
      const attrs=shape==="rect"?{x,y,width:w,height:h}:shape==="circle"?{cx:x,cy:y,r:w}:{points:c.join(" ")};
      for(const [k,v] of Object.entries(attrs)) el.setAttribute(k,v);
      svg.append(el);
    }
  }
}
function reset(){ points=[]; $("coords").value=""; draw(); }
function render(){
  reset();
  const ordered=scan?[...rows].sort((a,b)=>a.coords[1]-b.coords[1]||a.coords[0]-b.coords[0]):rows;
  const warnings=[];
  const blocks=ordered.map((r,i)=>{
    for(let j=0;j<i;j++) if(geometry.relation(r,ordered[j],scan).warn) warnings.push((j+1)+" and "+(i+1));
    const data=scan?{words:r.altLabel,region:r.coords}:r;
    return [scan?"[[doc.line]]":"[[art.regions]]",...Object.entries(data).map(([k,v])=>k+" = "+JSON.stringify(v))].join("\n");
  });
  if(!scan) $("regions").value=JSON.stringify(rows,null,2);
  saved=$("block").value=[prefix,...blocks].filter(Boolean).join("\n\n");
  $("notice").textContent=warnings.length?"Overlap warning · "+warnings.join(", "):rows.length+" saved";
}
bind("load",()=>{
  const parts=$("block").value.trim().split(scan?/^\[\[doc\.line\]\][ \t]*$/m:/^\[\[art\.regions\]\][ \t]*$/m);
  const head=parts.shift().trim();
  check(!head || head.startsWith(scan?"[[doc]]":"[[art]]"),"Check binding mode.");
  const next=[];
  for(const part of parts){
    const fields=new Map();
    for(const line of part.trim().split("\n")){
      const m=line.match(/^\s*(\w+)\s*=\s*(.+)$/);
      check(m && !fields.has(m[1]),"Expected one assignment per field.");
      fields.set(m[1],JSON.parse(m[2]));
    }
    check(fields.size===(scan?2:4),"Check field names and mode.");
    const row=scan?{shape:"rect",coords:fields.get("region"),altLabel:fields.get("words")}:Object.fromEntries(fields);
    validate(row,next); next.push(row);
  }
  rows=next; prefix=head; render();
});
bind("importRows",()=>{
  check(!scan && $("block").value===saved,"Apply the edited binding first.");
  const next=JSON.parse($("regions").value);
  check(Array.isArray(next),"Paste the regions array only.");
  const checked=[];
  for(const row of next){
    check(row && Object.keys(row).length===4,"Expected four fields per region.");
    validate(row,checked);
    checked.push(row);
  }
  rows=checked;
  render();
});
bind("copyRows",()=>{
  check(!scan && $("block").value===saved,"Apply the edited binding first.");
  $("regions").value=JSON.stringify(rows,null,2);
  $("regions").focus();
  $("regions").select();
});
bind("add",()=>{
  const coords=$("coords").value.split(",").map(s=>s.trim()?Number(s):NaN);
  const row={id:$("rid").value.trim(),shape:$("shape").value,coords,altLabel:$("words").value};
  validate(row,rows); rows.push(row);
  $("rid").value=$("words").value=""; render();
});
bind("undo",()=>{ rows.pop(); render(); });
bind("reset",reset);
bind("select",()=>{ $("block").focus(); $("block").select(); });
$("shape").onchange=()=>{
  reset();
  $("coords").placeholder={rect:"x,y,width,height",circle:"cx,cy,radius",polygon:"x1,y1,x2,y2,…"}[$("shape").value];
};
const drafts=new Map();
$("mode").onchange=()=>{
  $("other").hidden=layers[1].parentNode.hidden=$("mode").value!=="Pair";
  if(scan===($("mode").value==="Scan")) return;
  drafts.set(scan,{rows,prefix,block:$("block").value});
  scan=!scan;
  const draft=drafts.get(scan);
  rows=draft?.rows || []; prefix=draft?.prefix || "";
  $("sheet").hidden=scan;
  $("shape").disabled=$("key").hidden=scan;
  $("shape").value="rect"; $("shape").onchange();
  $("prompt").textContent=scan?"Line words":"Spoken label";
  render();
  if(draft) $("block").value=draft.block;
};
layers.forEach((svg,i)=>{
  const img=svg.previousElementSibling;
  document.querySelectorAll("input[type=file]")[i].onchange=e=>{
    const file=e.target.files[0];
    if(!file) return;
    if(img.src) URL.revokeObjectURL(img.src);
    img.onload=()=>{ img.parentNode.style.aspectRatio=img.naturalWidth+"/"+img.naturalHeight; };
    img.onerror=()=>{ $("notice").textContent="Choose a readable raster image."; };
    img.src=URL.createObjectURL(file);
  };
  svg.onclick=e=>{
    const box=svg.getBoundingClientRect(),shape=$("shape").value;
    if(shape!=="polygon" && points.length>=4) points=[];
    points.push((e.clientX-box.left)/box.width,(e.clientY-box.top)/box.height);
    const [x,y,u,v]=points;
    let c=points;
    if(points.length===4 && shape==="rect") c=[Math.min(x,u),Math.min(y,v),Math.abs(x-u),Math.abs(y-v)];
    if(points.length===4 && shape==="circle") c=[x,y,Math.hypot(u-x,v-y)];
    $("coords").value=c.map(n=>+n.toFixed(6)).join(", ");
    if(points.length>=4) draw([{shape,coords:c}]);
  };
});
