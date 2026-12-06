(function (scope) {
  'use strict';
  const day = 86400000;
  const iso = time => new Date(time).toISOString().slice(0, 10);
  const monday = time => time - ((new Date(time).getUTCDay() + 6) % 7) * day;
  const datePattern = /^\d{4}-\d{2}-\d{2}$/;
  const dateValid = value => datePattern.test(value) && Number.isFinite(Date.parse(value)) && iso(Date.parse(value)) === value;
  const regions = ['2027-02-15', '2027-02-22', '2027-03-01'];
  const breaks = [
    ['2026-10-24', '2026-11-01'], ['2026-12-23', '2027-01-10'], ['2027-04-24', '2027-05-04']
  ];
  const holidays = new Set(['2026-10-05', '2026-11-30', '2026-12-01', '2027-04-30', '2027-06-01']);
  const PERIOD_MINUTES = 50;
  const fits = item => item.minutes <= PERIOD_MINUTES || item.extendedPeriod === true;
  const activity = {
    Teaching: 'Teaching', Consolidation: 'Consolidation', Exercises: 'Exercises', Test: 'Test', Exam: 'Exam',
    Revision: 'Consolidation', 'Feedback and remediation': 'Consolidation', Assessment: 'Test',
    'Guided practice': 'Exercises', 'Independent practice': 'Exercises', 'Practical laboratory': 'Exercises',
    Programming: 'Exercises', 'Problem solving': 'Exercises', 'Project work': 'Exercises'
  };
  function defaults(now = new Date()) {
    const year = now.getFullYear() - (now.getMonth() < 8 ? 1 : 0);
    return {
      schemaVersion: 3, title: '', school: '', teacher: '', subject: '', group: '', syllabus: '',
      start: year === 2026 ? '2026-09-07' : year + '-09-01',
      end: year === 2026 ? '2027-06-18' : (year + 1) + '-06-30',
      calendar: year === 2026 ? 'ro' : 'custom', language: 'ro', county: '', exam: '',
      weekly: 2, excluded: [], schoolWeeks: [], timetable: [], units: []
    };
  }
  function slots(plan) {
    if (!dateValid(plan.start) || !dateValid(plan.end)) return [];
    const start = Date.parse(plan.start);
    const end = Math.min(Date.parse(plan.end), dateValid(plan.exam) ? Date.parse(plan.exam) - day : Infinity);
    if (end < start || end - start > 730 * day) return [];
    const excluded = new Set(plan.excluded);
    const schoolWeeks = new Set(plan.schoolWeeks);
    const romanian = plan.calendar === 'ro' && plan.start >= '2026-09-07' && plan.end <= '2027-06-18';
    const result = [];
    let number = 0;
    for (let week = monday(start); week <= end; week += 7 * day) {
      const weekKey = iso(week);
      if (schoolWeeks.has(weekKey) || (romanian && (plan.county ? weekKey === plan.county : regions.includes(weekKey)))) continue;
      const eligible = Array.from({length: 7}, (_, index) => week + index * day).filter(time => {
        if (time < start || time > end || (!plan.timetable.length && time >= week + 5 * day)) return false;
        const date = iso(time);
        return !excluded.has(date) && (!romanian || (!holidays.has(date) && !breaks.some(([from, to]) => date >= from && date <= to)));
      });
      if (!eligible.some(time => !plan.timetable.length || plan.timetable[(time - week) / day])) continue;
      number++;
      const periods = plan.timetable.length
        ? eligible.flatMap(time => Array.from({length: plan.timetable[(time - week) / day] || 0}, (_, index) => ({date:iso(time), id:iso(time)+'@'+(index+1)})))
        : Array.from({length: plan.weekly}, (_, index) => ({date:'', id:weekKey+'#'+(index+1)}));
      periods.forEach((period, index) => result.push({...period, week:weekKey, number, index:index+1, from:iso(eligible[0]), to:iso(eligible.at(-1))}));
    }
    return result;
  }
  function migrate(draft, uid) {
    if (!draft || !Array.isArray(draft.units)) return defaults();
    if (draft.schemaVersion === 3) return draft;
    const plan = {...defaults(), ...draft, schemaVersion:3, calendar:'custom', timetable:[], schoolWeeks:[]};
    plan.timetable = Array.from({length:7}, (_, index) => Math.min(7, Math.ceil(
      (draft.sessions || []).filter(entry => entry.weekday === index + 1).reduce((sum, entry) => sum + entry.minutes, 0) / 50)));
    plan.weekly = Math.min(35, Math.max(1, plan.timetable.reduce((sum, count) => sum + count, 0)));
    const dates = new Map();
    const seen = new Set();
    const allocations = new Map();
    for (const entry of [...(draft.locked || []), ...(draft.result?.allocations || [])]) {
      const key = [entry.taskId, entry.date, entry.minutes].join('|');
      if (seen.has(key)) continue;
      seen.add(key);
      const index = (dates.get(entry.date) || 0) + 1;
      dates.set(entry.date, index);
      const detail = draft.lessonDetails?.[key] || {};
      const values = allocations.get(entry.taskId) || [];
      values.push({id:uid(), slot:entry.date+'@'+index, minutes:entry.minutes, detail});
      allocations.set(entry.taskId, values);
    }
    function migrateItem(item) {
      let entries = allocations.get(item.id) || [{id:item.id || uid(), slot:'', minutes:item.minutes || 50, detail:{}}];
      const types = entries.map(entry => activity[entry.detail.type || item.type]);
      if (types.some(type => type === 'Test' || type === 'Exam') &&
          (entries.length > 1 || entries[0].minutes !== item.minutes)) {
        const first = entries[0];
        entries = [{...first, slot:'', minutes:item.minutes || entries.reduce((sum, entry) => sum + entry.minutes,0),
          legacyPlacements:entries.map(entry => ({slot:entry.slot, minutes:entry.minutes, detail:entry.detail}))}];
      }
      return entries.map(entry => ({
        ...item, id:entry.id, slot:entry.slot, minutes:entry.minutes, concepts:item.concepts || [],
        label:entry.detail.title || item.label, type:activity[entry.detail.type || item.type] || 'Teaching',
        objectives:entry.detail.objectives ?? item.objectives, notes:entry.detail.notes ?? item.notes,
        crossCurricular:entry.detail.crossCurricular ?? item.crossCurricular,
        legacyPlacements:entry.legacyPlacements
      }));
    }
    plan.units = draft.units.map(unit => ({...unit, items:unit.items.flatMap(migrateItem)}));
    const courseWide = [
      ['assessment','Assessment','Test'], ['revision','Revision','Consolidation'], ['reserve','Contingency','Teaching']
    ].filter(([id]) => draft[id] > 0 && allocations.has(id))
      .flatMap(([id, label, type]) => migrateItem({id, label, type, minutes:draft[id], origin:'legacy-generated'}));
    if (courseWide.length) plan.units.push({id:uid(), name:'Course-wide', items:courseWide});
    return plan;
  }
  const api = {defaults, slots, migrate, activity, dateValid, fits, PERIOD_MINUTES};
  if (typeof module === 'object' && module.exports) module.exports = api;
  else scope.PlannerCalendar = api;
})(globalThis);
