(() => {
 const input=document.querySelector('#evidence-filter');if(!input)return;
 const groups=[...document.querySelectorAll('.evidence-domain')];
 const status=document.querySelector('#evidence-filter-status');
 input.addEventListener('input',()=>{
   const q=input.value.trim().toLowerCase();let visible=0,total=0;
   for(const group of groups){
     const rows=[...group.querySelectorAll('.evidence-source-list > li')];total+=rows.length;
     let hits=0;
     for(const row of rows){row.hidden=!(group.dataset.domain.toLowerCase().includes(q)||row.textContent.toLowerCase().includes(q));if(!row.hidden)hits++;}
     group.hidden=hits===0;visible+=hits;
     if(q&&hits)group.open=true;
   }
   status.textContent=q?visible+' of '+total+' loaded sources':'';
 });
})();