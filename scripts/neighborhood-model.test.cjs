const test = require("node:test");
const assert = require("node:assert/strict");
const M = require("../src/main/resources/static/js/neighborhood-model.js");
const SKOS="http://www.w3.org/2004/02/skos/core#";
const VOC="https://curricula.live/id/formal-sciences/vocab/";
const e=(subject,object,predicate=VOC+"uses",kind="scientific",graph="asserted")=>({subject,object,predicate,kind,graph,graphIri:"urn:"+graph});
const n=iri=>({iri,label:iri});
function fixture(edges, {external=[],limit=200}={}) {
  const calls=[];
  const excluded=new Set(external);
  const model=new M.Neighborhood("root",async(root,kind,timeout)=>{
    assert.ok(timeout>0 && timeout<=4500);
    calls.push([root,kind]);
    const all=edges.filter(x=>M.adjacent(x,root) && (kind==="all"||x.kind===kind));
    const visible=all.slice(0,limit);
    const nodes=[...new Set([root,...visible.flatMap(x=>[x.subject,x.object])])];
    return {root,edges:visible,nodeDetails:nodes.filter(x=>!excluded.has(x)).map(n),truncated:all.length>limit};
  });
  return {model,calls};
}
async function run(f,budget,offset=0){
  await f.model.prepare(Date.now()+8000);
  return f.model.select({budget,offset,deadline:Date.now()+8000});
}
test("a sparse cyclic chain expands beyond two hops, preserving direction and not duplicating nodes",async()=>{
  const f=fixture([e("a","root"),e("a","b"),e("c","b"),e("c","d"),e("d","e"),e("e","c")]);
  const v=await run(f,8);
  assert.equal(v.nodes.length,6);
  assert.ok(v.nodes.some(x=>x.layer>=4));
  assert.equal(new Set(v.nodes.map(x=>x.iri)).size,v.nodes.length);
  assert.ok(v.edges.some(x=>x.subject==="a"&&x.object==="root"));
  assert.ok(v.edges.some(x=>x.subject==="e"&&x.object==="c"));
  assert.equal(new Set(f.calls.map(x=>x.join(":"))).size,f.calls.length);
});
test("known inverse and symmetric records collapse visually, but retain real assertions",()=>{
  const a=e("root","a",SKOS+"broader","taxonomy");
  const inverse=e("a","root",SKOS+"narrower","taxonomy","inferred");
  const b=e("root","a",SKOS+"related","association");
  const c=e("a","root",SKOS+"related","association");
  const one=e("root","a"),two=e("a","root");
  const d=M.deduplicate([a,inverse,b,c,one,two,one]);
  assert.equal(d.length,4);
  const broader=d.find(x=>x.predicate===SKOS+"broader");
  assert.equal(broader.graph,"asserted");assert.equal(broader.subject,"root");assert.equal(broader.records.length,2);
  assert.equal(d.find(x=>x.predicate===SKOS+"related").records.length,2);
  assert.equal(d.filter(x=>x.predicate===VOC+"uses").length,2);
});
test("moderate breadth prioritizes direct nodes and includes cross-links without fabricating edges",async()=>{
  const f=fixture([e("root","a"),e("root","b"),e("c","root"),e("a","d"),e("b","e"),e("b","a"),e("c","f")]);
  const v=await run(f,7);
  assert.equal(v.directCount,3);
  assert.equal(v.nodes.filter(x=>x.layer===1).length,3);
  assert.equal(v.nodes.length,7);
  assert.ok(v.edges.some(x=>x.subject==="b"&&x.object==="a"));
  assert.ok(v.nodes.every(x=>x.layer===0||v.edges.some(y=>M.adjacent(y,x.iri)===x.parent)));
});
test("dense roots favour scientific direct neighbours and expose non-overlapping pages",async()=>{
  const edges=Array.from({length:26},(_,i)=>e("root","generic"+i,SKOS+"related","association"));
  edges.push(e("specific","root"),e("root","precise"),e("root","external",SKOS+"exactMatch","mapping"));
  const f=fixture(edges,{external:["external"]});
  const first=await run(f,7);
  assert.equal(first.directCount,28);
  assert.equal(first.nodes.length,7);
  assert.ok(first.nodes.every(x=>x.layer<=1));
  assert.ok(first.nodes.some(x=>x.iri==="specific"));
  assert.ok(first.nodes.some(x=>x.iri==="precise"));
  assert.equal(first.moreDirect,true);
  assert.ok(!first.nodes.some(x=>x.iri==="external"));
  const second=await f.model.select({budget:7,offset:first.directShown});
  assert.equal(second.nodes.filter(x=>x.layer===1&&first.nodes.some(y=>y.iri===x.iri)).length,0);
  assert.ok(f.calls.length<=M.MAX_REQUESTS);
});
test("low-degree scientific branches outrank hub associations",async()=>{
  const edges=[e("root","hub",SKOS+"broader","taxonomy"),e("root","special"),e("special","specific-leaf")];
  for(let i=0;i<60;i++)edges.push(e("hub","generic"+i,SKOS+"related","association"));
  const f=fixture(edges);const v=await run(f,6);
  assert.ok(v.nodes.some(x=>x.iri==="specific-leaf"));
  assert.ok(v.nodes.filter(x=>x.parent==="hub").length<=1);
  assert.ok(v.nodes.length<=6);
});
test("root truncation triggers bounded category discovery and remains disclosed",async()=>{
  const f=fixture([...Array.from({length:9},(_,i)=>e("root","topic"+i,SKOS+"related","association")),e("root","specific")],{limit:5});
  const v=await run(f,5);
  assert.ok(v.truncated);
  assert.ok(v.nodes.some(x=>x.iri==="specific"));
  assert.ok(f.calls.some(([r,k])=>r==="root"&&k==="scientific"));
  assert.ok(f.calls.length<=M.MAX_REQUESTS);
});
test("hard query limits, visible bounds and cache remain enforced on deep graphs",async()=>{
  const edges=[];let last="root";
  for(let i=0;i<80;i++){edges.push(e(last,"n"+i));last="n"+i;}
  const f=fixture(edges);
  const v=await run(f,1000);
  assert.ok(v.nodes.length<=M.MAX_VISIBLE);
  assert.ok(v.drawn.length<=M.MAX_DRAWN);
  assert.ok(v.limited);
  const count=f.calls.length;await f.model.select({budget:15});
  assert.equal(f.calls.length,count);assert.equal(count,M.MAX_REQUESTS);
});
test("no canonical neighbours hides external-only or empty graphs",async()=>{
  const f=fixture([e("root","external",SKOS+"exactMatch","mapping")],{external:["external"]});
  const v=await run(f,7);assert.equal(v.nodes.length,1);assert.equal(v.directCount,0);
  const empty=await run(fixture([]),7);assert.equal(empty.nodes.length,1);
});
test("viewport and density change display budgets",()=>{
  assert.ok(M.budgets(330,7,9).initial<M.budgets(780,7,9).initial);
  assert.ok(M.budgets(780,40,120).initial<M.budgets(780,7,9).initial);
});
