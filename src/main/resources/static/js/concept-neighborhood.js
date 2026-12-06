(() => {
  "use strict";
  const section = document.querySelector("#concept-neighborhood");
  if (!section) return;
  const M = window.CurriculaNeighborhood;
  const canvas = section.querySelector(".neighborhood-canvas");
  const svg = canvas.querySelector("svg"), buttons = canvas.querySelector(".neighborhood-nodes");
  const status = section.querySelector(".neighborhood-status");
  const inspector = section.querySelector(".neighborhood-inspector");
  const more = section.querySelector("[data-more]"), next = section.querySelector("[data-next]");
  const previous = section.querySelector("[data-previous]");
  const root = section.dataset.iri, ns = "http://www.w3.org/2000/svg";
  let selected = root, view, offset=0, budget=0, max=0, pending=false, expanded=false;
  const pageHistory=[];
  const mode = section.querySelector("[data-perspective]");
  const dialog = document.getElementById("neighborhood-dialog");
  const frame = section.querySelector(".neighborhood-frame");
  let opener = null, started = false;
  const placeholder = document.createElement("div");
  document.querySelectorAll("[data-open-neighborhood]").forEach(link => link.addEventListener("click", event => {
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey || !dialog?.showModal) return;
    event.preventDefault();
    opener = link;
    placeholder.style.height = frame.getBoundingClientRect().height + "px";
    frame.before(placeholder);
    dialog.querySelector("[data-expanded-graph]").append(frame);
    dialog.showModal();
    if (view) renderLayout();
    else {
      status.textContent = "Loading relationships…";
      init();
    }
  }));
  dialog?.addEventListener("close", () => {
    placeholder.replaceWith(frame);
    if (view) renderLayout();
    opener?.focus({preventScroll:true});
  });
  mode.addEventListener("change", () => {
    offset = 0;
    pageHistory.length = 0;
    selected = root;
    refresh();
  });
  const model = new M.Neighborhood(root, async (iri,kind,timeout) => {
    const controller = new AbortController();
    const timer = setTimeout(()=>controller.abort(),timeout);
    try {
      const response = await fetch(M.graphUrl(iri,{kind}),{
        signal:controller.signal,headers:{Accept:"application/json"}
      });
      if (!response.ok) throw Error("Graph unavailable");
      return await response.json();
    } finally {clearTimeout(timer);}
  });
  const element = (tag,text,cls) => {
    const e=document.createElement(tag); if (text) e.textContent=text; if (cls) e.className=cls; return e;
  };
  const S = (tag,attrs={}) => {
    const e=document.createElementNS(ns,tag);
    for(const [k,v] of Object.entries(attrs)) e.setAttribute(k,String(v));
    return e;
  };
  const label = iri => model.details.get(iri)?.label || iri;
  const relationLabel = e => M.predicateLabel(e.predicate);
  function marker(id,color) {
    const m=S("marker",{id,markerWidth:7,markerHeight:7,refX:6,refY:3.5,orient:"auto",markerUnits:"userSpaceOnUse"});
    m.append(S("path",{d:"M0 0 L7 3.5 L0 7 z",fill:color})); return m;
  }
  function renderInspector() {
    inspector.replaceChildren();
    const top=element("div",null,"neighborhood-selection");
    top.append(element("strong",label(selected)));
    const discoveryLayer=view.nodes.find(n=>n.iri===selected)?.layer;
    if(discoveryLayer>1)top.append(element("span","Contextual concept","neighborhood-context"));
    if(selected!==root){
      const link=element("a","Open concept →");link.href=M.conceptUrl(selected);top.append(link);
    } else top.append(element("span","Current article","neighborhood-context"));
    const detail=model.details.get(selected);
    if(detail?.slug && detail.label){
      const collect=element("button","+ Collect","planner-collect");
      collect.type="button";collect.dataset.collectIri=detail.iri;
      collect.dataset.collectLabel=detail.label;collect.dataset.collectSlug=detail.slug;
      top.append(collect);
    }
    inspector.append(top);
    window.PlannerCollection?.update();
    const relevant=view.edges.filter(e=>M.adjacent(e,selected) &&
      (selected !== root || mode.value === "all" || M.perspective(e,selected) === mode.value));
    if(!relevant.length){inspector.append(element("p","No displayed relationships."));return;}
    const list=element("ul",null,"neighborhood-relations");
    for(const e of relevant){
      const other=M.adjacent(e,selected), li=element("li");
      const pred=element("span",M.relativeLabel(e,selected),"neighborhood-predicate");
      pred.title=e.predicate;
      const link=element("a",label(other));link.href=M.conceptUrl(other);
      const layer=element("span",M.layerLabel(e),"neighborhood-layer");
      li.append(pred,link,layer);
      if(e.records.length>1){
        const details=element("details",null,"neighborhood-records");
        details.append(element("summary",e.records.length+" recorded statements"));
        const items=element("ul");
        for(const record of e.records){
          const line=element("li",label(record.subject)+" → "+relationLabel(record)+" → "+label(record.object)+" · "+record.graph);
          line.title=record.predicate+" · "+(record.graphIri||record.graph);
          items.append(line);
        }
        details.append(items);li.append(details);
      }
      list.append(li);
    }
    const details=element("details",null,"neighborhood-inspector-details");
    details.open=relevant.length<=3;
    details.append(element("summary",relevant.length+" recorded relationship"+(relevant.length===1?"":"s")),list);
    inspector.append(details);
  }
  function renderLayout(restoreFocus=false) {
    if(!view) return;
    if (view.nodes.length < 2) {
      buttons.replaceChildren();
      svg.replaceChildren();
      canvas.hidden = true;
      return;
    }
    canvas.hidden = false;
    const w=Math.floor(canvas.clientWidth);
    if(w<160)return;
    const cols=w<450?2:w<670?3:4, gap=16, padding=16;
    const nodeW=Math.min(170,Math.floor((w-padding*2-gap*(cols-1))/cols));
    const rowGap=36, pos=new Map(), layers=new Map();
    const ctx=document.createElement("canvas").getContext("2d");
    ctx.font="600 "+(w<450?12:13)+"px system-ui";
    const textHeight=iri=>{
      const text=label(iri),available=nodeW-18;
      let lines=1,line="";
      for(const word of text.split(/\s+/)){
        const part=line?line+" "+word:word;
        if(ctx.measureText(part).width<=available){line=part;continue;}
        if(line)lines++;
        line=word;
        while(ctx.measureText(line).width>available && line.length>1){
          let end=1;
          while(end<line.length&&ctx.measureText(line.slice(0,end+1)).width<=available)end++;
          line=line.slice(end);lines++;
        }
      }
      return Math.max(48,Math.min(126,Math.ceil(lines*17+14)));
    };
    for(const n of view.nodes){if(!layers.has(n.layer))layers.set(n.layer,[]);layers.get(n.layer).push(n);}
    let y=18;
    for(const [layer,nodes] of layers){
      for(let i=0;i<nodes.length;i+=cols){
        const row=nodes.slice(i,i+cols), rowW=row.length*nodeW+(row.length-1)*gap, x=(w-rowW)/2;
        const nodeH=Math.max(...row.map(n=>textHeight(n.iri)));
        for(let j=0;j<row.length;j++)pos.set(row[j].iri,{x:x+j*(nodeW+gap),y,w:nodeW,h:nodeH,layer});
        y+=nodeH+rowGap;
      }
    }
    const height=y-rowGap+18;
    canvas.style.height=height+"px";svg.setAttribute("viewBox","0 0 "+w+" "+height);
    svg.replaceChildren();buttons.replaceChildren();
    const defs=S("defs");
    defs.append(marker("nb-arrow","#8caa96"),marker("nb-arrow-active","#315c47"),marker("nb-arrow-inferred","#778781"));
    svg.append(defs);
    const occupied=[...pos.values()], labels=[];
    function endpoint(a,b){
      const ax=a.x+a.w/2,ay=a.y+a.h/2,bx=b.x+b.w/2,by=b.y+b.h/2;
      const dx=bx-ax,dy=by-ay,t=Math.min((a.w/2+3)/(Math.abs(dx)||.001),(a.h/2+3)/(Math.abs(dy)||.001));
      return [ax+dx*t,ay+dy*t];
    }
    // Avoid routing a line through an unrelated node. Test the straight segment,
    // then choose the shortest unobstructed route along the row/side gutters.
    function hits(p,q,r){
      const dx=q[0]-p[0],dy=q[1]-p[1];
      let lo=0,hi=1;
      for(const [v,d,min,max] of [[p[0],dx,r.x-3,r.x+r.w+3],[p[1],dy,r.y-3,r.y+r.h+3]]){
        if(!d){if(v<min||v>max)return false;continue;}
        const a=(min-v)/d,b=(max-v)/d;lo=Math.max(lo,Math.min(a,b));hi=Math.min(hi,Math.max(a,b));
        if(lo>hi)return false;
      }
      return true;
    }
    function route(a,b){
      const obstacles=occupied.filter(r=>r!==a&&r!==b);
      const clear=points=>points.slice(1).every((p,i)=>!obstacles.some(r=>hits(points[i],p,r)));
      const direct=[endpoint(a,b),endpoint(b,a)];
      if(clear(direct))return direct;
      const up=b.y<a.y, same=b.y===a.y;
      const start=[a.x+a.w/2,up||same?a.y-3:a.y+a.h+3];
      const end=[b.x+b.w/2,up?b.y+b.h+3:b.y-3];
      const ay=start[1]+(up||same?-12:12),by=end[1]+(up?12:-12);
      const lanes=[6,w-6,...occupied.flatMap(r=>[r.x-8,r.x+r.w+8,r.x-5,r.x+r.w+5])].filter(x=>x>=4&&x<=w-4);
      const paths=lanes.map(x=>[start,[start[0],ay],[x,ay],[x,by],[end[0],by],end]).filter(clear);
      const length=pts=>pts.slice(1).reduce((s,p,i)=>s+Math.hypot(p[0]-pts[i][0],p[1]-pts[i][1]),0);
      return paths.sort((x,y)=>length(x)-length(y))[0] || direct;
    }
    const active=e=>e.subject===selected||e.object===selected;
    const ordered=[...view.drawn].sort((a,b)=>Number(active(a))-Number(active(b)));
    for(const e of ordered){
      const a=pos.get(e.subject),b=pos.get(e.object);
      if(!a||!b)continue;
      const points=route(a,b),related=active(e),inferred=e.graph==="inferred";
      const path=S("path",{d:points.map((p,i)=>(i?"L ":"M ")+p.join(" ")).join(" "),
        class:"neighborhood-edge"+(related?" is-active":"")+(inferred?" is-inferred":""),
        "marker-end":"url(#nb-arrow"+(related?"-active":inferred?"-inferred":"")+")"});
      const title=S("title");title.textContent=label(e.subject)+" → "+relationLabel(e)+" → "+label(e.object)+" ("+e.graph+")";
      path.append(title);svg.append(path);
      if(related){
        let longest=0;
        for(let i=1;i<points.length;i++){
          const a=points[i-1],b=points[i],len=Math.hypot(a[0]-b[0],a[1]-b[1]);
          if(len>longest){longest=len;labels.push({e,x:(a[0]+b[0])/2,y:(a[1]+b[1])/2,len});}
        }
      }
    }
    const intersects=(a,b)=>a.x<b.x+b.w+3&&a.x+a.w+3>b.x&&a.y<b.y+b.h+3&&a.y+a.h+3>b.y;
    const labelled=new Set();
    ctx.font="11px system-ui";
    for(const {e,x,y} of labels.sort((a,b)=>b.len-a.len).slice(0,16)){
      if(labelled.has(e))continue;
      const text=relationLabel(e),lw=Math.ceil(ctx.measureText(text).width+14),lh=18;
      if(lw>118)continue;
      const candidates=[{x:x-lw/2,y:y-lh/2,w:lw,h:lh},{x:x-lw/2,y:y-24,w:lw,h:lh},{x:x-lw/2,y:y+8,w:lw,h:lh}];
      const rect=candidates.find(r=>r.x>=4&&r.y>=4&&r.x+r.w<w-4&&r.y+r.h<height-4&&!occupied.some(p=>intersects(p,r)));
      if(!rect)continue;
      occupied.push(rect);labelled.add(e);
      const g=S("g",{class:"neighborhood-edge-label"});
      g.append(S("rect",{x:rect.x,y:rect.y,width:rect.w,height:rect.h,rx:4}));
      const t=S("text",{x:rect.x+rect.w/2,y:rect.y+12.5,"text-anchor":"middle"});t.textContent=text;
      g.append(t);svg.append(g);
    }
    const neighbours=new Set(view.edges.filter(e=>active(e)).map(e=>M.adjacent(e,selected)));
    for(const node of view.nodes){
      const p=pos.get(node.iri),button=element("button",null,"neighborhood-node");
      button.type="button";button.dataset.iri=node.iri;
      button.title=label(node.iri);button.dataset.layer=node.layer;
      button.setAttribute("aria-label",label(node.iri)+(node.iri===root?", current article":node.layer>1?", contextual concept, discovery layer "+node.layer:""));
      button.setAttribute("aria-pressed",String(node.iri===selected));
      if(node.iri===root)button.classList.add("is-root");
      else if(node.layer>1)button.classList.add("is-context");
      if(node.iri===selected)button.classList.add("is-selected");
      else if(neighbours.has(node.iri))button.classList.add("is-neighbor");
      button.append(element("span",label(node.iri)));
      Object.assign(button.style,{left:p.x+"px",top:p.y+"px",width:p.w+"px",height:p.h+"px"});
      button.addEventListener("click",()=>{selected=node.iri;renderLayout(true);renderInspector();});
      buttons.append(button);
      if(restoreFocus&&node.iri===selected)button.focus({preventScroll:true});
    }
  }
  function updateStatus(){
    const directOmitted=Math.max(0,view.directCount-view.directShown);
    const notes=[view.nodes.length+" concepts · "+view.drawn.length+" visible connections"];
    if(directOmitted)notes.push(view.directShown+" of "+view.directCount+" discovered direct neighbours");
    if(view.omittedLines)notes.push(view.omittedLines+" additional relationships in selection details");
    if(view.truncated)notes.push("API result truncated; some neighbours were not returned");
    if(view.limited)notes.push("Query budget reached");
    if(view.failed)notes.push("Some neighbourhood queries were unavailable");
    if(view.deferred&&!view.moreDirect)notes.push("Local view is selective; use the full explorer for more");
    status.textContent=notes.join(". ")+".";
    max=M.budgets(canvas.clientWidth,view.directCount,model.edges().filter(e=>M.adjacent(e,root)).length).max;
    more.hidden=offset>0 || budget>=max || !view.deferred || (view.limited && !view.moreDirect && view.nodes.length<budget);
    next.hidden=!view.moreDirect;previous.hidden=offset===0;
    more.disabled=next.disabled=previous.disabled=pending;
  }
  async function refresh(deadline=Date.now()+M.MAX_RUN_MS){
    if(pending)return;
    pending=true;more.disabled=next.disabled=previous.disabled=true;
    status.textContent="Selecting local neighbourhood…";canvas.setAttribute("aria-busy","true");
    try{
      let perspective;
      do {
        perspective = mode.value;
        view=await model.select({budget,offset,expanded,mode:perspective,deadline});
      } while (perspective !== mode.value);
      if(!view.nodes.some(n=>n.iri===selected))selected=root;
      if(view.nodes.length<2 && mode.value==="all"){canvas.hidden=true;inspector.hidden=true;status.textContent="No recorded local relationships.";return;}
      renderLayout();renderInspector();
    }finally{
      pending=false;canvas.removeAttribute("aria-busy");
      if(view)updateStatus();
    }
  }
  more.addEventListener("click",async()=>{expanded=true;budget=Math.min(max,budget+3);await refresh();});
  next.addEventListener("click",async()=>{pageHistory.push(offset);offset+=view.directShown;selected=root;await refresh();});
  previous.addEventListener("click",async()=>{offset=pageHistory.pop()??0;selected=root;await refresh();});
  async function init(){
    if (started) return;
    started = true;
    try{
      const deadline=Date.now()+M.MAX_RUN_MS;
      const rootResult=await model.prepare(deadline);
      if(!rootResult){section.hidden=false;canvas.hidden=true;inspector.hidden=true;status.textContent="Relationships are temporarily unavailable.";return;}
      const direct=model.direct(root);
      if(!direct.size){
        section.hidden=false;canvas.hidden=true;inspector.hidden=true;
        status.textContent = "No recorded relationships are available in this graph.";
        if(model.rootTruncated){
          section.hidden=false;canvas.hidden=true;inspector.hidden=true;
          status.textContent="The bounded query did not return any canonical neighbours. The result was truncated.";
        }
        return;
      }
      section.hidden=false;
      const limits=M.budgets(canvas.clientWidth,direct.size,model.edges().filter(e=>M.adjacent(e,root)).length);
      budget=limits.initial;max=limits.max;
      await refresh(deadline);
      let lastWidth=canvas.clientWidth;
      if("ResizeObserver" in window)new ResizeObserver(()=>{
        const width=canvas.clientWidth;
        if(!width||Math.abs(width-lastWidth)<2)return;
        lastWidth=width;
        const limits=M.budgets(width,view.directCount,model.edges().filter(e=>M.adjacent(e,root)).length);
        const adjusted=expanded?Math.min(budget,limits.max):limits.initial;
        if(!pending && !dialog?.open && offset===0 && adjusted>budget){
          budget=adjusted;refresh();
        }else renderLayout();
      }).observe(canvas);
    }catch{section.hidden=false;canvas.hidden=true;inspector.hidden=true;status.textContent="Relationships are temporarily unavailable.";}
  }
  if("IntersectionObserver" in window){
    const observer=new IntersectionObserver(entries=>{
      if(entries.some(e=>e.isIntersecting)){observer.disconnect();init();}
    },{rootMargin:"500px"});
    observer.observe(section.closest("#overview") || section.closest("article"));
  }else init();
})();
