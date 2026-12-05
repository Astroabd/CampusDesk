"use strict";
const errorSummary = document.querySelector("[data-error-summary]");
if (errorSummary) errorSummary.focus();
const editor = document.querySelector("[data-guide-editor]");
if (editor) {
  const list = editor.querySelector("[data-step-list]");
  const add = editor.querySelector("[data-add-step]");
  const status = editor.querySelector("[data-editor-status]");

  function renumber() {
    const steps = [...list.querySelectorAll("[data-step]")];
    steps.forEach((step, index) => {
      step.querySelector("legend").textContent = `Step ${index+1}`;
      step.querySelectorAll("[data-field]").forEach(input => {
        const field = input.dataset.field;
        input.name = `steps[${index}].${field}`;
        if (field === "position") input.value = index + 1;
        if (field === "title" || field === "instructions") {
          const label = input.closest("div").querySelector("label");
          input.id = `step-${field}-${index}`;
          if (label) label.htmlFor = input.id;
          const error = input.closest("div").querySelector("[data-step-error]");
          if (error) {
            error.id = `step-${field}-error-${index}`;
            input.setAttribute("aria-describedby", error.id);
          } else {
            input.removeAttribute("aria-describedby");
          }
        }
      });
      step.querySelector('[data-move="up"]').disabled = index === 0;
      step.querySelector('[data-move="down"]').disabled = index === steps.length - 1;
      step.querySelector("[data-remove]").disabled = steps.length === 1;
    });
    add.disabled = steps.length >= 30;
    editor.querySelector("[data-step-count]").textContent = `· ${steps.length} of 30`;
  }
  add.addEventListener("click", () => {
    if (list.children.length >= 30) return;
    const step = list.querySelector("[data-step]").cloneNode(true);
    step.querySelectorAll("input,textarea").forEach(input => input.value = "");
    step.querySelectorAll(".field-help,.field-error,.invalid-feedback").forEach(message => message.remove());
    step.querySelectorAll(".is-invalid").forEach(input => input.classList.remove("is-invalid"));
    step.querySelectorAll("[aria-invalid]").forEach(input => input.setAttribute("aria-invalid", "false"));
    list.append(step);
    renumber();
    step.querySelector('[data-field="title"]').focus();
    status.textContent = "New step added.";
  });
  list.addEventListener("click", event => {
    const button = event.target.closest("button");
    if (!button) return;
    const step = button.closest("[data-step]");
    if (!step) return;
    if (button.hasAttribute("data-remove") && list.children.length > 1) {
      const target = step.previousElementSibling || step.nextElementSibling;
      step.remove();
      renumber();
      target.querySelector('[data-field="title"]').focus();
      status.textContent = "Step removed.";
    } else if (button.dataset.move === "up" && step.previousElementSibling) {
      list.insertBefore(step, step.previousElementSibling);
      renumber();
      step.querySelector('[data-move="down"]').focus();
      status.textContent = "Step moved up.";
    } else if (button.dataset.move === "down" && step.nextElementSibling) {
      list.insertBefore(step.nextElementSibling, step);
      renumber();
      step.querySelector('[data-move="up"]').focus();
      status.textContent = "Step moved down.";
    }
  });
  renumber();
}

const menu = document.querySelector("[data-menu-toggle]");
if (menu) menu.addEventListener("click", () => {
  const nav = document.getElementById(menu.getAttribute("aria-controls"));
  const expanded = menu.getAttribute("aria-expanded") !== "true";
  menu.setAttribute("aria-expanded", String(expanded));
  nav.classList.toggle("is-open", expanded);
});
document.querySelectorAll("[data-submit-filter]").forEach(select => {
  select.addEventListener("change", () => select.form.requestSubmit());
});
const dialog = document.getElementById("confirm-dialog");
if (dialog) {
  let pendingForm = null;
  let confirmed = false;
  const confirmButton = dialog.querySelector("[data-confirm-submit]");
  const cancelButton = dialog.querySelector("[data-confirm-cancel]");
  function confirm(form, source) {
    pendingForm = form;
    dialog.querySelector("#confirm-title").textContent = source.dataset.confirmTitle;
    dialog.querySelector("#confirm-message").textContent = source.dataset.confirmMessage;
    confirmButton.textContent = source.dataset.confirmLabel || "Confirm";
    dialog.showModal();
    cancelButton.focus();
  }
  document.querySelectorAll("details[data-confirm-title] > summary").forEach(summary => {
    summary.addEventListener("click", event => {
      event.preventDefault();
      confirm(summary.parentElement.querySelector("form"), summary.parentElement);
    });
  });
  document.querySelectorAll("form[data-confirm-title]").forEach(form => {
    form.addEventListener("submit", event => {
      if (confirmed) return;
      event.preventDefault();
      confirm(form, form);
    });
  });
  cancelButton.addEventListener("click", () => dialog.close());
  confirmButton.addEventListener("click", () => {
    if (!pendingForm) return;
    confirmed = true;
    dialog.close();
    pendingForm.requestSubmit();
  });
}
