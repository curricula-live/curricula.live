const test=require('node:test');
const assert=require('node:assert/strict');
const {forDate}=require('../src/main/resources/static/js/planner-defaults.js');
test('December and January resolve to the same academic year',()=>{
  for(const date of [new Date(2026,11,6),new Date(2027,0,1),new Date(2027,5,30)]){
    const d=forDate(date);assert.equal(d.start,'2026-09-01');assert.equal(d.end,'2027-06-30');
    assert.equal(d.sessions[0].minutes,180);assert.equal(d.assessment,360);
    assert.equal(d.revision,360);assert.equal(d.reserve,180);
  }
});
test('summer planning rolls forward to the upcoming intake',()=>{
  assert.equal(forDate(new Date(2027,6,1)).start,'2027-09-01');
  assert.equal(forDate(new Date(2027,8,1)).end,'2028-06-30');
});
