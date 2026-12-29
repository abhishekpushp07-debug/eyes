"use strict";
const test=require("node:test");
const assert=require("node:assert/strict");
const geometry=require("../../../../P36.08/tools/regions/geometry.js");
const vectors=require("../../../fixtures/vectors.json");
assert.equal(vectors.length,40);
vectors.forEach((row,i)=>test("vector "+(i+1),()=>{
  const [width,height,...values]=row;
  function next() {
    const coords=values.splice(1,values[0]);
    const n=values.shift();
    return {coords,shape:n===3?"circle":n===4?"rect":"polygon"};
  }
  const a=next(),b=next();
  assert.equal(values.length,7);
  const [x,y,u,v,area,fraction,reject]=values;
  const actual=geometry.relation(a,b);
  assert.ok(Math.abs(actual.area-area)<1e-10*area);
  assert.ok(Math.abs(actual.fraction-fraction)<1e-11);
  assert.equal(actual.warn,Boolean(reject));
  assert.equal(geometry.relation(b,a).warn,actual.warn);
  assert.ok(geometry.contains(a,x*width/width,y*height/height));
  assert.ok(!geometry.contains(a,u,v));
}));
