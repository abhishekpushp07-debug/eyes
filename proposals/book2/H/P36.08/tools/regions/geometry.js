"use strict";
const geometry = (() => {
  const {min,max,abs,sqrt,hypot,asin}=Math;
  function edges({shape,coords:c}) {
    const [x,y,w,h]=c;
    if (shape==="circle") {
      const unit=v=>max(-1,min(1,(v-y)/w));
      const root=t=>sqrt(1-t*t);
      const segment=t=>w*w*(asin(t)+t*root(t))/2;
      return [-1,1].map(side=>({
        cx:x,cy:y,r:w,low:y-w,high:y+w,dir:-side,
        at:v=>x+side*w*root(unit(v)),
        area:(a,b,o)=>(x-o)*(b-a)+side*(segment(unit(b))-segment(unit(a)))
      }));
    }
    const p=shape==="rect"?[x,y,x+w,y,x+w,y+h,x,y+h]:c;
    const result=[];
    for (let i=0;i<p.length;i+=2) {
      const u=p[i],v=p[i+1],end=p[(i+3)%p.length];
      const dx=p[(i+2)%p.length]-u, dy=end-v;
      if (!dy) continue;
      result.push({
        u,v,dx,dy,low:min(v,end),high:max(v,end),dir:Math.sign(dy),
        at:t=>u+dx*((t-v)/dy),
        area:(a,b,o)=>((u-o)+dx*(((a+b)/2-v)/dy))*(b-a)
      });
    }
    return result;
  }

  function split(a,b,levels) {
    const lo=max(a.low,b.low),hi=min(a.high,b.high);
    if (lo>=hi) return;
    if (!a.r && !b.r) {
      const start=a.at(lo)-b.at(lo),end=a.at(hi)-b.at(hi);
      if (start*end<0) levels.add(lo+(hi-lo)*(start/(start-end)));
    } else if (a.r && b.r) {
      const dx=b.cx-a.cx,dy=b.cy-a.cy,d=hypot(dx,dy);
      if (!d || d>a.r+b.r || d<abs(a.r-b.r)) return;
      const along=(a.r*a.r-b.r*b.r+d*d)/(2*d);
      const mid=a.cy+along*dy/d,spread=sqrt(max(0,a.r*a.r-along*along))*dx/d;
      levels.add(mid-spread).add(mid+spread);
    } else {
      if (a.r) [a,b]=[b,a];
      const x=b.cx-a.u,y=b.cy-a.v,length=hypot(a.dx,a.dy);
      const along=(x*a.dx+y*a.dy)/length,distance=(x*a.dy-y*a.dx)/length;
      const offset=sqrt(b.r*b.r-distance*distance);
      for (const t of [along-offset,along+offset]) {
        if (t>=0 && t<=length) levels.add(a.v+a.dy*(t/length));
      }
    }
  }

  function spans(lines,y) {
    const active=lines.filter(e=>e.low<=y && y<e.high).sort((a,b)=>a.at(y)-b.at(y));
    let winding=0,left;
    const result=[];
    for (const edge of active) {
      if (!winding) left=edge;
      winding+=edge.dir;
      if (!winding) result.push([left,edge]);
    }
    return result;
  }

  // Between successive crossings, the limiting edges of each strip are fixed.
  function measure(first,second=first) {
    const all=first===second ? first : first.concat(second);
    const levels=new Set();
    all.forEach((edge,i)=>{
      levels.add(edge.low).add(edge.high);
      for (let j=0;j<i;j++) split(edge,all[j],levels);
    });
    const cuts=[...levels].sort((a,b)=>a-b);
    let sum=0;
    for (let i=1;i<cuts.length;i++) {
      const a=cuts[i-1],b=cuts[i],y=(a+b)/2;
      const other=spans(second,y);
      for (const [l,r] of spans(first,y)) for (const [u,v] of other) {
        const left=l.at(y)>u.at(y)?l:u,right=r.at(y)<v.at(y)?r:v;
        const origin=left.at(y);
        if (origin<right.at(y)) sum+=right.area(a,b,origin)-left.area(a,b,origin);
      }
    }
    return sum;
  }

  function relation(a,b,scan=false) {
    const first=edges(a),second=edges(b);
    const area=measure(first),smaller=min(area,measure(second)),common=measure(first,second);
    if (!(smaller>0)) throw Error("Region needs area.");
    const warn=scan ? common/smaller>.2+1e-12 : 2*common-smaller>smaller*1e-12;
    return {area,fraction:common/smaller,warn};
  }

  function contains(region,x,y) {
    return spans(edges(region),y).some(([l,r])=>l.at(y)<x && x<r.at(y));
  }
  return {relation,contains,area:r=>measure(edges(r))};
})();
if (typeof module!=="undefined") module.exports=geometry;
