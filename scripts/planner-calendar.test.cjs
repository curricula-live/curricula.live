const assert = require('node:assert/strict');
const test = require('node:test');
const calendar = require('../src/main/resources/static/js/planner-calendar.js');

test('2026–27 standard Romanian calendar reserves the county break and excludes national interruptions', () => {
  const plan = calendar.defaults(new Date('2026-12-10'));
  assert.equal(calendar.slots(plan).length, 68);
  plan.county = '2027-02-22';
  const slots = calendar.slots(plan);
  assert.equal(slots.length, 72);
  for (const week of ['2026-10-26', '2026-12-28', '2027-02-22', '2027-04-26']) {
    assert.ok(!slots.some(slot => slot.week === week));
  }
  assert.equal(slots.find(slot => slot.week === '2027-05-03').from, '2027-05-05');
});

test('dated periods respect weekday counts, exclusions, school weeks and exam cutoff', () => {
  const plan = {...calendar.defaults(new Date('2026-12-10')), county:'2027-02-15',
    timetable:[2,0,1,0,0,0,0], exam:'2026-10-07', excluded:['2026-09-09'], schoolWeeks:['2026-09-14']};
  const slots = calendar.slots(plan);
  assert.deepEqual(slots.slice(0,2).map(slot => slot.id), ['2026-09-07@1','2026-09-07@2']);
  for (const date of ['2026-09-09','2026-09-14','2026-10-05','2026-10-07']) {
    assert.ok(!slots.some(slot => slot.date === date));
  }
});

test('legacy migration preserves protected dates, occurrence overrides and canonical concept references', () => {
  const concept = {iri:'https://example.test/concept/a', slug:'a', label:'Example'};
  const allocation = {taskId:'a', date:'2026-09-08', minutes:60};
  const plan = calendar.migrate({
    units:[{id:'one', name:'Unit', items:[{id:'a', label:'Old', concepts:[concept], type:'Theory', minutes:60}]}],
    start:'2026-09-07', end:'2026-09-11', sessions:[{weekday:2, minutes:60}], excluded:[],
    locked:[allocation], result:{allocations:[allocation]},
    lessonDetails:{'a|2026-09-08|60':{title:'Edited', type:'Assessment', objectives:'Explain the concept'}}
  }, () => 'new-id');
  const [lesson] = plan.units[0].items;
  assert.equal(plan.units[0].items.length, 1);
  assert.equal(lesson.slot, '2026-09-08@1');
  assert.equal(lesson.type, 'Test');
  assert.equal(lesson.label, 'Edited');
  assert.equal(lesson.minutes, 60);
  assert.deepEqual(lesson.concepts, [concept]);
});
