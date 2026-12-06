(() => {
  const word=document.querySelector('#hero-search-word');
  const input=document.querySelector('#knowledge-search');
  if(word&&input)word.addEventListener('click',()=>input.focus());
})();
