// DompetKu — Unified Bottom Sheet Component & Stack Manager (R8, R9, R2)
(function () {
  const BASE_Z = 100;
  const STEP_Z = 12;
  const PRIORITY_TOP_Z = 320;
  const SWIPE_DISMISS_PX = 92;
  const SWIPE_VELOCITY_PX_MS = 0.55;

  const stack = []; // ordered bottom -> top: [{ id, priority, onClose }]
  const hooks = {}; // id -> { onClose }
  let ghostGuardUntil = 0;

  // Prevent accidental tap/confirm on elements behind a just-dismissed sheet
  document.addEventListener("click", (ev) => {
    if (Date.now() < ghostGuardUntil) {
      ev.preventDefault();
      ev.stopPropagation();
    }
  }, true);

  function armGhostGuard(ms = 300) {
    ghostGuardUntil = Math.max(ghostGuardUntil, Date.now() + ms);
  }

  function syncLayers() {
    let regIdx = 0;
    let topIdx = 0;
    const topEntry = stack.length ? stack[stack.length - 1] : null;

    for (let i = 0; i < stack.length; i++) {
      const entry = stack[i];
      const el = document.getElementById(entry.id);
      if (!el) continue;
      const isTop = topEntry && topEntry.id === entry.id;
      const z = entry.priority === "top"
        ? PRIORITY_TOP_Z + (topIdx++) * STEP_Z
        : BASE_Z + (regIdx++) * STEP_Z;
      el.style.zIndex = String(z);
      el.classList.add("open");
      el.classList.toggle("is-topmost", !!isTop);
      el.setAttribute("aria-hidden", isTop ? "false" : "true");
    }
    document.body.classList.toggle("has-open-sheet", stack.length > 0);
  }

  function resetSheetTransform(modalEl) {
    const sheet = modalEl ? modalEl.querySelector(".sheet") : null;
    if (!sheet) return;
    sheet.classList.remove("is-dragging");
    sheet.style.transform = "";
    modalEl.style.backgroundColor = "";
  }

  function open(id, opts = {}) {
    const el = document.getElementById(id);
    if (!el) return false;
    const existingIdx = stack.findIndex(s => s.id === id);
    if (existingIdx >= 0) stack.splice(existingIdx, 1);

    const priority = opts.priority === "top" ? "top" : "normal";
    const entry = { id, priority, onClose: opts.onClose || null };

    if (priority === "top") {
      stack.push(entry);
    } else {
      // Insert above all normal sheets, but keep any active priority="top" sheet above it
      const firstPriorityIdx = stack.findIndex(s => s.priority === "top");
      if (firstPriorityIdx >= 0) stack.splice(firstPriorityIdx, 0, entry);
      else stack.push(entry);
    }

    resetSheetTransform(el);
    syncLayers();
    return true;
  }

  function close(id, reason = "programmatic") {
    const idx = stack.findIndex(s => s.id === id);
    const el = document.getElementById(id);
    let entry = null;
    if (idx >= 0) {
      entry = stack.splice(idx, 1)[0];
    }
    if (el) {
      el.classList.remove("open", "is-topmost");
      el.style.zIndex = "";
      el.setAttribute("aria-hidden", "true");
      resetSheetTransform(el);
    }
    syncLayers();
    if (entry && typeof entry.onClose === "function") {
      try { entry.onClose(reason); } catch (_) {}
    }
    if (hooks[id] && typeof hooks[id].onClose === "function") {
      try { hooks[id].onClose(reason); } catch (_) {}
    }
    return idx >= 0;
  }

  function pop(reason = "dismiss") {
    if (!stack.length) return false;
    const top = stack[stack.length - 1];
    armGhostGuard(280);
    return close(top.id, reason);
  }

  function closeAll(reason = "close_all") {
    while (stack.length) {
      const top = stack[stack.length - 1];
      close(top.id, reason);
    }
  }

  function topId() {
    return stack.length ? stack[stack.length - 1].id : null;
  }

  function isOpen(id) {
    return stack.some(s => s.id === id);
  }

  function size() {
    return stack.length;
  }

  function registerHook(id, hookObj) {
    hooks[id] = { ...(hooks[id] || {}), ...(hookObj || {}) };
  }

  function attachSwipeAndScrim(modalEl) {
    if (!modalEl || modalEl.dataset.appSheetWired === "1") return;
    modalEl.dataset.appSheetWired = "1";
    const id = modalEl.id;
    const sheet = modalEl.querySelector(".sheet");

    // Scrim tap: ONLY topmost sheet reacts; never passes click through
    modalEl.addEventListener("click", (ev) => {
      if (ev.target !== modalEl) return;
      if (topId() !== id) return;
      ev.preventDefault();
      ev.stopPropagation();
      pop("scrim");
    });

    if (!sheet) return;
    const body = sheet.querySelector(".sheet-body");
    const header = sheet.querySelector(".sheet-header");

    let startY = 0, startX = 0, lastY = 0, startTs = 0;
    let dragging = false, eligible = false;

    sheet.addEventListener("touchstart", (ev) => {
      if (topId() !== id) return;
      if (ev.touches.length !== 1) return;
      const t = ev.touches[0];
      const inHeader = header ? header.contains(ev.target) : false;
      const bodyAtTop = !body || body.scrollTop <= 1;
      const inScrollablePre = ev.target && ev.target.closest && ev.target.closest(".diag-selectable");
      eligible = inHeader || (bodyAtTop && !inScrollablePre);
      if (!eligible) return;
      startY = t.clientY;
      startX = t.clientX;
      lastY = t.clientY;
      startTs = Date.now();
      dragging = false;
    }, { passive: true });

    sheet.addEventListener("touchmove", (ev) => {
      if (!eligible || topId() !== id || ev.touches.length !== 1) return;
      const t = ev.touches[0];
      const dy = t.clientY - startY;
      const dx = t.clientX - startX;

      if (!dragging) {
        if (dy > 8 && dy > Math.abs(dx) * 1.15) {
          const inHeader = header ? header.contains(ev.target) : false;
          if (inHeader || !body || body.scrollTop <= 1) {
            dragging = true;
            sheet.classList.add("is-dragging");
          } else {
            eligible = false;
            return;
          }
        } else if (dy < -6 || Math.abs(dx) > 12) {
          eligible = false;
          return;
        }
      }

      if (dragging) {
        ev.preventDefault();
        lastY = t.clientY;
        const clampedDy = Math.max(0, dy);
        sheet.style.transform = `translate3d(0, ${clampedDy}px, 0)`;
      }
    }, { passive: false });

    const finishDrag = () => {
      if (!dragging) { eligible = false; return; }
      const dy = Math.max(0, lastY - startY);
      const elapsed = Math.max(1, Date.now() - startTs);
      const velocity = dy / elapsed;
      dragging = false;
      eligible = false;
      sheet.classList.remove("is-dragging");

      if (dy >= SWIPE_DISMISS_PX || (dy > 28 && velocity >= SWIPE_VELOCITY_PX_MS)) {
        armGhostGuard(340);
        sheet.style.transform = "translate3d(0, 100%, 0)";
        setTimeout(() => {
          if (topId() === id) close(id, "swipe");
          else resetSheetTransform(modalEl);
        }, 160);
      } else {
        sheet.style.transform = "translate3d(0, 0, 0)";
        setTimeout(() => { if (!dragging) sheet.style.transform = ""; }, 200);
      }
    };

    sheet.addEventListener("touchend", finishDrag, { passive: true });
    sheet.addEventListener("touchcancel", finishDrag, { passive: true });
  }

  let activeConfirmHandlers = null;

  function confirmSheet(opts = {}) {
    const modal = document.getElementById("confirmSheetModal");
    if (!modal) {
      if (opts.onConfirm) opts.onConfirm();
      return;
    }
    const titleEl = document.getElementById("confirmSheetTitle");
    const msgEl = document.getElementById("confirmSheetMsg");
    const okBtn = document.getElementById("btnConfirmSheetOk");
    const cancelBtn = document.getElementById("btnConfirmSheetCancel");

    titleEl.textContent = opts.title || "Konfirmasi";
    msgEl.textContent = opts.message || "";
    okBtn.textContent = opts.confirmLabel || "Lanjutkan";
    cancelBtn.textContent = opts.cancelLabel || "Batal";
    okBtn.className = opts.danger ? "btn btn-danger" : "btn btn-primary";

    activeConfirmHandlers = {
      onConfirm: opts.onConfirm || null,
      onCancel: opts.onCancel || null
    };

    okBtn.onclick = (ev) => {
      ev.stopPropagation();
      const cb = activeConfirmHandlers?.onConfirm;
      activeConfirmHandlers = null;
      armGhostGuard(240);
      close("confirmSheetModal", "confirm");
      if (cb) cb();
    };
    cancelBtn.onclick = (ev) => {
      ev.stopPropagation();
      const cb = activeConfirmHandlers?.onCancel;
      activeConfirmHandlers = null;
      armGhostGuard(240);
      close("confirmSheetModal", "cancel");
      if (cb) cb();
    };

    open("confirmSheetModal", {
      onClose: (reason) => {
        if (reason !== "confirm" && activeConfirmHandlers?.onCancel) {
          const cb = activeConfirmHandlers.onCancel;
          activeConfirmHandlers = null;
          cb();
        }
        activeConfirmHandlers = null;
      }
    });
  }

  function initAll() {
    document.querySelectorAll(".modal-backdrop").forEach(attachSwipeAndScrim);
  }

  window.SheetStack = {
    open,
    close,
    pop,
    closeAll,
    topId,
    isOpen,
    size,
    registerHook,
    armGhostGuard
  };

  window.AppSheet = {
    initAll,
    confirm: confirmSheet
  };
})();
