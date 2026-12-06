/* Generic, editable northern-hemisphere school-year planning defaults. */
(function(root){
  'use strict';
  function forDate(date=new Date()){
    // July and August prepare the upcoming September intake.
    const year=date.getFullYear()-(date.getMonth()<6?1:0);
    return {start:year+'-09-01',end:(year+1)+'-06-30',sessions:[{weekday:3,minutes:180}],
      assessment:360,revision:360,reserve:180};
  }
  if(typeof module==='object'&&module.exports)module.exports={forDate};
  else root.PlannerDefaults={forDate};
})(globalThis);
