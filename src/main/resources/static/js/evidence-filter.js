(() => {
 const input=document.querySelector('#evidence-filter');if(!input)return;
 const items=[...document.querySelectorAll('.evidence-source-list > li')];
 const status=document.querySelector('#evidence-filter-status');
 input.addEventListener('input',()=>{
   const q=input.value.trim().toLowerCase();let visible=0;
   for(const li of items){li.hidden=!li.textContent.toLowerCase().includes(q);if(!li.hidden)visible++;}
   status.textContent=q?visible+' of '+items.length+' sources on this page':'';
 });
})();