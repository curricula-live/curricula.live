(() => {
  'use strict';
  const $ = id => document.getElementById(id);
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const calendar = window.PlannerCalendar;
  const collection = window.PlannerCollection;
  const uid = () => crypto.randomUUID();
  const key = 'curricula.planner.draft.v1';
  const types = ['Teaching', 'Consolidation', 'Exercises', 'Test', 'Exam'];
  const translated = ['Predare','Consolidare','Exerciții','Test','Examen'];
  const editor = $('calendar-editor');
  const weeks = $('calendar-weeks');
  const progress = $('calendar-status');
  const settings = $('calendar-settings');
  const dateList = field => String(field).trim().split(/\s+/).filter(Boolean);
  const labelDate = value => new Intl.DateTimeFormat('en', {day:'numeric', month:'short', timeZone:'UTC'}).format(new Date(value));
  let plan = read();
  let selected = new Set();
  let editing = null;
  let drag = null;

  function read() {
    try { return calendar.migrate(JSON.parse(localStorage.getItem(key)), uid); }
    catch { return calendar.defaults(); }
  }

  function save() {
    try { localStorage.setItem(key, JSON.stringify(plan)); }
    catch { progress.textContent = 'Browser storage is unavailable. Export this draft before leaving.'; }
    render();
  }

  function lessons() {
    return plan.units.flatMap(unit => unit.items.map(item => ({unit, item})));
  }

  function newLesson(slot, concepts = []) {
    if (!plan.units.length) plan.units.push({id:uid(), name:'Lesson sequence', items:[]});
    const unit = plan.units[0];
    const item = {id:uid(), slot, label:concepts[0]?.label || 'New lesson', type:'Teaching', minutes:50, objectives:'', notes:'', crossCurricular:'', concepts:[...concepts]};
    unit.items.push(item);
    return {unit, item};
  }

  function renderCollection() {
    const concepts = collection.read();
    selected = new Set([...selected].filter(iri => concepts.some(concept => concept.iri === iri)));
    $('calendar-collection').innerHTML = concepts.map(concept =>
      '<button type="button" draggable="true" data-select="' + esc(concept.iri) + '" aria-pressed="' +
      selected.has(concept.iri) + '">' + esc(concept.label) + '</button>').join('') || '<span>Your collected concepts will appear here.</span>';
  }

  function render() {
    const focused = document.activeElement?.closest('[data-slot]')?.dataset.slot;
    const available = calendar.slots(plan);
    const entries = lessons();
    const bySlot = new Map();
    const valid = new Set(available.map(slot => slot.id));
    const conflicts = [];
    for (const {item} of entries) {
      if (!valid.has(item.slot) || bySlot.has(item.slot) || !calendar.fits(item)) conflicts.push(item);
      else bySlot.set(item.slot, item);
    }
    const countyPending = plan.calendar === 'ro' && !plan.county;
    const reserved = [...bySlot.values()].filter(item => item.reserved).length;
    $('calendar-capacity').textContent = (bySlot.size - reserved) + ' of ' + available.length + ' lessons planned' +
      (reserved ? ' · ' + reserved + ' reserved' : '');
    $('weekly-lessons').value = plan.weekly;
    $('calendar-conflicts').hidden = !conflicts.length && !countyPending;
    $('calendar-conflicts').innerHTML =
      (countyPending ? '<p>Choose the county’s February break in Plan settings to confirm the remaining teaching weeks.</p>' : '') +
      (conflicts.length ? '<h2>Lessons to place</h2><ul>' + conflicts.map(item =>
        '<li><button type="button" data-edit="' + esc(item.id) + '">' + esc(item.label) + '</button>' +
        (!calendar.fits(item) ? ' · ' + item.minutes + ' minutes needs an extended period' :
          item.slot ? ' · ' + esc(item.slot.slice(0,10)) : '') + '</li>').join('') + '</ul>' : '');
    const groups = new Map();
    available.forEach(slot => {
      if (!groups.has(slot.week)) groups.set(slot.week, []);
      groups.get(slot.week).push(slot);
    });
    weeks.innerHTML = [...groups.values()].map(group => {
      const first = group[0];
      return '<section class="calendar-week"><h2>Week ' + first.number + '<small>' + labelDate(first.from) + ' – ' + labelDate(first.to) +
        '</small></h2><ol class="calendar-slots">' + group.map(slot => {
          const item = bySlot.get(slot.id);
          const name = slot.date ? labelDate(slot.date) + ' · Period ' + slot.id.split('@').at(-1) : 'Period ' + slot.index;
          const control = item ? 'draggable="true" data-edit="' + esc(item.id) + '"' : 'data-place';
          return '<li class="calendar-slot"><button type="button" data-slot="' + slot.id + '" ' + control +
            ' aria-label="' + esc('Week ' + slot.number + ', ' + name + (item ? ', ' + item.label : ', add lesson')) +
            '"><small>' + esc(name) + '</small>' + esc(item ? item.label : 'Add lesson') +
            (item ? '<small>' + esc(item.reserved ? 'Reserved' : item.type) + ' · ' + item.minutes + ' min' +
              (item.concepts.length ? ' · ' + item.concepts.length + (item.concepts.length === 1 ? ' concept' : ' concepts') : '') +
              (item.origin === 'legacy-generated' ? ' · Generated in earlier plan' :
          item.origin === 'curated-starter' ? ' · Suggested progression' : '') + '</small>' : '') + '</button></li>';
        }).join('') + '</ol></section>';
    }).join('') || '<p>Review the dates and weekly timetable under Plan settings.</p>';
    if (focused && !editor.open) weeks.querySelector('[data-slot="' + CSS.escape(focused) + '"]')?.focus({preventScroll:true});
  }

  function fillSettings() {
    for (const field of settings.elements) {
      if (!field.name) continue;
      const value = plan[field.name];
      field.value = Array.isArray(value) ? value.join(field.name === 'timetable' ? ', ' : '\n') : value || '';
    }
  }

  function changeWeekly() {
    const count = $('weekly-lessons');
    if (!count.reportValidity()) return;
    if (plan.timetable.length && !confirm('Use undated weekly periods instead of the detailed timetable? Existing dated lessons will be available to place.')) {
      count.value = plan.weekly;
      return;
    }
    plan.weekly = Number(count.value);
    plan.timetable = [];
    progress.textContent = '';
    save();
  }

  function attach(slot, concepts) {
    const existing = lessons().find(entry => entry.item.slot === slot);
    const {item} = existing || newLesson(slot, concepts);
    const before = item.concepts.length;
    if (existing) {
      item.concepts = [...new Map([...item.concepts, ...concepts].map(concept => [concept.iri, concept])).values()];
    }
    if (concepts.length) {
      const added = existing ? item.concepts.length - before : concepts.length;
      progress.textContent = added ? added + (added === 1 ? ' concept added to ' : ' concepts added to ') + item.label + '.'
        : 'These concepts are already in ' + item.label + '.';
    }
    save();
    return item;
  }

  function move(item, slot) {
    if (!calendar.fits(item)) {
      progress.textContent = 'This lesson needs an extended period.';
      return;
    }
    const other = lessons().find(entry => entry.item !== item && entry.item.slot && entry.item.slot === slot)?.item;
    if (other) other.slot = item.slot;
    item.slot = slot;
  }

  function openEditor(item) {
    editing = item.id;
    const current = lessons().find(entry => entry.item === item);
    const concepts = [...new Map([...collection.read(), ...item.concepts].map(concept => [concept.iri, concept])).values()];
    const placements = [...new Map(item.concepts.flatMap(concept => (concept.placements || []))
      .map(placement => [placement.value, placement])).values()];
    const slotOptions = calendar.slots(plan).map(slot => '<option value="' + slot.id + '"' + (item.slot === slot.id ? ' selected' : '') +
      '>Week ' + slot.number + ' · ' + (slot.date ? labelDate(slot.date) + ' · Period ' + slot.id.split('@').at(-1) : 'Period ' + slot.index) + '</option>');
    $('calendar-lesson').innerHTML =
      '<label>Lesson title<input name="label" required maxlength="200" value="' + esc(item.label) + '"></label>' +
      '<label>Activity<select name="type">' + types.map(type => '<option' + (item.type === type ? ' selected' : '') + '>' + type + '</option>').join('') + '</select></label>' +
      '<label>Teaching unit<select name="unit">' + plan.units.map(unit => '<option value="' + esc(unit.id) + '"' + (unit === current.unit ? ' selected' : '') + '>' + esc(unit.name) + '</option>').join('') + '</select></label>' +
      '<label>Period<select name="slot"><option value="">Unplaced</option>' + slotOptions.join('') + '</select></label>' +
      '<fieldset id="lesson-concept-picker"><legend>Concepts</legend><label>Find a concept<input id="lesson-concept-query" type="search" autocomplete="off" placeholder="Search the catalog"></label><div id="lesson-concept-results" aria-live="polite"></div>' + (concepts.map(concept => '<label><input type="checkbox" name="concept" value="' + esc(concept.iri) + '"' +
        (item.concepts.some(c => c.iri === concept.iri) ? ' checked' : '') + '>' + esc(concept.label) +
        (concept.iri ? ' <a href="/concepts/by-iri?iri=' + encodeURIComponent(concept.iri) + '" target="_blank" rel="noopener" aria-label="Read ' + esc(concept.label) + ' (new tab)">↗</a>' : '') + '</label>').join('') || 'Collect a concept to add it here.') + '</fieldset>' +
      (item.concepts.length && lessons().length > 1 ?
        '<details><summary>Move a concept to another lesson</summary><label>Concept<select name="moveConcept">' +
        item.concepts.map(c => '<option value="' + esc(c.iri) + '">' + esc(c.label) + '</option>').join('') +
        '</select></label><label>Destination lesson<select name="moveDestination">' +
        lessons().filter(entry => entry.item !== item).map(({item:target}) => '<option value="' + esc(target.id) +
          '">' + esc(target.label) + (target.slot ? ' · ' + target.slot.slice(0,10) : '') + '</option>').join('') +
        '</select></label><button name="move" value="move">Save and move concept</button></details>' : '') +
      '<details><summary>Objectives, activities and duration</summary>' +
      '<label>Learning objectives or verified competencies<textarea name="objectives" maxlength="4000">' + esc(item.objectives) + '</textarea></label>' +
      '<label>Activities and observations<textarea name="notes" maxlength="4000">' + esc(item.notes) + '</textarea></label>' +
      '<details' + (item.crossCurricular ? ' open' : '') + '><summary>Cross-curricular connections</summary>' +
        '<label>Interdisciplinary note<textarea name="crossCurricular" maxlength="3000">' + esc(item.crossCurricular) + '</textarea></label></details>' +
      '<label>Duration (minutes)<input name="minutes" type="number" min="1" max="24000" required value="' + item.minutes + '"></label>' +
      '<label><span><input type="checkbox" name="extendedPeriod"' + (item.extendedPeriod ? ' checked' : '') +
        '> This period has an approved longer duration</span></label>' +
      '<label><span><input type="checkbox" name="reserved"' + (item.reserved ? ' checked' : '') + '> Reserve this period</span></label></details>' +
      (placements.length ? '<details><summary>Recorded curriculum references</summary><ul>' + placements.map(placement =>
        '<li>' + esc(placement.label || placement.value) + (/^https?:\/\//.test(placement.sourceIri || '') ?
          ' <a href="' + esc(placement.sourceIri) + '" target="_blank" rel="noopener">Source</a>' : '') + '</li>').join('') + '</ul></details>' : '') +
      '<div class="calendar-actions"><button value="save">Save lesson</button><button value="duplicate">Save and duplicate</button><button type="button" data-remove>Remove lesson</button></div>';
    if (!editor.open) editor.showModal();
  }

  $('weekly-lessons').addEventListener('change', changeWeekly);
  settings.addEventListener('submit', event => {
    event.preventDefault();
    const data = Object.fromEntries(new FormData(settings));
    const excluded = dateList(data.excluded);
    const schoolWeeks = dateList(data.schoolWeeks);
    const timetable = data.timetable.trim() ? data.timetable.split(',').map(value => value.trim() === '' ? NaN : Number(value)) : [];
    if (data.end < data.start || Date.parse(data.end) - Date.parse(data.start) > 730 * 86400000 ||
        (data.exam && data.exam <= data.start) || [...excluded, ...schoolWeeks].some(value => !calendar.dateValid(value)) ||
        schoolWeeks.some(value => new Date(value).getUTCDay() !== 1) ||
        (timetable.length && (timetable.length !== 7 || timetable.some(count => !Number.isInteger(count) || count < 0 || count > 7)
          || timetable.reduce((a,b) => a+b, 0) > 35 || !timetable.some(Boolean)))) {
      progress.textContent = 'Check the date ranges, Monday dates and seven weekday period counts.';
      return;
    }
    if (data.calendar === 'ro' && (data.start < '2026-09-07' || data.end > '2027-06-18')) {
      progress.textContent = 'Use the custom calendar for dates outside Romania’s verified standard 2026–2027 school year.';
      return;
    }
    Object.assign(plan, data, {excluded, schoolWeeks, timetable, weekly:timetable.length ? timetable.reduce((a,b) => a+b,0) : plan.weekly});
    progress.textContent = 'Plan settings saved.';
    save();
  });
  $('calendar-unit').addEventListener('submit', event => {
    event.preventDefault();
    const name = new FormData(event.target).get('unit').trim();
    if (!name) return;
    plan.units.push({id:uid(), name, items:[]});
    event.target.reset();
    progress.textContent = 'Teaching unit added. Assign it from the lesson editor.';
    save();
  });

  async function get(path) {
    const response = await fetch(path);
    if (!response.ok) throw Error('Could not load catalog data.');
    return response.json();
  }

  $('calendar-search').addEventListener('submit', async event => {
    event.preventDefault();
    const output = $('calendar-results');
    try {
      const results = await get('/planner/catalog?q=' + encodeURIComponent(new FormData(event.target).get('q')));
      output.innerHTML = results.map(c => '<div><a target="_top" href="/concepts/by-iri?iri=' + encodeURIComponent(c.iri) + '">' + esc(c.label) +
        '</a><button type="button" class="planner-collect" data-collect-iri="' + esc(c.iri) + '" data-collect-label="' + esc(c.label) +
        '" data-collect-slug="' + esc(c.slug) + '">Collect</button></div>').join('') || 'No concepts found.';
      collection.update();
    } catch (error) { output.textContent = error.message; }
  });

  $('calendar-starter').addEventListener('submit', async event => {
    event.preventDefault();
    const form = event.target;
    const button = form.querySelector('button');
    const template = window.PlannerStarters[new FormData(form).get('starter')];
    if (!template || button.disabled) return;
    button.disabled = true;
    progress.textContent = 'Loading progression…';
    try {
      const slugs = [...new Set(template.units.flatMap(unit => unit.lessons.flatMap(item => item.slugs)))];
      const concepts = new Map();
      for (let index = 0; index < slugs.length; index += 5) {
        const batch = await Promise.allSettled(slugs.slice(index, index+5).map(async slug => {
          const {concept, education} = await get('/planner/starter-concept?slug=' + encodeURIComponent(slug));
          if (concept?.slug !== slug || !concept.iri) throw Error('Canonical concept unavailable.');
          const placements = template.match ? (education?.curriculumMappings || [])
            .filter(placement => placement.label?.includes(template.match)) : [];
          return [slug, {...concept, placements}];
        }));
        batch.filter(entry => entry.status === 'fulfilled').forEach(entry => concepts.set(...entry.value));
      }
      if (!concepts.size) throw Error('Catalog unavailable. Try loading the progression again.');
      const occupied = new Set(lessons().map(entry => entry.item.slot));
      const free = calendar.slots(plan).filter(slot => !occupied.has(slot.id));
      plan.units.push(...template.units.map(unit => ({id:uid(), name:unit.name, items:unit.lessons.map(item => ({
        ...item, id:uid(), slot:free.shift()?.id || '', minutes:50,
        type:calendar.activity[item.type] || 'Teaching', concepts:item.slugs.map(slug => concepts.get(slug)).filter(c => c?.iri),
        notes:'Suggested progression', origin:'curated-starter', missingConcepts:item.slugs.filter(slug => !concepts.has(slug))
      }))})));
      if (!plan.title) plan.title = template.title;
      if (!plan.subject) plan.subject = template.subject;
      if (!plan.syllabus) plan.syllabus = template.syllabus;
      fillSettings();
      progress.textContent = concepts.size < slugs.length ? 'Progression added. Some concept links were unavailable.' : 'Progression added to free periods.';
      save();
    } catch (error) { progress.textContent = error.message; }
    finally { button.disabled = false; }
  });

  $('calendar-collection').addEventListener('click', event => {
    const button = event.target.closest('[data-select]');
    if (!button) return;
    const iri = button.dataset.select;
    if (selected.has(iri)) selected.delete(iri); else selected.add(iri);
    button.setAttribute('aria-pressed', String(selected.has(iri)));
    progress.textContent = selected.size ? selected.size + ' selected. Choose a calendar period to add them.' : '';
  });

  $('content').addEventListener('click', event => {
    const button = event.target.closest('[data-place], [data-edit]');
    if (!button) return;
    const concepts = collection.read().filter(c => selected.has(c.iri));
    if (button.dataset.slot && concepts.length) {
      attach(button.dataset.slot, concepts);
    } else if (button.hasAttribute('data-place')) {
      const item = attach(button.dataset.slot, []).id;
      openEditor(lessons().find(entry => entry.item.id === item).item);
    } else {
      const entry = lessons().find(entry => entry.item.id === button.dataset.edit);
      if (entry) openEditor(entry.item);
    }
  });

  let lessonSearchTimer, lessonSearchRequest;
  $('calendar-lesson').addEventListener('input', event => {
    if (event.target.id !== 'lesson-concept-query') return;
    clearTimeout(lessonSearchTimer);
    lessonSearchRequest?.abort();
    const q = event.target.value.trim(), output = $('lesson-concept-results');
    output.replaceChildren();
    if (q.length < 2) return;
    const controller = new AbortController();
    lessonSearchRequest = controller;
    lessonSearchTimer = setTimeout(async () => {
      try {
        const response = await fetch('/planner/catalog?q=' + encodeURIComponent(q), {signal:controller.signal});
        if (!response.ok) throw Error();
        const matches = await response.json();
        if (controller.signal.aborted || output !== $('lesson-concept-results')) return;
        output.replaceChildren();
        for (const concept of matches.slice(0,8)) {
          const button = document.createElement('button');
          button.type = 'button'; button.textContent = concept.label + ' +';
          button.addEventListener('click', () => {
            if (!collection.add(concept)) { output.textContent = 'Collection unavailable or full.'; return; }
            const picker = $('lesson-concept-picker');
            let input = [...picker.querySelectorAll('input[name=concept]')].find(x => x.value === concept.iri);
            if (!input) {
              const label = document.createElement('label');
              input = document.createElement('input'); input.type='checkbox'; input.name='concept'; input.value=concept.iri;
              label.append(input, document.createTextNode(concept.label)); picker.append(label);
            }
            input.checked = true; button.textContent = concept.label + ' ✓'; button.disabled = true;
          });
          output.append(button);
        }
        if (!matches.length) output.textContent = 'No matching concepts.';
      } catch { if (!controller.signal.aborted) output.textContent = 'Search temporarily unavailable.'; }
    }, 240);
  });
  $('calendar-lesson').addEventListener('keydown', event => {
    if (event.target.id === 'lesson-concept-query' && event.key === 'Enter') event.preventDefault();
  });
  $('calendar-lesson').addEventListener('submit', event => {
    event.preventDefault();
    const current = lessons().find(entry => entry.item.id === editing);
    if (!current) return;
    const data = new FormData(event.target);
    const item = current.item;
    const targetUnit = plan.units.find(unit => unit.id === data.get('unit'));
    const wanted = new Set(data.getAll('concept'));
    const from = new Map([...collection.read(), ...item.concepts].map(c => [c.iri,c]));
    for (const name of ['label','type','objectives','notes','crossCurricular']) item[name] = data.get(name);
    item.minutes = Number(data.get('minutes'));
    item.extendedPeriod = data.has('extendedPeriod');
    item.reserved = data.has('reserved');
    item.concepts = [...wanted].map(iri => from.get(iri)).filter(Boolean);
    if (current.unit !== targetUnit) {
      current.unit.items = current.unit.items.filter(existing => existing !== item);
      targetUnit.items.push(item);
    }
    if (calendar.fits(item)) move(item, data.get('slot'));
    else {
      item.slot = '';
      progress.textContent = 'Lesson kept intact under Lessons to place. Choose a longer period or revise its duration.';
    }
    if (event.submitter?.value === 'move') {
      const destination = lessons().find(entry => entry.item.id === data.get('moveDestination'))?.item;
      const concept = from.get(data.get('moveConcept'));
      if (destination && concept) {
        if (!destination.concepts.some(existing => existing.iri === concept.iri)) destination.concepts.push(concept);
        item.concepts = item.concepts.filter(existing => existing.iri !== concept.iri);
        progress.textContent = 'Concept moved to ' + destination.label + '.';
      }
    }
    if (event.submitter?.value === 'duplicate') {
      const occupied = new Set(lessons().map(entry => entry.item.slot));
      const available = calendar.slots(plan);
      const next = calendar.fits(item) && available.slice(available.findIndex(slot => slot.id === item.slot)+1).find(slot => !occupied.has(slot.id));
      targetUnit.items.push({...structuredClone(item), id:uid(), slot:next?.id || ''});
      progress.textContent = next ? 'Lesson duplicated into the next free period.' : 'Duplicate added to lessons to place.';
    }
    editor.close();
    save();
  });
  $('calendar-lesson').addEventListener('click', event => {
    if (!event.target.closest('[data-remove]') || !confirm('Remove this lesson?')) return;
    const current = lessons().find(entry => entry.item.id === editing);
    if (!current) return;
    current.unit.items = current.unit.items.filter(item => item !== current.item);
    editor.close();
    save();
  });

  $('content').addEventListener('dragstart', event => {
    const button = event.target.closest('[draggable=true]');
    if (!button) return;
    drag = {concept:button.dataset.select, lesson:button.dataset.edit};
    event.dataTransfer.setData('text/plain', drag.concept || drag.lesson);
    event.dataTransfer.effectAllowed = drag.concept ? 'copy' : 'move';
  });
  weeks.addEventListener('dragover', event => {
    if (drag && event.target.closest('[data-slot]')) event.preventDefault();
  });
  weeks.addEventListener('drop', event => {
    const slot = event.target.closest('[data-slot]')?.dataset.slot;
    if (!slot || !drag) return;
    event.preventDefault();
    if (drag.concept) attach(slot, collection.read().filter(c => c.iri === drag.concept));
    else {
      const moved = lessons().find(entry => entry.item.id === drag.lesson);
      if (moved) { move(moved.item, slot); save(); }
    }
    drag = null;
  });
  $('content').addEventListener('dragend', () => { drag = null; });

  function download(name, data, type) {
    const link = document.createElement('a');
    link.href = URL.createObjectURL(data instanceof Blob ? data : new Blob([data], {type}));
    link.download = name;
    document.body.append(link);
    link.click();
    link.remove();
    setTimeout(() => URL.revokeObjectURL(link.href), 30000);
  }
  function exportRows() {
    const slots = calendar.slots(plan);
    const periods = new Map(slots.map((slot, index) => [slot.id,{slot,index}]));
    const occupied = new Set();
    const rows = lessons().map(({unit, item}) => {
      const match = occupied.has(item.slot) || !calendar.fits(item) ? null : periods.get(item.slot);
      if (match) occupied.add(item.slot);
      return {unit, item, slot:match?.slot, order:match?.index ?? slots.length};
    }).sort((a,b) => a.order - b.order);
    return {rows, total:slots.length, planned:occupied.size};
  }

  function annualPlan() {
    const {rows, total, planned} = exportRows();
    const ro = plan.language === 'ro';
    const reserved = rows.filter(row => row.slot && row.item.reserved).length;
    return {
      language:plan.language, school:plan.school, teacher:plan.teacher, subject:plan.subject || plan.title,
      group:plan.group, year:plan.start.slice(0,4) + '–' + plan.end.slice(0,4), syllabus:plan.syllabus,
      weekly:plan.weekly, total, planned:planned - reserved, draft:planned !== total || !total || rows.length !== planned ||
        (plan.calendar === 'ro' && !plan.county) || !plan.school || !plan.teacher || !plan.group || !(plan.subject || plan.title),
      rows:rows.map(({unit,item,slot}) => ({
        unit:ro && unit.name === 'Lesson sequence' ? 'Lecții planificate' : unit.name, objectives:item.objectives || '',
        content:[item.label, item.reserved ? (ro ? 'Rezervă' : 'Reserved') : ro ? translated[types.indexOf(item.type)] : item.type,
          item.concepts.filter(c => c.label !== item.label).map(c => c.label).join(', ')].filter(Boolean).join(' · '),
        periods:1, date:slot ? (ro ? 'S' : 'W') + slot.number + ' · ' + (slot.date || slot.from + ' – ' + slot.to) : (ro ? 'Neprogramată' : 'Unplaced'),
        observations:[item.notes,item.crossCurricular,item.minutes !== calendar.PERIOD_MINUTES ? item.minutes + ' min' : ''].filter(Boolean).join('\n')
      }))
    };
  }

  $('annual-pdf').addEventListener('click', async event => {
    const button = event.currentTarget;
    button.disabled = true;
    const documentPlan = annualPlan();
    try {
      const headers = {'Content-Type':'application/json'};
      const csrf = document.querySelector('meta[name=csrf-token]')?.content;
      const header = document.querySelector('meta[name=csrf-header]')?.content;
      if (csrf && header) headers[header] = csrf;
      const result = await fetch('/planner/annual-pdf', {method:'POST', headers, body:JSON.stringify(documentPlan)});
      if (!result.ok || !result.headers.get('Content-Type')?.includes('application/pdf')) throw Error('PDF generation failed. Review the plan or export a draft.');
      download(documentPlan.language === 'ro' ? 'planificare-calendaristica-anuala.pdf' : 'annual-teaching-plan.pdf', await result.blob(), 'application/pdf');
      progress.textContent = 'Annual teaching plan downloaded.';
    } catch (error) { progress.textContent = error.message; }
    finally { button.disabled = false; }
  });

  function populatePrint() {
      const documentPlan = annualPlan();
      const ro = documentPlan.language === 'ro';
      const headings = ro ? ['Unitatea de învățare','Competențe / obiective','Conținuturi și activități','Ore','Săptămâna / data','Observații']
        : ['Teaching unit','Competencies / objectives','Content and activities','Periods','Teaching week / date','Observations'];
      const identification = ro ? ['Școala','Profesor','Disciplina','Clasa','Anul școlar','Programa']
        : ['School','Teacher','Subject','Class','Academic year','Curriculum'];
      const title = ro ? 'Planificare calendaristică anuală' : 'Annual teaching plan';
      const print = $('calendar-print');
      const values = [documentPlan.school,documentPlan.teacher,documentPlan.subject,documentPlan.group,documentPlan.year,documentPlan.syllabus];
      print.innerHTML = '<h1>' + title + (documentPlan.draft ? (ro ? ' · PROIECT' : ' · DRAFT') : '') + '</h1><p>' +
        identification.map((label,index) => label + ': ' + esc(values[index] || '__________________')).join('<br>') +
        '</p><p>' + (ro ? 'Ore pe săptămână' : 'Periods per week') + ': ' + documentPlan.weekly +
        ' · ' + (ro ? 'Total ore' : 'Total periods') + ': ' + documentPlan.total + '</p>' +
        '<table><thead><tr>' + headings.map(heading => '<th scope="col">' + heading + '</th>').join('') +
        '</tr></thead><tbody>' + documentPlan.rows.map(row => '<tr>' +
          [row.unit,row.objectives,row.content,row.periods,row.date,row.observations].map(value => '<td>' + esc(value) + '</td>').join('') +
          '</tr>').join('') + '</tbody></table>';
  }
  window.addEventListener('beforeprint', populatePrint);

  $('content').addEventListener('click', event => {
    const format = event.target.dataset.export;
    if (!format) return;
    const {rows} = exportRows();
    if (format === 'json') {
      // The current textbook imports the v2 outline envelope. Slot IDs and calendar settings are additive.
      const units = plan.units.map(unit => ({...unit, items:rows.filter(row => row.unit === unit).map(row => row.item)}));
      const draft = {...plan, schemaVersion:2, calendarSchemaVersion:plan.schemaVersion, units};
      download('teaching-draft.json', JSON.stringify({draft, collection:collection.read()}, null, 2), 'application/json');
    }
    if (format === 'print') window.print();
    if (format === 'csv') {
      const quote = value => '"' + String(value ?? '').replace(/^[=+\-@\t\r]/, "'$&").replaceAll('"','""') + '"';
      const data = [['Date / week','Unit','Title','Minutes','Objectives','Concepts','Canonical IRIs','Cross-curricular connections'],
        ...rows.map(({unit,item,slot}) => [slot?.date || slot?.week,unit.name,item.label,item.minutes,item.objectives,item.concepts.map(c => c.label).join(', '),
          item.concepts.map(c => c.iri).join(' '),item.crossCurricular])];
      download('teaching-plan.csv', data.map(row => row.map(quote).join(',')).join('\r\n'), 'text/csv');
    }
    if (format === 'ics') {
      const escape = value => value.replaceAll('\\','\\\\').replace(/\r?\n/g,'\\n').replace(/[,;]/g,'\\$&');
      const dated = rows.filter(row => row.slot?.date);
      if (!dated.length) { progress.textContent = 'Set the weekday timetable and place lessons on dates to export calendar events.'; return; }
      const now = new Date().toISOString().replace(/[-:]|\.\d{3}/g,'');
      const lines = dated.flatMap(({item,slot}) => ['BEGIN:VEVENT','UID:'+item.id+'@curricula.live','DTSTAMP:'+now,
        'DTSTART;VALUE=DATE:'+slot.date.replaceAll('-',''),'SUMMARY:'+escape(item.label),'END:VEVENT']);
      download('teaching-plan.ics',['BEGIN:VCALENDAR','VERSION:2.0','PRODID:-//curricula.live//Teacher Planner//EN',...lines,'END:VCALENDAR',''].join('\r\n'),'text/calendar');
    }
  });

  $('calendar-reset').addEventListener('click', () => {
    if (!confirm('Start a new plan? Export your current draft first if you need a copy.')) return;
    plan = calendar.defaults();
    fillSettings();
    save();
  });
  window.addEventListener('planner-collection-change', renderCollection);
  window.addEventListener('storage', event => {
    if (event.key === key) {
      if (editor.open) editor.close();
      plan = read();
      fillSettings();
      render();
    } else renderCollection();
  });
  fillSettings();
  renderCollection();
  render();
})();
