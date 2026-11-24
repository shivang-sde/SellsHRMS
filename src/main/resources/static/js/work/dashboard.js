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
      <div class="text-center text-muted py-5 px-3">
        <i class="fas fa-folder-open fa-2x mb-2 opacity-50"></i>
        <p class="small mb-0">No active projects</p>
      </div>
    `);
    return;
  }

  const html = projects
    .slice(0, 5)
    .map(
      (project) => `
      <a href="${window.APP.CONTEXT_PATH}/work/projects/${project.id}"
         class="list-group-item list-group-item-action">
        <div class="d-flex justify-content-between align-items-center gap-3">
          <div class="min-w-0 flex-grow-1">
            <h6 class="fw-semibold text-slate-900 text-truncate mb-1">${escapeHtml(project.name)}</h6>
            <p class="text-muted text-truncate mb-2 small">${escapeHtml(project.description || "No description")}</p>
            <div class="d-flex gap-2 align-items-center flex-wrap">
              ${getStatusBadge(project.status)}
              <small class="text-muted">
                <i class="fas fa-calendar-alt me-1"></i>${formatDate(project.startDate)}
              </small>
            </div>
          </div>
          <i class="fas fa-chevron-right text-muted small flex-shrink-0"></i>
        </div>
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
      <div class="text-center text-muted py-5 px-3">
        <i class="fas fa-tasks fa-2x mb-2 opacity-50"></i>
        <p class="small mb-0">No assigned tasks</p>
      </div>
    `);
    return;
  }

  const html = tasks
    .slice(0, 5)
    .map(
      (task) => `
      <a href="${window.APP.CONTEXT_PATH}/work/tasks/${task.id}"
         class="list-group-item list-group-item-action">
        <div class="d-flex justify-content-between align-items-center gap-3">
          <div class="min-w-0 flex-grow-1">
            <h6 class="fw-semibold text-slate-900 text-truncate mb-2">${escapeHtml(task.title)}</h6>
            <div class="d-flex gap-2 align-items-center flex-wrap">
              ${getStatusBadge(task.status)}
              ${
                task.dueDate
                  ? `<small class="text-muted"><i class="fas fa-clock me-1"></i>${formatDate(task.dueDate)}</small>`
                  : ""
              }
            </div>
          </div>
          <i class="fas fa-chevron-right text-muted small flex-shrink-0"></i>
        </div>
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
        <td colspan="5" class="text-center text-muted py-5">
          <i class="fas fa-ticket-alt fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No assigned tickets</span>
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
        <td class="ps-4"><span class="fw-bold text-slate-900 tabular-nums">#${escapeHtml(ticket.id)}</span></td>
        <td>
          <a href="${window.APP.CONTEXT_PATH}/work/tickets/${ticket.id}"
             class="fw-semibold text-slate-900 text-decoration-none">
            ${escapeHtml(ticket.title)}
          </a>
        </td>
        <td>${getStatusBadge(ticket.status)}</td>
        <td class="text-muted small">${formatDate(ticket.startDate)}</td>
        <td class="text-end pe-4">
          <a href="${window.APP.CONTEXT_PATH}/work/tickets/${ticket.id}"
             class="btn btn-sm btn-light rounded-pill px-3 fw-semibold text-slate-700"
             title="View Ticket">
            <i class="fas fa-eye me-1"></i> View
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
      <div class="text-center text-muted py-5 px-3">
        <i class="fas fa-bell-slash fa-2x mb-2 opacity-50"></i>
        <p class="small mb-0">No upcoming deadlines</p>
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
        <a href="${window.APP.CONTEXT_PATH}/work/${resourceSegment}/${r.id}"
           class="list-group-item list-group-item-action">
          <div class="d-flex justify-content-between align-items-center gap-3">
            <div class="min-w-0 flex-grow-1">
              <h6 class="fw-semibold text-slate-900 text-truncate mb-2">${escapeHtml(r.title)}</h6>
              <div class="d-flex gap-2 align-items-center flex-wrap">
                ${getStatusBadge(r.status)}
                <small class="text-muted">
                  <i class="fas fa-clock me-1"></i>Due: ${dueLabel}
                </small>
              </div>
            </div>
            <i class="fas fa-chevron-right text-muted small flex-shrink-0"></i>
          </div>
        </a>
      `;
    })
    .join("");

  container.html(html);
}