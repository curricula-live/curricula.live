(() => {
  const article=document.querySelector('.article-container article');
  const nav=article?.querySelector('.article-nav'); if(!nav)return;
  const compact=article.querySelector('#concept-neighborhood');
  const sections=[...article.children].filter(e=>e.matches('section.article-section')&&e!==compact);
  const legacyView=new URLSearchParams(location.search).get('view');
  const groups=new Map();
  const names=new Map([['learning-resources','Exercises'],['connections','Connections'],['concept-full-graph','Graph'],['formal-knowledge','Formal evidence'],['educational-perspectives','Education'],['article-cross-references','Cross-references'],['recommended-learning-context','Learning context'],['related-concepts','Nearby concepts']]);
  const slug=s=>s.toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,'');
  for(const section of sections){
    const title=section.querySelector('h2')?.textContent.trim();
    const name=names.get(section.id)||section.dataset.tabLabel||title;
    if(!name)continue;
    const label=name==='Classification and related concepts'||name==='Derived taxonomy'?'Connections':name;
    const key=slug(label); if(!groups.has(key))groups.set(key,{label,sections:[]});
    groups.get(key).sections.push(section);
  }
  if(!groups.size)return;
  const overview=document.createElement('section');overview.className='concept-tab-panel';overview.id='overview';
  const map = article.querySelector('.statement-map');
  if (map) overview.append(map);
  if(compact)overview.append(compact);
  const panels=new Map([['overview',overview]]);
  const navlinks=new Map();
  nav.replaceChildren();
  function makeLink(key,label){
    const a=document.createElement('a');a.href='#'+key;a.textContent=label;nav.append(a);navlinks.set(key,a);
  }
  makeLink('overview','Overview');
  const ordered=[...groups].sort(([a],[b])=>{const rank=k=>k==='graph'?1:k==='connections'?2:k==='exercises'?3:4;return rank(a)-rank(b);});
  for(const [key,group] of ordered){
    const panel=document.createElement('section');panel.className='concept-tab-panel';panel.id=key;panel.hidden=true;
    // Keep fragment targets stable for the resource and formal HTMX routes.
    if(group.sections.some(s=>s.id===key))panel.id='view-'+key;
    for(const s of group.sections)panel.append(s);
    panels.set(key,panel);makeLink(key,group.label);

  }
  nav.after(overview,...[...panels.values()].slice(1));
  // Historical section URLs are still resolvable after splitting definitions by scope.
  const aliases = new Map([
    ['observations-and-properties', 'observations'],
    ['derived-propositions', 'conditional-propositions'],
    ['definitions-and-mathematical-characterisation',
      ['descriptive-definitions', 'equivalent-characterizations', 'necessary-conditions'].find(k => panels.has(k))]
  ]);
  // Keep the original fragment links, keyboard order and desktop navigation.
  // Collapse only additional destinations, never the active article or its map.
  const compactWidth = window.matchMedia('(max-width: 640px)');
  const more = document.createElement('button');
  const extra = document.createElement('div');
  function expand(open) {
    more.setAttribute('aria-expanded', String(open));
  }
  if (nav.hasAttribute('data-compact-views') && navlinks.size > 3) {
    extra.className = 'additional-views';
    extra.id = 'additional-views';
    more.type = 'button';
    more.className = 'more-views';
    more.textContent = 'More views';
    more.setAttribute('aria-controls', extra.id);
    expand(false);
    for (const [id, link] of navlinks) {
      if (id !== 'overview' && id !== 'graph') extra.append(link);
    }
    nav.append(more, extra);
    more.addEventListener('click', () => expand(more.getAttribute('aria-expanded') !== 'true'));
    nav.addEventListener('keydown', event => {
      if (event.key === 'Escape' && more.getAttribute('aria-expanded') === 'true') {
        event.preventDefault();
        expand(false);
        more.focus();
      }
    });
    compactWidth.addEventListener('change', () => {
      if (compactWidth.matches && extra.contains(document.activeElement)) more.focus();
      if (!compactWidth.matches && document.activeElement === more) navlinks.get('overview').focus();
      expand(false);
    });
  }
  function activate(key){
    const target = key.startsWith('stmt-') && document.getElementById(key);
    const owner = target && target.closest('.concept-tab-panel');
    if (owner && article.contains(owner)) {
      key = owner.id;
      const disclosure = target.closest('details');
      if (disclosure) disclosure.open = true;
    } else if (!panels.has(key) && aliases.has(key)) {
      key = aliases.get(key);
    }
    if(!panels.has(key)) {
      const match=[...groups].find(([,g])=>g.sections.some(s=>s.id===key));
      key=match?.[0]||'overview';
    }
    for(const [id,panel] of panels){panel.hidden=id!==key;navlinks.get(id).toggleAttribute('data-selected',id===key);if(id===key)navlinks.get(id).setAttribute('aria-current','page');else navlinks.get(id).removeAttribute('aria-current');}
    if (more.isConnected) {
      const wasInside = extra.contains(document.activeElement);
      expand(false);
      const current = extra.contains(navlinks.get(key)) ? navlinks.get(key).textContent : null;
      more.toggleAttribute('data-selected', !!current);
      more.setAttribute('aria-label', current ? 'More views, current view ' + current : 'More views');
      if (wasInside && compactWidth.matches) more.focus({preventScroll:true});
    }
    article.classList.toggle('graph-tab-active',key==='graph');
    if (owner && article.contains(owner)) {
      target.focus({preventScroll:true});
      // Browsers also restore scroll during traversal. Finish after that restoration.
      requestAnimationFrame(() => {
        if (location.hash === '#' + target.id) {
          target.scrollIntoView({block: target.offsetHeight > innerHeight * .7 ? 'start' : 'center'});
        }
      });
    } else if (key === 'overview' && map && history.state?.statementLink) {
      const trigger = [...map.querySelectorAll('a')].find(a => a.hash === history.state.statementLink);
      trigger?.focus({preventScroll:true});
      trigger?.scrollIntoView({block:'nearest'});
    }
    if(key==='graph'){
      const section=groups.get(key).sections[0];
      if(!section.querySelector('iframe')){
        const frame=document.createElement('iframe');const url=new URL(section.dataset.graphSrc,location.origin);
        url.searchParams.set('embedded','true');frame.src=url.pathname+url.search;frame.title='Interactive relationship graph';frame.className='concept-graph-frame';
        section.insertBefore(frame,section.lastElementChild);
      }
    }
  }
  function fromHash(){return location.hash.slice(1)||(legacyView==='connections'?'connections':legacyView==='provenance'?'provenance':legacyView==='curriculum'||legacyView==='pedagogical'?'education':'overview');}
  article.addEventListener('click',e=>{
    if (e.defaultPrevented || e.button !== 0 || e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
    const a=e.target.closest('a[href^="#"]');if(!a)return;
    const key=a.getAttribute('href').slice(1);
    if (key.startsWith('stmt-')) {
      // Associate focus restoration with this history entry, including repeated Back/Forward.
      if (map?.contains(a)) history.replaceState({...history.state, statementLink: a.hash}, '');
      // Use native fragment navigation, including :target, link copying and history.
      if (location.hash === '#' + key) {
        e.preventDefault();
        activate(key);
      }
      return;
    }
    if(!panels.has(key))return;
    e.preventDefault();
    if (location.hash !== '#' + key) {
      // pushState does not update :target. Clear the last native statement selection
      // before returning to section-level navigation.
      if (map && location.hash.startsWith('#stmt-')) location.hash = key;
      else history.pushState(null, '', '#' + key);
    }
    activate(key);
    nav.scrollIntoView({block:'nearest'});
  });
  window.addEventListener('popstate',()=>activate(fromHash()));
  window.addEventListener('hashchange',()=>activate(fromHash()));
  activate(fromHash());
})();
