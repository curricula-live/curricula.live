(() => {
  const trigger = document.querySelector('[data-planner-toggle]');
  if (!trigger || location.pathname === '/planner' || window !== window.top) return;

  const drawer = document.createElement('aside');
  drawer.id = 'teacher-planning-drawer';
  drawer.hidden = true;
  drawer.setAttribute('aria-label', 'Teacher Planning');
  drawer.innerHTML = '<div class="planner-drawer-bar"><button type="button" data-expand aria-pressed="false">Expand</button><button type="button" data-close>Close planning</button></div><iframe title="Teacher Planning calendar"></iframe>';
  document.body.append(drawer);
  trigger.setAttribute('aria-controls', drawer.id);
  trigger.setAttribute('aria-expanded', 'false');
  const frame = drawer.querySelector('iframe');
  const expand = drawer.querySelector('[data-expand]');
  const sessionKey = 'curricula.planner.drawer';
  const keepOpen = value => { try { sessionStorage.setItem(sessionKey, value); } catch { /* Optional preference. */ } };
  function show(open, focus = false) {
    drawer.hidden = !open;
    document.body.classList.toggle('planner-drawer-open', open);
    trigger.setAttribute('aria-expanded', String(open));
    if (open && !frame.getAttribute('src')) frame.src = '/planner?embedded=true';
    if (focus) (open ? drawer.querySelector('[data-close]') : trigger).focus();
  }
  trigger.addEventListener('click', event => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    event.preventDefault();
    show(drawer.hidden, true);
    keepOpen(drawer.hidden ? 'closed' : 'open');
  });
  drawer.querySelector('[data-close]').addEventListener('click', () => {
    show(false, true);
    keepOpen('closed');
  });
  expand.addEventListener('click', () => {
    const expanded = drawer.classList.toggle('is-expanded');
    expand.setAttribute('aria-pressed', String(expanded));
    expand.textContent = expanded ? 'Return to article' : 'Expand';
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
