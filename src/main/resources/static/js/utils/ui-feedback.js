/**
 * Global UI feedback helpers.
 * Small, dependency-free primitives shared by every module:
 * - stable button loading / duplicate-submit prevention
 * - section overlays that preserve existing content
 * - layout-shaped skeletons
 * - a non-blocking top request bar
 * - polite loading announcements
 */
(function () {
  "use strict";

  var sectionStates = new WeakMap();
  var buttonPromises = new WeakMap();
  var requestCount = 0;
  var progressBar = null;
  var progressShowTimer = null;
  var progressFinishTimer = null;
  var pageLoadingCount = 0;
  var pageLoadingTimer = null;
  var pageLoadingNode = null;

  function resolve(target) {
    if (!target) return null;
    if (typeof target === "string") return document.querySelector(target);
    if (target.jquery) return target[0] || null;
    if (target.nodeType === 1) return target;
    return null;
  }

  function text(value) {
    return String(value == null ? "" : value);
  }

  /* ---------------------------------------------------------------------
     Global request progress (non-blocking)
     --------------------------------------------------------------------- */
  function ensureProgressBar() {
    if (progressBar && document.body.contains(progressBar)) return progressBar;
    if (!document.body) return null;
    progressBar = document.createElement("div");
    progressBar.className = "hrms-request-progress";
    progressBar.setAttribute("aria-hidden", "true");
    document.body.appendChild(progressBar);
    return progressBar;
  }

  function beginRequest() {
    requestCount += 1;
    var bar = ensureProgressBar();
    if (!bar) return;
    clearTimeout(progressFinishTimer);
    bar.classList.remove("is-done");
    if (requestCount > 1) return;

    bar.style.transform = "scaleX(0.08)";
    clearTimeout(progressShowTimer);
    progressShowTimer = setTimeout(function () {
      if (requestCount === 0) return;
      bar.classList.add("is-active");
      requestAnimationFrame(function () {
        if (requestCount > 0) bar.style.transform = "scaleX(0.74)";
      });
    }, 160);
  }

  function endRequest() {
    requestCount = Math.max(0, requestCount - 1);
    if (requestCount > 0) return;

    clearTimeout(progressShowTimer);
    var bar = ensureProgressBar();
    if (!bar) return;

    bar.classList.add("is-active");
    bar.style.transform = "scaleX(1)";
    clearTimeout(progressFinishTimer);
    progressFinishTimer = setTimeout(function () {
      bar.classList.remove("is-active");
      bar.style.transform = "scaleX(0)";
    }, 140);
  }

  /* ---------------------------------------------------------------------
     Button loading
     --------------------------------------------------------------------- */
  function setButtonLoading(button, loading, options) {
    button = resolve(button);
    if (!button) return false;

    if (loading) {
      if (button.dataset.hrmsLoading === "true") return false;

      button.dataset.hrmsLoading = "true";
      button.dataset.hrmsWasDisabled = button.disabled ? "true" : "false";
      button.dataset.hrmsOldMinWidth = button.style.minWidth || "";
      button.dataset.hrmsOldAriaBusy = button.getAttribute("aria-busy") || "";

      if (button.offsetWidth) button.style.minWidth = button.offsetWidth + "px";
      button.classList.add("is-loading");
      button.setAttribute("aria-busy", "true");
      button.setAttribute("aria-disabled", "true");
      if ("disabled" in button) button.disabled = true;

      var spinner = document.createElement("span");
      spinner.className = "hrms-spinner hrms-spinner-sm";
      spinner.setAttribute("aria-hidden", "true");
      button.insertBefore(spinner, button.firstChild);

      var blocker = function (event) {
        if (button.dataset.hrmsLoading === "true") {
          event.preventDefault();
          event.stopImmediatePropagation();
        }
      };
      button.__hrmsBlock = blocker;
      button.addEventListener("click", blocker, true);

      if (options && options.announce !== false) {
        announce((options && options.label) || "Working, please wait");
      }
      return true;
    }

    if (button.dataset.hrmsLoading !== "true") return false;

    var activeSpinner = button.querySelector(":scope > .hrms-spinner");
    if (activeSpinner) activeSpinner.remove();

    if (button.__hrmsBlock) {
      button.removeEventListener("click", button.__hrmsBlock, true);
      delete button.__hrmsBlock;
    }

    button.classList.remove("is-loading");
    button.style.minWidth = button.dataset.hrmsOldMinWidth || "";

    if (button.dataset.hrmsOldAriaBusy) {
      button.setAttribute("aria-busy", button.dataset.hrmsOldAriaBusy);
    } else {
      button.removeAttribute("aria-busy");
    }
    button.removeAttribute("aria-disabled");
    if ("disabled" in button) {
      button.disabled = button.dataset.hrmsWasDisabled === "true";
    }

    delete button.dataset.hrmsLoading;
    delete button.dataset.hrmsWasDisabled;
    delete button.dataset.hrmsOldMinWidth;
    delete button.dataset.hrmsOldAriaBusy;
    return true;
  }

  function withButtonLoading(button, task) {
    var resolved = resolve(button);
    if (!resolved) return Promise.resolve().then(task);
    if (buttonPromises.has(resolved)) return buttonPromises.get(resolved);

    setButtonLoading(resolved, true);
    var promise = Promise.resolve()
      .then(task)
      .finally(function () {
        setButtonLoading(resolved, false);
        buttonPromises.delete(resolved);
      });

    buttonPromises.set(resolved, promise);
    return promise;
  }

  /* ---------------------------------------------------------------------
     Section loading (preserves existing content)
     --------------------------------------------------------------------- */
  function loadingHost(target) {
    var node = resolve(target);
    if (!node) return null;
    if (node.tagName === "TBODY" || node.tagName === "THEAD") {
      var table = node.closest("table");
      return table ? table.parentElement || table : node.parentElement;
    }
    return node;
  }

  function setSectionLoading(target, loading, options) {
    var host = loadingHost(target);
    if (!host) return;

    var state = sectionStates.get(host);
    if (loading) {
      if (!state) {
        state = {
          count: 0,
          timer: null,
          overlay: document.createElement("div")
        };
        state.overlay.className = "hrms-loading-overlay";
        state.overlay.setAttribute("role", "status");
        state.overlay.setAttribute("aria-live", "polite");

        var spinner = document.createElement("span");
        spinner.className = "hrms-spinner";
        spinner.setAttribute("aria-hidden", "true");
        var label = document.createElement("span");
        label.className = "hrms-loading-label";
        label.textContent = (options && options.label) || "Loading";
        state.overlay.appendChild(spinner);
        state.overlay.appendChild(label);

        host.classList.add("hrms-loading-host");
        host.appendChild(state.overlay);
        sectionStates.set(host, state);
      }

      state.count += 1;
      host.setAttribute("aria-busy", "true");
      clearTimeout(state.timer);

      var delay = options && options.delay != null
        ? options.delay
        : 120;
      if (delay <= 0) {
        host.classList.add("is-loading");
      } else {
        state.timer = setTimeout(function () {
          if (state.count > 0) host.classList.add("is-loading");
        }, delay);
      }
      return;
    }

    if (!state) return;
    state.count = Math.max(0, state.count - 1);
    if (state.count > 0) return;

    clearTimeout(state.timer);
    host.classList.remove("is-loading");
    host.removeAttribute("aria-busy");
    if (state.overlay.parentNode) state.overlay.remove();
    sectionStates.delete(host);
  }

  function setPageLoading(loading, options) {
    if (loading) {
      pageLoadingCount += 1;
      if (pageLoadingNode) return;

      clearTimeout(pageLoadingTimer);
      pageLoadingTimer = setTimeout(function () {
        if (pageLoadingCount === 0) return;
        pageLoadingNode = document.createElement("div");
        pageLoadingNode.className = "hrms-page-loading";
        pageLoadingNode.setAttribute("role", "status");
        pageLoadingNode.setAttribute("aria-live", "polite");

        var spinner = document.createElement("span");
        spinner.className = "hrms-spinner hrms-spinner-lg";
        spinner.setAttribute("aria-hidden", "true");
        var label = document.createElement("span");
        label.className = "hrms-loading-label";
        label.textContent = (options && options.label) || "Loading";
        pageLoadingNode.appendChild(spinner);
        pageLoadingNode.appendChild(label);
        document.body.appendChild(pageLoadingNode);
      }, (options && options.delay != null) ? options.delay : 220);
      return;
    }

    pageLoadingCount = Math.max(0, pageLoadingCount - 1);
    if (pageLoadingCount > 0) return;
    clearTimeout(pageLoadingTimer);
    if (pageLoadingNode) {
      pageLoadingNode.remove();
      pageLoadingNode = null;
    }
  }

  /* ---------------------------------------------------------------------
     Skeletons shaped like the content they replace
     --------------------------------------------------------------------- */
  function clamp(value, min, max) {
    return Math.max(min, Math.min(max, Number(value) || min));
  }

  function skeletonRows(rows, columns) {
    var rowCount = clamp(rows, 1, 12);
    var columnCount = clamp(columns, 1, 12);
    var cells = "";
    for (var c = 0; c < columnCount; c += 1) {
      cells += '<td><span class="hrms-skeleton hrms-skeleton-text"></span></td>';
    }
    var out = "";
    for (var r = 0; r < rowCount; r += 1) {
      out += '<tr class="hrms-skeleton-table-row" aria-hidden="true">' + cells + "</tr>";
    }
    return out;
  }

  function skeletonList(count, withAvatar) {
    var total = clamp(count, 1, 10);
    var out = '<div class="hrms-skeleton-list" aria-hidden="true">';
    for (var i = 0; i < total; i += 1) {
      out += '<div class="hrms-skeleton-list-item">';
      if (withAvatar !== false) {
        out += '<span class="hrms-skeleton hrms-skeleton-circle" ' +
          'style="width:2rem;height:2rem"></span>';
      }
      out += '<span class="hrms-skeleton-list-lines">' +
        '<span class="hrms-skeleton hrms-skeleton-text hrms-skeleton-line-60"></span>' +
        '<span class="hrms-skeleton hrms-skeleton-text-sm hrms-skeleton-line-40"></span>' +
        "</span></div>";
    }
    return out + "</div>";
  }

  function skeletonCards(count) {
    var total = clamp(count, 1, 6);
    var out = "";
    for (var i = 0; i < total; i += 1) {
      out += '<div class="hrms-skeleton-card" aria-hidden="true">' +
        '<span class="hrms-skeleton hrms-skeleton-title"></span>' +
        '<span class="hrms-skeleton hrms-skeleton-text"></span>' +
        '<span class="hrms-skeleton hrms-skeleton-text hrms-skeleton-line-80"></span>' +
        '<span class="hrms-skeleton hrms-skeleton-text hrms-skeleton-line-60"></span>' +
        "</div>";
    }
    return out;
  }

  function skeletonKpis(count) {
    var total = clamp(count, 1, 8);
    var out = "";
    for (var i = 0; i < total; i += 1) {
      out += '<div class="hrms-skeleton-kpi" aria-hidden="true">' +
        '<span class="hrms-skeleton hrms-skeleton-text-sm hrms-skeleton-line-40"></span>' +
        '<span class="hrms-skeleton" style="width:45%;height:1.65rem"></span>' +
        '<span class="hrms-skeleton hrms-skeleton-text-sm hrms-skeleton-line-60"></span>' +
        "</div>";
    }
    return out;
  }

  /* ---------------------------------------------------------------------
     Screen-reader announcement
     --------------------------------------------------------------------- */
  function announce(message) {
    if (!message || !document.body) return;
    var region = document.getElementById("hrms-live-region");
    if (!region) {
      region = document.createElement("div");
      region.id = "hrms-live-region";
      region.className = "hrms-visually-hidden";
      region.setAttribute("aria-live", "polite");
      region.setAttribute("aria-atomic", "true");
      document.body.appendChild(region);
    }
    region.textContent = "";
    setTimeout(function () {
      region.textContent = text(message);
    }, 30);
  }

  // Existing jQuery modules get the same subtle request bar without changes.
  if (window.jQuery) {
    window.jQuery(document)
      .ajaxStart(beginRequest)
      .ajaxStop(endRequest);
  }

  window.hrmsUI = {
    beginRequest: beginRequest,
    endRequest: endRequest,
    setButtonLoading: setButtonLoading,
    withButtonLoading: withButtonLoading,
    setSectionLoading: setSectionLoading,
    setPageLoading: setPageLoading,
    skeletonRows: skeletonRows,
    skeletonList: skeletonList,
    skeletonCards: skeletonCards,
    skeletonKpis: skeletonKpis,
    announce: announce
  };
})();
