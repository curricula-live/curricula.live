(async () => {
  const panel = document.getElementById('home-suggestions');
  if (!panel) return;
  try {
    const response = await fetch('/concept-suggestions', {signal:AbortSignal.timeout(9000)});
    if (!response.ok) return;
    const concepts = await response.json();
    if (!concepts.length) return;
    const title = document.createElement('span');
    title.textContent = 'Explore:';
    panel.append(title);
    for (const concept of concepts) {
      const link = document.createElement('a');
      link.href = '/concepts/' + encodeURIComponent(concept.slug);
      link.textContent = concept.label;
      panel.append(link);
    }
    panel.hidden = false;
  } catch { /* Search remains available when suggestions cannot be loaded. */ }
})();
