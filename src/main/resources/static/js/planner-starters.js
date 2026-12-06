(function(root){
'use strict';
const lesson=(label,minutes,objectives,slugs,type='Theory')=>({label,minutes,objectives,slugs,type});
const programming=[
 {name:'Programming foundations',lessons:[
 lesson('Variables, values and types',120,'Declare variables, choose types and trace their values.',['program-variable','programming-data-type']),
 lesson('Assignment and expressions',120,'Trace assignments and changes of state.',['program-assignment','program-variable']),
 lesson('Selection and decisions',180,'Design and trace conditional execution.',['control-flow-selection'],'Programming'),
 lesson('Repetition and iteration',180,'Choose and trace iterative control structures.',['control-flow-iteration','control-flow-selection'],'Programming')]},
 {name:'Data structures and problem solving',lessons:[
 lesson('Arrays and indexing',180,'Represent collections and access elements safely.',['array-data-structure','array-index'],'Programming'),
 lesson('Algorithm design',180,'Decompose a problem and describe an algorithm.',['algorithm']),
 lesson('Sorting and testing',180,'Trace and test a sorting algorithm.',['opencs-c16028','algorithm'],'Practical laboratory'),
 lesson('Programming assessment',120,'Apply the techniques independently.',[],'Assessment')]}];
const systems=[
 {name:'Data representation',lessons:[lesson('Binary numbers',180,'Represent and convert binary values.',['binary-numeral'])]},
 {name:'Computer systems and data',lessons:[lesson('Computer networks',180,'Describe networks and their purpose.',['computer-networks']),lesson('Databases',180,'Explain the purpose of structured data storage.',['database'])]}];
const templates={
 igcse:{title:'IGCSE Computer Science',subject:'Computer Science',level:'Upper secondary',syllabus:'Cambridge IGCSE 0478',match:'Computer Science 0478',units:[...systems,...programming]},
 as:{title:'AS & A Level Computer Science',subject:'Computer Science',level:'Post-16',syllabus:'Cambridge AS & A Level 9618',match:'Computer Science 9618',units:[...systems,...programming,{name:'Further algorithms',lessons:[lesson('Priority queues and binary heaps',180,'Compare representations and operations.',['binary-heap','priority-queue'])]}]},
 ro:{title:'Informatică',subject:'Informatics',level:'Secondary',syllabus:'Romanian pre-university informatics (suggested)',units:programming},
 intro:{title:'Introductory programming',subject:'Computer Science',level:'Introductory',syllabus:'Suggested course',units:programming},
 math:{title:'Mathematics foundations',subject:'Mathematics',level:'Secondary',syllabus:'Suggested course (not official coverage)',units:[{name:'Numbers and sets',lessons:[lesson('Natural and rational numbers',120,'Classify and compare natural and rational numbers.',['ontomath-pro-e2119','ontomath-pro-e2117']),lesson('Sets and membership',120,'Describe sets and membership.',['set'])]},{name:'Functions',lessons:[lesson('Functions and mappings',180,'Identify inputs, outputs and the function property.',['function','set']),lesson('Review and practice',120,'Apply the concepts to examples.',[],'Revision')]}]}
};
if(typeof module==='object'&&module.exports)module.exports=templates;else root.PlannerStarters=templates;
})(globalThis);
