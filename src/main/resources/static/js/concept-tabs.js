(() => {
  const article=document.querySelector('.article-container article');
  const nav=article?.querySelector('.article-nav'); if(!nav)return;
  const sections=[...article.children].filter(e=>e.matches('section.article-section'));
  const legacyView=new URLSearchParams(location.search).get('view');
  const groups=new Map();
  const names=new Map([['learning-resources','Exercises'],['connections','Connections'],['concept-neighborhood','Graph'],['formal-knowledge','Formal evidence'],['educational-perspectives','Education'],['article-cross-references','Cross-references'],['recommended-learning-context','Learning context'],['related-concepts','Nearby concepts']]);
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
  const heading=document.createElement('h2');heading.textContent='Explore this concept';overview.append(heading);
  const links=document.createElement('div');links.className='concept-section-index';overview.append(links);
  const panels=new Map([['overview',overview]]);
  const navlinks=new Map();
  nav.replaceChildren();
  function makeLink(key,label){
    const a=document.createElement('a');a.href='#'+key;a.textContent=label;nav.append(a);navlinks.set(key,a);
  }
  makeLink('overview','Overview');
  const explanations={'exercises':'Practice and learning resources','graph':'Explore the directed relationships interactively','connections':'Foundations, applications and classification','education':'Recorded curriculum and teaching context','formal-evidence':'Reviewed links to formal declarations','nearby-concepts':'Discover related scientific concepts','cross-references':'Sourced contextual connections','learning-context':'Recommended teaching progression'};
  for(const [key,group] of groups){
    const panel=document.createElement('section');panel.className='concept-tab-panel';panel.id=key;panel.hidden=true;
    // Keep fragment targets stable for the resource and formal HTMX routes.
    if(group.sections.some(s=>s.id===key))panel.id='view-'+key;
    for(const s of group.sections)panel.append(s);
    panels.set(key,panel);makeLink(key,group.label);
    const a=document.createElement('a');a.href='#'+key;
    const title=document.createElement('strong');title.textContent=group.label;
    const desc=document.createElement('small');
    const first=group.sections[0];
    const count=first.querySelectorAll('.scientific-entries > li').length;
    const preview=first.querySelector('.scientific-prose')?.textContent.trim();
    desc.textContent=explanations[key]||(count?count+' reviewed '+(count===1?'entry':'entries')+(preview?' · '+preview.slice(0,100)+(preview.length>100?'…':''):''):'Read the available scientific content');
    a.append(title,desc);links.append(a);
  }
  nav.after(overview,...[...panels.values()].slice(1));
  function activate(key){
    if(!panels.has(key)) {
      const match=[...groups].find(([,g])=>g.sections.some(s=>s.id===key));
      key=match?.[0]||'overview';
    }
    for(const [id,panel] of panels){panel.hidden=id!==key;navlinks.get(id).toggleAttribute('data-selected',id===key);if(id===key)navlinks.get(id).setAttribute('aria-current','page');else navlinks.get(id).removeAttribute('aria-current');}
    article.classList.toggle('graph-tab-active',key==='graph');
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
    const a=e.target.closest('a[href^="#"]');if(!a)return;
    const key=a.getAttribute('href').slice(1);if(!panels.has(key))return;
    e.preventDefault();if(location.hash!=='#'+key)history.pushState(null,'','#'+key);activate(key);
    nav.scrollIntoView({block:'nearest'});
  });
  window.addEventListener('popstate',()=>activate(fromHash()));
  window.addEventListener('hashchange',()=>activate(fromHash()));
  activate(fromHash());
})();