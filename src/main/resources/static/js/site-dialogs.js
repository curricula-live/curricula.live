(() => {
  "use strict";
  if (typeof HTMLDialogElement === "undefined" || !HTMLDialogElement.prototype.showModal) return;
  const triggers = document.querySelectorAll("[data-dialog]");
  for (const trigger of triggers) {
    const dialog = document.getElementById(trigger.dataset.dialog);
    if (!dialog) continue;
    trigger.disabled = false;
    trigger.setAttribute("aria-haspopup", "dialog");
    trigger.setAttribute("aria-controls", dialog.id);
    trigger.addEventListener("click", event => {
      if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      if (dialog.open) return;
      event.preventDefault();
      dialog.showModal();
      dialog.scrollTop = 0;
      dialog.addEventListener("close", () => trigger.focus({preventScroll:true}), {once:true});
    });
    dialog.querySelector("[data-dialog-close]").addEventListener("click", () => dialog.close());
    // Native modal provides inert background, focus containment and Escape dismissal.
    let outside = false;
    dialog.addEventListener("pointerdown", event => { outside = event.target === dialog; });
    dialog.addEventListener("click", event => {
      if (outside && event.target === dialog) dialog.close();
      outside = false;
    });
  }
})();

