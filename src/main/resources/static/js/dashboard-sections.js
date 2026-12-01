(function () {
  "use strict";

  function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined && text !== null) node.textContent = text;
    return node;
  }

  function icon(className) {
    const wrap = element("div", "rounded-circle bg-light d-flex align-items-center justify-content-center");
    wrap.style.width = "32px";
    wrap.style.height = "32px";
    wrap.style.flexShrink = "0";
    const iconNode = element("i", className + " small");
    wrap.appendChild(iconNode);
    return wrap;
  }

  function itemRow(iconClass, title, subtitle) {
    const row = element("div", "d-flex align-items-center gap-3 w-100");
    row.appendChild(icon(iconClass));

    const body = element("div");
    body.appendChild(element("div", "fw-medium", title || "-"));
    const sub = element("div", "text-muted", subtitle || "-");
    sub.style.fontSize = "0.75rem";
    body.appendChild(sub);
    row.appendChild(body);
    return row;
  }

  function setCount(id, value) {
    const node = document.getElementById(id);
    if (node) node.textContent = String(value);
  }

  function clear(node) {
    while (node.firstChild) node.removeChild(node.firstChild);
  }

  function showMessage(container, message, isError) {
    container.appendChild(element(
      "p",
      isError ? "text-danger small mb-0" : "text-muted small mb-0",
      message));
  }

  function showRetry(container) {
    const button = element("button", "btn btn-sm btn-link p-0 small", "Retry");
    button.type = "button";
    button.addEventListener("click", loadDashboard);
    container.appendChild(button);
  }

  function renderSection(containerId, countId, section, emptyText, renderItem) {
    const container = document.getElementById(containerId);
    if (!container) return;

    clear(container);
    const items = Array.isArray(section && section.items) ? section.items : [];

    if (section && section.status === "error") {
      setCount(countId, "—");
      showMessage(container,
        section.message || "Unable to load this section.", true);
      showRetry(container);
      return;
    }

    setCount(countId, items.length);

    if (!items.length) {
      showMessage(container,
        (section && section.message) || emptyText, false);
      return;
    }

    const list = element("ul", "list-group list-group-flush small");
    items.forEach(function (item) {
      const row = element("li", "list-group-item");
      row.appendChild(renderItem(item));
      list.appendChild(row);
    });
    container.appendChild(list);
  }

  function renderEventsAndNotices(eventsSection, announcementsSection) {
    const container = document.getElementById("eventsContainer");
    if (!container) return;

    clear(container);
    const entries = [];
    const errors = [];

    if (eventsSection && eventsSection.status === "ok"
      && Array.isArray(eventsSection.items)) {
      eventsSection.items.forEach(function (event) {
        entries.push(itemRow("fas fa-calendar-alt text-primary",
          event.title, event.dateLabel));
      });
    } else if (eventsSection && eventsSection.status === "error") {
      errors.push(eventsSection.message || "Unable to load events.");
    }

    if (announcementsSection && announcementsSection.status === "ok"
      && Array.isArray(announcementsSection.items)) {
      announcementsSection.items.forEach(function (announcement) {
        entries.push(itemRow("fas fa-bullhorn text-warning",
          announcement.title, announcement.message));
      });
    } else if (announcementsSection && announcementsSection.status === "error") {
      errors.push(announcementsSection.message || "Unable to load announcements.");
    }

    if (entries.length) {
      setCount("eventsCount", entries.length);
    } else {
      setCount("eventsCount", errors.length ? "—" : 0);
    }

    if (entries.length) {
      const list = element("ul", "list-group list-group-flush small");
      entries.forEach(function (entry) {
        const row = element("li", "list-group-item");
        row.appendChild(entry);
        list.appendChild(row);
      });
      container.appendChild(list);
    }

    if (errors.length) {
      errors.forEach(function (message) {
        showMessage(container, message, true);
      });
      showRetry(container);
    } else if (!entries.length) {
      showMessage(container, "No upcoming events or notices.", false);
    }
  }

  function renderReminder(reminder) {
    const row = element("div", "border-bottom mb-2 pb-2");
    const flex = element("div", "d-flex align-items-start gap-2");

    const dot = element("div", "mt-1");
    const dotIcon = element("i", "fas fa-circle-check text-success");
    dotIcon.style.fontSize = "0.65rem";
    dot.appendChild(dotIcon);
    flex.appendChild(dot);

    const body = element("div", "flex-grow-1 min-w-0");
    const title = element("div", "fw-bold text-dark text-truncate", reminder.title || "-");
    title.title = reminder.title || "-";
    body.appendChild(title);

    const description = element("div", "small text-muted text-truncate",
      reminder.description || "-");
    description.style.opacity = "0.8";
    description.title = reminder.description || "-";
    body.appendChild(description);

    const time = element("div", "small text-primary mt-1 d-flex align-items-center gap-1");
    time.appendChild(element("i", "far fa-clock"));
    time.appendChild(element("span", "", formatReminderDate(reminder.reminderAt)));
    body.appendChild(time);

    flex.appendChild(body);
    row.appendChild(flex);
    return row;
  }

  function formatReminderDate(value) {
    if (!value) return "-";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return "-";
    return date.toLocaleString("en-IN", {
      day: "numeric",
      month: "short",
      year: "numeric",
      hour: "2-digit",
      minute: "2-digit"
    });
  }

  function renderDashboard(data) {
    const dashboard = data || {};

    renderSection("birthdaysContainer", "birthdaysCount", dashboard.birthdays,
      "No upcoming birthdays.", function (person) {
        return itemRow("fas fa-birthday-cake text-pink",
          person.name, "Birthday: " + (person.dateLabel || "-"));
      });

    renderSection("anniversaryContainer", "anniversariesCount", dashboard.anniversaries,
      "No upcoming work anniversaries.", function (person) {
        return itemRow("fas fa-medal text-warning",
          person.name, "Work Anniversary: " + (person.dateLabel || "-"));
      });

    renderSection("holidayContainer", "holidaysCount", dashboard.holidays,
      "No upcoming holidays.", function (holiday) {
        return itemRow("fas fa-calendar-day text-info",
          holiday.name, holiday.dateLabel);
      });

    renderEventsAndNotices(dashboard.events, dashboard.announcements);

    renderSection("remindersContainer", "remindersCount", dashboard.reminders,
      "No reminders in the next 3 days.", renderReminder);
  }

  function renderAllSectionsWithError() {
    ["birthdays", "anniversaries", "holidays", "reminders"].forEach(function (name) {
      const section = {
        status: "error",
        message: "Unable to load dashboard data.",
        items: []
      };
      if (name === "birthdays") {
        renderSection("birthdaysContainer", "birthdaysCount", section,
          "No upcoming birthdays.", function () { return element("div"); });
      } else if (name === "anniversaries") {
        renderSection("anniversaryContainer", "anniversariesCount", section,
          "No upcoming work anniversaries.", function () { return element("div"); });
      } else if (name === "holidays") {
        renderSection("holidayContainer", "holidaysCount", section,
          "No upcoming holidays.", function () { return element("div"); });
      } else {
        renderSection("remindersContainer", "remindersCount", section,
          "No reminders in the next 3 days.", function () { return element("div"); });
      }
    });

    renderEventsAndNotices(
      { status: "error", message: "Unable to load dashboard data.", items: [] },
      { status: "error", message: "Unable to load dashboard data.", items: [] });
  }

  function showInitialSkeletons() {
    if (!window.hrmsUI) return;
    ["birthdaysContainer", "anniversaryContainer", "holidayContainer",
      "remindersContainer"].forEach(function (id) {
      var container = document.getElementById(id);
      if (container) container.innerHTML = window.hrmsUI.skeletonList(3);
    });
    var events = document.getElementById("eventsContainer");
    if (events) events.innerHTML = window.hrmsUI.skeletonList(4, false);
  }

  async function loadDashboard() {
    showInitialSkeletons();
    try {
      const contextPath = (window.APP && window.APP.CONTEXT_PATH) || "";
      const response = await fetch(contextPath + "/api/dashboard/me", {
        method: "GET",
        headers: { "Accept": "application/json" }
      });

      if (!response.ok) {
        throw new Error("Dashboard request failed");
      }

      const payload = await response.json();
      renderDashboard(payload && payload.data ? payload.data : {});
    } catch (error) {
      renderAllSectionsWithError();
      if (typeof showToast === "function") {
        showToast("error", "Failed to load dashboard data");
      }
    }
  }

  document.addEventListener("DOMContentLoaded", loadDashboard);
})();
