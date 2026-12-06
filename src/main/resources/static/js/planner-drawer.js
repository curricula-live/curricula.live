(() => {
  const triggers = [...document.querySelectorAll('[data-planner-toggle]')];
  const trigger = triggers[0];
  let opener=trigger;
  if (!trigger || location.pathname === '/planner' || window !== window.top) return;

  const drawer = document.createElement('aside');
  drawer.id = 'teacher-planning-drawer';
  drawer.hidden = true;
  drawer.setAttribute('aria-label', 'Teacher Planning');
  drawer.innerHTML = '<div class="planner-drawer-bar"><span>Workspace</span><div class="planner-drawer-actions"><button type="button" data-expand aria-pressed="false" aria-label="Expand planning workspace" title="Expand planning workspace"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="M8 3H3v5M16 3h5v5M21 16v5h-5M3 16v5h5"/></svg></button><button type="button" data-close aria-label="Close planning" title="Close planning"><svg viewBox="0 0 24 24" aria-hidden="true"><path d="m6 6 12 12M18 6 6 18"/></svg></button></div></div><iframe title="Teacher Planning calendar"></iframe>';
  document.body.append(drawer);
  for(const t of triggers){t.setAttribute('aria-controls', drawer.id);t.setAttribute('aria-expanded','false');}
  const frame = drawer.querySelector('iframe');
  const expand = drawer.querySelector('[data-expand]');
  const sessionKey = 'curricula.planner.drawer';
  const keepOpen = value => { try { sessionStorage.setItem(sessionKey, value); } catch { /* Optional preference. */ } };
  function show(open, focus = false) {
    drawer.hidden = !open;
    document.body.classList.toggle('planner-drawer-open', open);
    for(const t of triggers)t.setAttribute('aria-expanded',String(open));
    if (open && !frame.getAttribute('src')) frame.src = '/planner?embedded=true';
    if (focus) (open ? drawer.querySelector('[data-close]') : opener).focus();
  }
  for(const t of triggers)t.addEventListener('click', event => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    opener=t;
    if(!drawer.hidden&&drawer.classList.contains('is-expanded'))expand.click();
    show(drawer.hidden, true);
    keepOpen(drawer.hidden ? 'closed' : 'open');
  });
  drawer.querySelector('[data-close]').addEventListener('click', () => {
    if(drawer.classList.contains('is-expanded'))expand.click();
    show(false, true);
    keepOpen('closed');
  });
  expand.addEventListener('click', () => {
    const expanded = drawer.classList.toggle('is-expanded');
    expand.setAttribute('aria-pressed', String(expanded));
    expand.setAttribute('aria-label',expanded?'Return to article':'Expand planning workspace');
    expand.title=expanded?'Return to article':'Expand planning workspace';
    for (const element of document.querySelectorAll('body > header, body > main, body > footer')) element.toggleAttribute('inert', expanded);
  });
  const close = drawer.querySelector('[data-close]');
  close.addEventListener('click', () => {
    if (drawer.classList.contains('is-expanded')) expand.click();
  });
  window.addEventListener('pageshow', () => {
    try { show(sessionStorage.getItem(sessionKey) === 'open'); } catch { /* Drawer remains available. */ }
  });
  frame.addEventListener('load', () => frame.contentDocument?.addEventListener('keydown', event => {
    if (event.key === 'Escape' && !event.defaultPrevented && !frame.contentDocument.querySelector('dialog[open]')) {
      if (drawer.classList.contains('is-expanded')) expand.click();
      else close.click();
    }
  }));
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && !document.querySelector('dialog[open]') && drawer.contains(event.target)) {
      if (drawer.classList.contains('is-expanded')) expand.click();
      else close.click();
    }
  });
})();
