$(document).ready(function () {
  loadDashboardData();

  $("#refreshWorkDashBtn").on("click", async function () {
    const $btn = $(this).prop("disabled", true);
    const $icon = $("#refreshWorkDashIcon").addClass("fa-spin");
    try {
      await loadDashboardData();
    } finally {
      $icon.removeClass("fa-spin");
      $btn.prop("disabled", false);
    }
  });
});

function escapeHtml(value) {
  if (value === null || value === undefined) return "";
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

async function loadDashboardData() {
  try {
    const data = await dashboardAPI.getMyWork(
      window.APP.ORG_ID,
      window.APP.EMPLOYEE_ID
    );

    updateStats(data || {});
    renderActiveProjects(data?.activeProjects || []);
    renderAssignedTasks(data?.assignedTasks || []);
    renderMyTickets(data?.assignedTickets || []);
    renderUpcomingReminders(data?.upcomingDeadlines || []);
  } catch (error) {
    console.error("Failed to load dashboard:", error);
    const msg =
      error?.responseJSON?.message ||
      error?.message ||
      "Failed to load work dashboard data.";
    if (typeof showToast === "function") {
      showToast("error", msg);
    }
  }
}

function updateStats(data) {
  const stats = data.stats || {};

  $("#activeProjectsCount").text(
    stats.totalProjects ?? data.activeProjects?.length ?? 0
  );
  $("#pendingTasksCount").text(stats.pendingTasks ?? 0);
  $("#openTicketsCount").text(stats.activeTickets ?? 0);
  $("#completedTodayCount").text(stats.completedTasks ?? 0);
}

function renderActiveProjects(projects) {
  const container = $("#activeProjectsList");

  if (!projects.length) {
    container.html(`
      <div class="wk-empty">
        <span class="wk-empty-icon"><i class="fas fa-folder-open" aria-hidden="true"></i></span>
        <div class="wk-empty-title">No active projects</div>
        <p class="wk-empty-text">Projects you own will show up here as soon as they start.</p>
      </div>
    `);
    return;
  }

  const html = projects
    .slice(0, 5)
    .map(
      (project) => `
      <a href="${window.APP.CONTEXT_PATH}/work/projects/${project.id}" class="wk-row">
        <div class="wk-row-main">
          <div class="wk-row-head">
            <span class="wk-row-title">${escapeHtml(project.name)}</span>
          </div>
          ${project.description ? `<p class="wk-row-desc">${escapeHtml(project.description)}</p>` : ""}
          <div class="wk-row-meta">
            ${getStatusBadge(project.status)}
            <span class="wk-meta-item"><i class="fas fa-calendar" aria-hidden="true"></i>${formatDate(project.startDate)}</span>
          </div>
        </div>
        <i class="fas fa-chevron-right wk-text-muted" aria-hidden="true"></i>
      </a>
    `
    )
    .join("");

  container.html(html);
}

function renderAssignedTasks(tasks) {
  const container = $("#assignedTasksList");

  if (!tasks.length) {
    container.html(`
      <div class="wk-empty">
        <span class="wk-empty-icon"><i class="fas fa-list-check" aria-hidden="true"></i></span>
        <div class="wk-empty-title">No assigned tasks</div>
        <p class="wk-empty-text">Tasks assigned to you will appear here.</p>
      </div>
    `);
    return;
  }

  const html = tasks
    .slice(0, 5)
    .map(
      (task) => `
      <a href="${window.APP.CONTEXT_PATH}/work/tasks/${task.id}" class="wk-row">
        <div class="wk-row-main">
          <div class="wk-row-head">
            <span class="wk-row-title">${escapeHtml(task.title)}</span>
          </div>
          <div class="wk-row-meta">
            ${getStatusBadge(task.status)}
            ${
              task.dueDate
                ? `<span class="wk-meta-item"><i class="fas fa-clock" aria-hidden="true"></i>${formatDate(task.dueDate)}</span>`
                : ""
            }
          </div>
        </div>
        <i class="fas fa-chevron-right wk-text-muted" aria-hidden="true"></i>
      </a>
    `
    )
    .join("");

  container.html(html);
}

function renderMyTickets(tickets) {
  const tbody = $("#ticketsTable tbody");

  if (!tickets.length) {
    tbody.html(`
      <tr>
        <td colspan="5" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-ticket" aria-hidden="true"></i></span>
            <div class="wk-empty-title">No assigned tickets</div>
            <p class="wk-empty-text">Tickets routed to you will show up here.</p>
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const html = tickets
    .slice(0, 5)
    .map(
      (ticket) => `
      <tr>
        <td class="is-num wk-mono">#${escapeHtml(ticket.id)}</td>
        <td>
          <a href="${window.APP.CONTEXT_PATH}/work/tickets/${ticket.id}" class="wk-identity-title">${escapeHtml(ticket.title)}</a>
        </td>
        <td>${getStatusBadge(ticket.status)}</td>
        <td class="is-num">${formatDate(ticket.startDate)}</td>
        <td class="is-actions">
          <a href="${window.APP.CONTEXT_PATH}/work/tickets/${ticket.id}" class="wk-btn wk-btn-secondary" title="Open ticket">
            Open <i class="fas fa-arrow-right"></i>
          </a>
        </td>
      </tr>
    `
    )
    .join("");

  tbody.html(html);
}

function renderUpcomingReminders(reminders) {
  const container = $("#upcomingRemindersList");

  if (!reminders || !reminders.length) {
    container.html(`
      <div class="wk-empty">
        <span class="wk-empty-icon"><i class="fas fa-bell-slash" aria-hidden="true"></i></span>
        <div class="wk-empty-title">Nothing due soon</div>
        <p class="wk-empty-text">Deadlines and reminders for the coming days will appear here.</p>
      </div>
    `);
    return;
  }

  const html = reminders
    .slice(0, 5)
    .map((r) => {
      const resourceSegment = r.type
        ? `${String(r.type).toLowerCase()}s`
        : "tasks";
      const dueLabel = r.dueAt
        ? formatDateTime(r.dueAt)
        : r.dueDate
        ? formatDate(r.dueDate)
        : "No due date";

      return `
        <a href="${window.APP.CONTEXT_PATH}/work/${resourceSegment}/${r.id}" class="wk-row">
          <div class="wk-row-main">
            <div class="wk-row-head">
              <span class="wk-row-title">${escapeHtml(r.title)}</span>
            </div>
            <div class="wk-row-meta">
              ${getStatusBadge(r.status)}
              <span class="wk-meta-item"><i class="fas fa-clock" aria-hidden="true"></i>${dueLabel}</span>
            </div>
          </div>
          <i class="fas fa-chevron-right wk-text-muted" aria-hidden="true"></i>
        </a>
      `;
    })
    .join("");

  container.html(html);
}