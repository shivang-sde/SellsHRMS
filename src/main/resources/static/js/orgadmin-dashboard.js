/* HR Command Centre — dashboard data wiring.
   Presentation only: reads existing endpoints, never computes business metrics. */
(function () {
  "use strict";

  const contextPath = (window.APP && window.APP.CONTEXT_PATH) || "";
  const orgId = (window.APP && window.APP.ORG_ID) ||
    (document.getElementById("globalOrgId") || {}).value;

  const state = { activeCount: null, present: null, onLeave: null };

  const $ = (id) => document.getElementById(id);

  function setText(id, value) {
    const node = $(id);
    if (node) node.textContent = value;
  }

  function setWidth(id, percent) {
    const node = $(id);
    if (node) node.style.width = percent + "%";
  }

  function clear(node) {
    while (node && node.firstChild) node.removeChild(node.firstChild);
  }

  function placeholder(container, message) {
    if (!container) return;
    const p = document.createElement("p");
    p.className = "hrc-placeholder";
    p.textContent = message;
    container.appendChild(p);
  }

  function skeletonList(id, count) {
    const container = $(id);
    if (!container || !window.hrmsUI) return;
    container.innerHTML = window.hrmsUI.skeletonList(count || 3);
  }

  function showError(container, message, retry) {
    if (!container) return;
    clear(container);
    const p = document.createElement("p");
    p.className = "hrc-error";
    p.textContent = message;
    container.appendChild(p);
    if (typeof retry === "function") {
      const button = document.createElement("button");
      button.type = "button";
      button.className = "hrc-retry";
      button.textContent = "Retry";
      button.addEventListener("click", retry);
      container.appendChild(button);
    }
  }

  async function getJson(path) {
    const response = await fetch(contextPath + path, {
      headers: { Accept: "application/json" }
    });
    if (!response.ok) throw new Error("HTTP " + response.status);
    return response.json();
  }

  async function getApiData(path) {
    const payload = await getJson(path);
    return payload && payload.data !== undefined ? payload.data : payload;
  }

  function formatCount(value) {
    if (value === null || value === undefined || Number.isNaN(Number(value))) return "—";
    return Number(value).toLocaleString("en-IN");
  }

  function personName(employee) {
    const full = (employee.fullName || "").trim();
    if (full) return full;
    const parts = [employee.firstName, employee.lastName].filter(Boolean).join(" ").trim();
    return parts || "Employee";
  }

  function initials(name) {
    return name.split(/\s+/).filter(Boolean).slice(0, 2)
      .map((part) => part.charAt(0)).join("").toUpperCase() || "—";
  }

  function parseDate(value) {
    if (!value) return null;
    if (value instanceof Date) {
      return Number.isNaN(value.getTime()) ? null : value;
    }
    const date = new Date(String(value).slice(0, 10) + "T00:00:00");
    return Number.isNaN(date.getTime()) ? null : date;
  }

  function formatDate(value, withYear) {
    const date = parseDate(value);
    if (!date) return "—";
    return date.toLocaleDateString("en-IN", withYear
      ? { day: "numeric", month: "short", year: "numeric" }
      : { day: "numeric", month: "short" });
  }

  function formatTime(value) {
    if (!value) return "";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return "";
    return date.toLocaleTimeString("en-IN", { hour: "2-digit", minute: "2-digit" });
  }

  function startOfToday() {
    const now = new Date();
    return new Date(now.getFullYear(), now.getMonth(), now.getDate());
  }

  function isoDate(date) {
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return date.getFullYear() + "-" + month + "-" + day;
  }

  function setToday() {
    setText("hrcDate", new Date().toLocaleDateString("en-IN", {
      weekday: "long", day: "numeric", month: "long"
    }));
  }

  /* ── Organisation ─────────────────────────────────────── */
  async function loadOrgDetails() {
    try {
      const org = await getApiData("/api/dashboard/org/" + encodeURIComponent(orgId) + "/details");
      if (!org) throw new Error("No organisation details");
      setText("countEmployees", formatCount(org.totalEmployees));
      setText("countDepartments", formatCount(org.totalDepartments));
      setText("maxEmpLimit", org.maxEmployees === null || org.maxEmployees === undefined
        ? "--" : org.maxEmployees);
      if (org.name) setText("hrcOrgName", org.name);
    } catch (error) {
      console.warn("HR dashboard: organisation details unavailable", error);
    }
  }

  /* ── Workforce ────────────────────────────────────────── */
  async function loadWorkforce() {
    const distribution = $("hrcDeptChart");
    skeletonList("hrcJoinersList", 3);
    skeletonList("hrcExitsList", 3);
    try {
      const employees = await getJson("/api/employees/org/" + encodeURIComponent(orgId));
      const list = Array.isArray(employees) ? employees : [];
      const active = list.filter((employee) => employee.status === "ACTIVE");

      state.activeCount = active.length;
      setText("kpiActiveEmployees", formatCount(active.length));
      setText("kpiInactiveEmployees", formatCount(list.length - active.length));

      renderDistribution(distribution, active);
      renderLifecycle(list);
      renderAttendanceBar();
    } catch (error) {
      console.warn("HR dashboard: employee list unavailable", error);
      showError(distribution, "Workforce data is unavailable right now.", loadWorkforce);
      showError($("hrcJoinersList"), "Employee data is unavailable right now.", null);
      showError($("hrcExitsList"), "Employee data is unavailable right now.", null);
    }
  }

  function renderDistribution(container, active) {
    if (!container) return;
    clear(container);

    const counts = new Map();
    active.forEach((employee) => {
      const key = (employee.department || "").trim() || "Unassigned";
      counts.set(key, (counts.get(key) || 0) + 1);
    });

    if (!counts.size) {
      placeholder(container, "No active employees to show yet.");
      return;
    }

    const sorted = Array.from(counts.entries())
      .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]));
    const top = sorted.slice(0, 6);
    const max = top[0][1];

    top.forEach(([name, count]) => {
      const row = document.createElement("div");
      row.className = "hrc-dist-row";

      const head = document.createElement("div");
      head.className = "hrc-dist-top";
      const label = document.createElement("span");
      label.className = "hrc-dist-name";
      label.textContent = name;
      label.title = name;
      const value = document.createElement("span");
      value.className = "hrc-dist-value";
      value.textContent = formatCount(count);
      head.append(label, value);

      const track = document.createElement("div");
      track.className = "hrc-dist-bar";
      const fill = document.createElement("div");
      fill.className = "hrc-dist-fill";
      fill.style.width = Math.max(Math.round((count / max) * 100), 4) + "%";
      track.appendChild(fill);

      row.append(head, track);
      container.appendChild(row);
    });

    if (sorted.length > top.length) {
      const more = document.createElement("p");
      more.className = "hrc-dist-more";
      more.textContent = (sorted.length - top.length) + " more department(s) — open Manage for the full list.";
      container.appendChild(more);
    }
  }

  function renderLifecycle(employees) {
    const today = startOfToday();
    const joinerCutoff = new Date(today);
    joinerCutoff.setDate(today.getDate() - 90);

    const joiners = employees
      .map((employee) => ({ employee, date: parseDate(employee.dateOfJoining || employee.doj) }))
      .filter((entry) => entry.date && entry.date <= today && entry.date >= joinerCutoff)
      .sort((a, b) => b.date - a.date);

    const exits = employees
      .map((employee) => ({ employee, date: parseDate(employee.dateOfExit) }))
      .filter((entry) => entry.date && entry.date >= today)
      .sort((a, b) => a.date - b.date);

    renderPeople("hrcJoinersList", "hrcJoinerCount", joiners,
      (date) => "Joined " + formatDate(date), "No joiners in the last 90 days.");
    renderPeople("hrcExitsList", "hrcExitCount", exits,
      (date) => "Exits " + formatDate(date, true), "No upcoming exits recorded.");
  }

  function renderPeople(containerId, countId, entries, metaFor, emptyText) {
    const container = $(containerId);
    if (!container) return;
    clear(container);
    setText(countId, formatCount(entries.length));

    if (!entries.length) {
      placeholder(container, emptyText);
      return;
    }

    const list = document.createElement("ul");
    list.className = "hrc-list";
    entries.slice(0, 4).forEach((entry) => {
      const name = personName(entry.employee);
      const item = document.createElement("li");

      const avatar = document.createElement("span");
      avatar.className = "hrc-person-avatar";
      avatar.textContent = initials(name);

      const main = document.createElement("span");
      main.className = "hrc-person-main";
      const title = document.createElement("span");
      title.className = "hrc-person-name";
      title.textContent = name;
      title.title = name;
      const meta = document.createElement("span");
      meta.className = "hrc-person-meta";
      meta.textContent = metaFor(entry.date);
      main.append(title, meta);

      item.append(avatar, main);
      list.appendChild(item);
    });

    container.appendChild(list);
  }

  /* ── Attendance ───────────────────────────────────────── */
  async function loadTodayAttendance() {
    const lateList = $("hrcLateList");
    skeletonList("hrcLateList", 2);
    try {
      const records = await getJson("/api/attendance/today/org/" + encodeURIComponent(orgId));
      const list = Array.isArray(records) ? records : [];
      const present = list.filter((record) => record.punchIn);
      const late = present.filter((record) => record.isLate === true);

      state.present = present.length;
      setText("kpiPresentToday", formatCount(present.length));
      setText("kpiLateToday", formatCount(late.length));
      setText("hrcPresentCount", formatCount(present.length));

      renderLateArrivals(lateList, late);
      renderAttendanceBar();
    } catch (error) {
      console.warn("HR dashboard: today's attendance unavailable", error);
      showError(lateList, "Attendance is unavailable right now.", loadTodayAttendance);
    }
  }

  function renderLateArrivals(container, late) {
    if (!container) return;
    clear(container);

    if (!late.length) {
      placeholder(container, "No late arrivals recorded.");
      return;
    }

    const list = document.createElement("ul");
    list.className = "hrc-list";
    late.slice()
      .sort((a, b) => String(b.punchIn).localeCompare(String(a.punchIn)))
      .slice(0, 4)
      .forEach((record) => {
        const name = record.employeeName || "Employee";
        const item = document.createElement("li");

        const main = document.createElement("span");
        main.className = "hrc-list-main";
        const title = document.createElement("span");
        title.className = "hrc-list-name";
        title.textContent = name;
        title.title = name;
        const meta = document.createElement("span");
        meta.className = "hrc-list-meta";
        meta.textContent = record.department || "—";
        main.append(title, meta);

        const side = document.createElement("span");
        side.className = "hrc-list-side";
        side.textContent = formatTime(record.punchIn);

        item.append(main, side);
        list.appendChild(item);
      });

    container.appendChild(list);
  }

  /* ── On leave today ───────────────────────────────────── */
  async function loadOnLeaveToday() {
    const container = $("hrcOnLeaveList");
    const todayIso = isoDate(new Date());
    skeletonList("hrcOnLeaveList", 2);

    try {
      // /range filters by start date; the status endpoint returns every approved
      // leave, so multi-day and long-running leave are matched on the real range.
      const leaves = await getApiData("/api/leaves/status?status=APPROVE");
      const list = Array.isArray(leaves) ? leaves : [];
      const covering = list.filter((leave) =>
        leave.status === "APPROVE" &&
        leave.startDate && leave.endDate &&
        String(leave.startDate).slice(0, 10) <= todayIso &&
        String(leave.endDate).slice(0, 10) >= todayIso);

      // KPI counts people, so collapse multiple overlapping leaves per employee.
      const byEmployee = new Map();
      covering.forEach((leave) => {
        const key = leave.employeeId != null
          ? "id:" + leave.employeeId
          : "name:" + (leave.employeeName || leave.id);
        if (!byEmployee.has(key)) byEmployee.set(key, leave);
      });
      const employees = Array.from(byEmployee.values());

      state.onLeave = employees.length;
      setText("kpiOnLeaveToday", formatCount(employees.length));
      setText("hrcOnLeaveCount", formatCount(employees.length));
      renderOnLeave(container, employees);
      renderAttendanceBar();
    } catch (error) {
      console.warn("HR dashboard: on-leave data unavailable", error);
      showError(container, "Leave data is unavailable right now.", loadOnLeaveToday);
    }
  }

  function renderOnLeave(container, leaves) {
    if (!container) return;
    clear(container);

    if (!leaves.length) {
      placeholder(container, "Nobody is on approved leave today.");
      return;
    }

    const list = document.createElement("ul");
    list.className = "hrc-list";
    leaves.slice(0, 4).forEach((leave) => {
      const name = leave.employeeName || "Employee";
      const item = document.createElement("li");

      const main = document.createElement("span");
      main.className = "hrc-list-main";
      const title = document.createElement("span");
      title.className = "hrc-list-name";
      title.textContent = name;
      title.title = name;
      const meta = document.createElement("span");
      meta.className = "hrc-list-meta";
      meta.textContent = (leave.leaveTypeName || "Leave") + " · until " + formatDate(leave.endDate);
      main.append(title, meta);

      const side = document.createElement("span");
      side.className = "hrc-list-side";
      side.textContent = leave.leaveDays === null || leave.leaveDays === undefined
        ? "" : leave.leaveDays + " day(s)";

      item.append(main, side);
      list.appendChild(item);
    });

    container.appendChild(list);
  }

  function renderAttendanceBar() {
    if (state.present === null || state.onLeave === null) return;

    const fallbackTotal = Math.max(state.present + state.onLeave, 1);
    const total = state.activeCount !== null && state.activeCount > 0
      ? state.activeCount : fallbackTotal;
    const present = Math.min(state.present, total);
    const onLeave = Math.min(state.onLeave, Math.max(total - present, 0));
    const notMarked = Math.max(total - present - onLeave, 0);
    const percent = (value) => (total ? Math.round((value / total) * 100) : 0);

    setText("hrcNotMarkedCount", formatCount(notMarked));
    setWidth("hrcBarPresent", percent(present));
    setWidth("hrcBarLeave", percent(onLeave));
    setWidth("hrcBarUnmarked", percent(notMarked));
  }

  /* ── Pending HR actions ───────────────────────────────── */
  async function loadPendingActions() {
    const container = $("hrcActionQueue");
    skeletonList("hrcActionQueue", 3);

    const results = await Promise.allSettled([
      getApiData("/api/leaves/pending"),
      getJson("/api/payroll/payruns/organisation/" + encodeURIComponent(orgId))
    ]);

    const leaveResult = results[0];
    const payrunResult = results[1];
    const leaves = leaveResult.status === "fulfilled" && Array.isArray(leaveResult.value)
      ? leaveResult.value : [];
    const payruns = payrunResult.status === "fulfilled" && Array.isArray(payrunResult.value)
      ? payrunResult.value.filter((run) => run.status === "READY")
      : [];
    const failures = [];
    if (leaveResult.status === "rejected") failures.push("leave approvals");
    if (payrunResult.status === "rejected") failures.push("payruns");

    renderPendingQueue(container, leaves, payruns, failures);
  }

  function renderPendingQueue(container, leaves, payruns, failures) {
    if (!container) return;
    clear(container);

    if (failures.length) {
      setText("kpiPendingActions", "—");
      setText("hrcPendingCount", "—");
      setText("kpiPendingBreakdown", "Data unavailable");
      showError(container, "Pending work could not be loaded right now.", loadPendingActions);
      return;
    }

    const total = leaves.length + payruns.length;
    setText("kpiPendingActions", formatCount(total));
    setText("hrcPendingCount", formatCount(total));
    setText("kpiPendingBreakdown",
      leaves.length + " leave · " + payruns.length + " payroll");

    if (!leaves.length && !payruns.length) {
      placeholder(container, failures.length
        ? "No pending items in the data that loaded."
        : "Nothing pending — you are all caught up.");
    } else {
      const rows = [];
      leaves.forEach((leave) => rows.push(leaveRow(leave)));
      payruns.forEach((run) => rows.push(payrunRow(run)));

      rows.slice(0, 6).forEach((row) => container.appendChild(row));

      if (rows.length > 6) {
        const note = document.createElement("p");
        note.className = "hrc-placeholder";
        note.textContent = "+" + (rows.length - 6) + " more pending item(s). Open the module to see all.";
        container.appendChild(note);
      }
    }

    if (failures.length) {
      const note = document.createElement("p");
      note.className = "hrc-queue-note";
      note.textContent = "Could not load " + failures.join(" and ") + " right now.";
      container.appendChild(note);
    }
  }

  function leaveRow(leave) {
    const name = leave.employeeName || "Employee";
    const row = document.createElement("div");
    row.className = "hrc-queue-row";

    const avatar = document.createElement("span");
    avatar.className = "hrc-avatar";
    avatar.textContent = initials(name);

    const main = document.createElement("span");
    main.className = "hrc-queue-main";
    const title = document.createElement("span");
    title.className = "hrc-queue-title";
    title.textContent = name;
    title.title = name;
    const meta = document.createElement("span");
    meta.className = "hrc-queue-meta";
    meta.textContent = [
      leave.leaveTypeName || "Leave",
      formatDate(leave.startDate) + " – " + formatDate(leave.endDate),
      leave.leaveDays === null || leave.leaveDays === undefined ? null : leave.leaveDays + " day(s)",
      leave.appliedOn ? "applied " + formatDate(leave.appliedOn) : null
    ].filter(Boolean).join(" · ");
    main.append(title, meta);

    const chip = document.createElement("span");
    chip.className = "hrc-chip hrc-chip-warn";
    chip.textContent = "Leave";

    const link = document.createElement("a");
    link.className = "hrc-open-link";
    link.href = contextPath + "/org/leaves";
    link.textContent = "Review";

    row.append(avatar, main, chip, link);
    return row;
  }

  function payrunRow(run) {
    const row = document.createElement("div");
    row.className = "hrc-queue-row";

    const avatar = document.createElement("span");
    avatar.className = "hrc-avatar";
    const icon = document.createElement("i");
    icon.className = "fa-solid fa-wallet";
    icon.setAttribute("aria-hidden", "true");
    avatar.appendChild(icon);

    const main = document.createElement("span");
    main.className = "hrc-queue-main";
    const title = document.createElement("span");
    title.className = "hrc-queue-title";
    title.textContent = "Payrun " + formatDate(run.startDate) + " – " + formatDate(run.endDate, true);
    const meta = document.createElement("span");
    meta.className = "hrc-queue-meta";
    meta.textContent = "Payrun ready to process";
    main.append(title, meta);

    const chip = document.createElement("span");
    chip.className = "hrc-chip hrc-chip-info";
    chip.textContent = run.status;

    const link = document.createElement("a");
    link.className = "hrc-open-link";
    link.href = contextPath + "/payroll/payruns";
    link.textContent = "Open";

    row.append(avatar, main, chip, link);
    return row;
  }

  /* ── Boot ─────────────────────────────────────────────── */
  document.addEventListener("DOMContentLoaded", () => {
    setToday();

    if (!orgId) {
      clear($("hrcActionQueue"));
      placeholder($("hrcActionQueue"), "Organisation context is unavailable for this session.");
      return;
    }

    loadOrgDetails();
    loadWorkforce();
    loadTodayAttendance();
    loadOnLeaveToday();
    loadPendingActions();
  });
})();
