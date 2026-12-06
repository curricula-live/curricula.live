(() => {
  for (const input of document.querySelectorAll('input[type=search][name=q]')) {
    if (!input.form || input.dataset.autocompleteReady) continue;
    input.dataset.autocompleteReady='true';
    const host = input.closest('.legacy-search-wrapper') || input.parentElement;
    const list = document.createElement('div');
    list.className = 'catalog-suggestions';
    list.id = 'suggest-' + input.id; list.setAttribute('role','listbox'); list.hidden = true;
    host.append(list); host.classList.add('catalog-suggestion-host');
    input.setAttribute('role','combobox'); input.setAttribute('aria-autocomplete','list');
    input.setAttribute('aria-controls',list.id); input.setAttribute('aria-expanded','false');
    let timer, request, active = -1, typed = input.value;
    const cache = new Map();
    const close = () => { list.hidden=true; input.setAttribute('aria-expanded','false'); input.removeAttribute('aria-activedescendant'); active=-1; };
    const links = () => [...list.querySelectorAll('a')];
    const select = (i, fill=false) => { const items=links(); if(!items.length)return; active=(i+items.length)%items.length;
      items.forEach((a,j)=>a.setAttribute('aria-selected',String(j===active))); input.setAttribute('aria-activedescendant',items[active].id); if(fill)input.value=items[active].textContent; };
    input.addEventListener('input', () => {
      clearTimeout(timer); request?.abort(); close(); list.replaceChildren();
      typed=input.value; const q=typed.trim(); if(q.length<2)return;
      const controller=new AbortController(); request=controller;
      timer=setTimeout(async()=>{
        try {
          let rows=cache.get(q.toLowerCase());
          if(!rows){const response=await fetch('/planner/catalog?q='+encodeURIComponent(q),{signal:controller.signal});
            if(!response.ok)return; rows=await response.json(); if(cache.size>=30)cache.delete(cache.keys().next().value);cache.set(q.toLowerCase(),rows);}
          if(controller.signal.aborted || document.activeElement!==input)return;
          for(const [i,c] of rows.slice(0,7).entries()){
            const a=document.createElement('a'); a.id=list.id+'-'+i; a.setAttribute('role','option'); a.setAttribute('aria-selected','false');
            a.href='/concepts/by-iri?iri='+encodeURIComponent(c.iri); a.textContent=c.label;
            a.addEventListener('pointermove',()=>select(i)); list.append(a);
          }
          if(list.children.length){list.hidden=false; input.setAttribute('aria-expanded','true');}
        }catch{}
      },240);
    });
    input.addEventListener('keydown',e=>{
      if(e.key==='Escape'&&!list.hidden){e.preventDefault();if(active>=0)input.value=typed;request?.abort();clearTimeout(timer);close();return;}
      if(list.hidden)return;
      if(e.key==='ArrowDown'||e.key==='ArrowUp'){e.preventDefault();select(active<0?(e.key==='ArrowDown'?0:links().length-1):active+(e.key==='ArrowDown'?1:-1),true);}
      if(e.key==='Enter'&&active>=0){e.preventDefault();location.assign(links()[active].href);}
    });
    input.addEventListener('blur',()=>{request?.abort();clearTimeout(timer);setTimeout(()=>{if(document.activeElement!==input)close();},180);});
    input.form.addEventListener('submit',close);
  }
})();