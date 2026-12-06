(() => {
  'use strict';
  const key='curricula.planner.collection.v1';
  const read=()=>{try{const a=JSON.parse(localStorage.getItem(key)||'[]');return Array.isArray(a)?a.filter(x=>x&&typeof x.iri==='string'&&typeof x.label==='string'&&typeof x.slug==='string'):[];}catch{return [];}};
  function write(a){try{localStorage.setItem(key,JSON.stringify(a));window.dispatchEvent(new Event('planner-collection-change'));return true;}catch{return false;}}
  function add(c){const a=read();if(a.some(x=>x.iri===c.iri))return true;if(a.length>=500)return false;return write([...a,c]);}
  function remove(iri){return write(read().filter(x=>x.iri!==iri));}
  function update(){const a=read();document.querySelectorAll('[data-collection-count]').forEach(x=>x.textContent=a.length);document.querySelectorAll('[data-collect-iri]').forEach(b=>{const selected=a.some(x=>x.iri===b.dataset.collectIri);b.setAttribute('aria-pressed',String(selected));b.innerHTML='<svg viewBox="0 0 16 18" aria-hidden="true"><path d="M3 2h10v14l-5-3-5 3z"/></svg><span>'+ (selected?'Collected':'Collect') +'</span>';});}
  window.PlannerCollection={read,add,remove,update,clear:()=>write([])};
  document.addEventListener('click',e=>{const b=e.target.closest('[data-collect-iri]');if(!b)return;e.preventDefault();const c={iri:b.dataset.collectIri,label:b.dataset.collectLabel,slug:b.dataset.collectSlug};if(!(read().some(item=>item.iri===c.iri)?remove(c.iri):add(c))){b.textContent='Collection unavailable or full';return;}update();});
  document.addEventListener('htmx:afterSwap',update);window.addEventListener('storage',update);window.addEventListener('planner-collection-change',update);update();
})();
