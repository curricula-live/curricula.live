(function(root){
'use strict';
const lesson=(label,minutes,objectives,slugs,type='Theory',crossCurricular='')=>({label,minutes,objectives,slugs,type,crossCurricular});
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
 'computational-math':{title:'Computing and Mathematics',subject:'Computer Science + Mathematics',level:'Secondary',syllabus:'Suggested interdisciplinary course',units:[
 {name:'Number and representation',lessons:[
 lesson('Numbers and binary representation',120,'Compare mathematical number systems and computer representations.',['ontomath-pro-e2119','binary-numeral'],'Practical laboratory','Mathematics — place value and bases; Computing — binary representation'),
 lesson('Variables, functions and expressions',180,'Distinguish a mathematical function from a program variable and model simple mappings.',['function','program-variable','programming-data-type'],'Programming','Mathematics — functions; Computing — values and types')]},
 {name:'Structures and reasoning',lessons:[
 lesson('Sets, collections and arrays',180,'Compare set membership with ordered, indexed data.',['set','array-data-structure','array-index'],'Practical laboratory','Mathematics — set membership; Computing — indexed collections'),
 lesson('Algorithmic problem solving',180,'Express a mathematical procedure as an algorithm and test examples.',['algorithm','control-flow-iteration'],'Problem solving','Mathematics — problem solving; Computing — algorithm design'),
 lesson('Computational investigation',180,'Design, implement and explain a small mathematical experiment.',['function','algorithm','program-variable'],'Project work','Mathematics and Computing — modelling and evaluation')]}]},
 'data-literacy':{title:'Data literacy across subjects',subject:'Computing + Mathematics + applied subjects',level:'Secondary',syllabus:'Suggested interdisciplinary course',units:[
 {name:'Representing observations',lessons:[
 lesson('Values, types and units',120,'Choose appropriate representations for observations from another subject.',['program-variable','programming-data-type','ontomath-pro-e2117'],'Practical laboratory','Science — measurements; Mathematics — quantities; Computing — data types'),
 lesson('Organising and comparing data',180,'Represent a small dataset and examine how sorting changes its presentation.',['array-data-structure','opencs-c16028'],'Practical laboratory','Geography or Science — observations; Mathematics — comparison; Computing — collections'),
 lesson('Structured data and questions',180,'Design a simple structured collection to answer a question about a chosen dataset.',['database','set'],'Project work','Humanities or Science — evidence; Computing — structured data')]}]},

 igcse:{title:'IGCSE Computer Science',subject:'Computer Science',level:'Upper secondary',syllabus:'Cambridge IGCSE 0478',match:'Computer Science 0478',units:[...systems,...programming]},
 as:{title:'AS & A Level Computer Science',subject:'Computer Science',level:'Post-16',syllabus:'Cambridge AS & A Level 9618',match:'Computer Science 9618',units:[...systems,...programming,{name:'Further algorithms',lessons:[lesson('Priority queues and binary heaps',180,'Compare representations and operations.',['binary-heap','priority-queue'])]}]},
 ro:{title:'Informatică',subject:'Informatics',level:'Secondary',syllabus:'Romanian pre-university informatics (suggested)',units:programming},
 intro:{title:'Introductory programming',subject:'Computer Science',level:'Introductory',syllabus:'Suggested course',units:programming},
 math:{title:'Mathematics foundations',subject:'Mathematics',level:'Secondary',syllabus:'Suggested course (not official coverage)',units:[{name:'Numbers and sets',lessons:[lesson('Natural and rational numbers',120,'Classify and compare natural and rational numbers.',['ontomath-pro-e2119','ontomath-pro-e2117']),lesson('Sets and membership',120,'Describe sets and membership.',['set'])]},{name:'Functions',lessons:[lesson('Functions and mappings',180,'Identify inputs, outputs and the function property.',['function','set']),lesson('Review and practice',120,'Apply the concepts to examples.',[],'Revision')]}]}
};
if(typeof module==='object'&&module.exports)module.exports=templates;else root.PlannerStarters=templates;
})(globalThis);
