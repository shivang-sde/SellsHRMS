let selfTasks = [];
let editingTaskId = null;
let removedAttachmentIds = [];
let existingAttachments = [];

// Subordinate tasks state
let subordinateTasks = [];
let filteredSubordinateTasks = [];

const currentEmployeeId =
  typeof employeeId !== "undefined" ? employeeId : window.APP?.EMPLOYEE_ID;
const currentOrganisationId =
  typeof organisationId !== "undefined" ? organisationId : window.APP?.ORG_ID;

function escapeHtml(value) {
  if (value === null || value === undefined) return "";
  return String(value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function resolveAttachmentHref(fileUrl) {
  if (!fileUrl) return "#";
  const trimmed = String(fileUrl).trim();
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  const prefix = window.APP?.CONTEXT_PATH || "";
  const normalized = trimmed.startsWith("/") ? trimmed : `/${trimmed}`;
  return `${prefix}${normalized}`;
}

// --------------------------------------------
// INITIALIZE
// --------------------------------------------
$(document).ready(function () {
  loadSelfTasks();
  loadSubordinateTasks();

  // Toggle Reminder field dynamically
  $("#taskStatusSelect").on("change", function () {
    const status = $(this).val();
    if (status === "REMINDER") {
      $("#reminderGroup").show();
      $('[name="reminderAt"]').attr("required", true);
    } else {
      $("#reminderGroup").hide();
      $('[name="reminderAt"]').removeAttr("required").val("");
    }
  });

  // Show new attachments preview
  $(document).on("change", '[name="attachments"]', function () {
    const files = Array.from(this.files || []);
    const preview = $("#newAttachmentsPreview");
    if (files.length) {
      preview.html(
        files
          .map(
            (f) =>
              `<div><i class="fas fa-file me-2 text-muted"></i>${escapeHtml(f.name)}</div>`
          )
          .join("")
      );
    } else {
      preview.empty();
    }
  });
});

// --------------------------------------------
// LOAD SELF TASKS
// --------------------------------------------
async function loadSelfTasks() {
  try {
    loadingUtils.show("#selfTasksTable tbody");
    const res = await taskAPI.getMyTasks(window.APP.EMPLOYEE_ID);
    const data = res?.data || res;
    selfTasks = Array.isArray(data) ? data : [];
    renderSelfTasks(selfTasks);
  } catch (error) {
    console.error("Failed to load self tasks", error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load tasks");
    }
  } finally {
    loadingUtils.hide();
  }
}

// --------------------------------------------
// RENDER TASKS TABLE
// --------------------------------------------
function renderSelfTasks(tasks) {
  const tbody = $("#selfTasksTable tbody");
  if (!tasks || !tasks.length) {
    tbody.html(`
      <tr>
        <td colspan="5" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-list-check" aria-hidden="true"></i></span>
            <div class="wk-empty-title">Nothing on your list</div>
            <p class="wk-empty-text">Add a task or a dated reminder and it will show up here.</p>
            <button type="button" class="wk-btn wk-btn-secondary" onclick="openSelfTaskModal()">
              <i class="fas fa-plus"></i> Add your first task
            </button>
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const html = tasks
    .map((task) => {
      const isReminder = task.status === "REMINDER";
      return `
      <tr>
        <td>
          <div class="wk-identity">
            <span class="wk-identity-icon"><i class="fas ${isReminder ? "fa-bell" : "fa-list-check"}" aria-hidden="true"></i></span>
            <div class="wk-identity-main">
              <span class="wk-identity-title">${escapeHtml(task.title)}</span>
              ${task.description ? `<div class="wk-identity-sub">${escapeHtml(task.description)}</div>` : ""}
            </div>
          </div>
        </td>
        <td>${getStatusBadge(task.status)}</td>
        <td class="is-num">${
          task.reminderAt
            ? `<span class="wk-meta-item"><i class="fas fa-bell" aria-hidden="true"></i>${formatDateTime(task.reminderAt)}</span>`
            : '<span class="wk-text-muted">—</span>'
        }</td>
        <td class="is-num">${formatDate(task.createdAt)}</td>
        <td class="is-actions">
          <div class="wk-table-actions">
            <button type="button" class="wk-icon-btn is-primary" onclick="editSelfTask(${task.id})" title="Edit task" aria-label="Edit ${escapeHtml(task.title)}">
              <i class="fas fa-pen"></i>
            </button>
            <button type="button" class="wk-icon-btn is-danger" onclick="deleteSelfTask(${task.id})" title="Delete task" aria-label="Delete ${escapeHtml(task.title)}">
              <i class="fas fa-trash"></i>
            </button>
          </div>
        </td>
      </tr>
    `;
    })
    .join("");

  tbody.html(html);
}

// --------------------------------------------
// OPEN MODAL FOR NEW TASK
// --------------------------------------------
function openSelfTaskModal() {
  editingTaskId = null;
  removedAttachmentIds = [];
  existingAttachments = [];

  $("#selfTaskModalTitle").text("Add Task / Reminder");
  modalUtils.resetForm("selfTaskModal");
  $("#existingAttachments").empty();
  $("#currentAttachment").empty();
  $("#newAttachmentsPreview").empty();
  $("#attachmentRows").empty();
  addAttachmentRow();
  $('[name="status"]').val("TO_DO").trigger("change");
  modalUtils.open("selfTaskModal");
}

// --------------------------------------------
// SAVE OR UPDATE SELF TASK / REMINDER
// --------------------------------------------
async function saveSelfTask() {
  const form = document.getElementById("selfTaskForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formFields = Object.fromEntries(new FormData(form).entries());

  const taskData = {
    createdById: window.APP.EMPLOYEE_ID,
    reporterId: window.APP.EMPLOYEE_ID,
    isSelfTask: true,
    title: formFields.title || "",
    description: formFields.description || "",
    status: formFields.status || "TO_DO",
    reminderAt: formFields.reminderAt || null,
    reminderEnabled: formFields.status === "REMINDER",
  };

  const formData = new FormData();
  formData.append(
    "task",
    new Blob([JSON.stringify(taskData)], { type: "application/json" })
  );

  const attachmentRows = document.querySelectorAll(
    "#attachmentRows .attachment-row"
  );
  attachmentRows.forEach((row) => {
    const fileInput = row.querySelector('input[name="attachments"]');
    const descInput = row.querySelector('input[name="attachmentDescriptions"]');

    if (fileInput?.files?.length) {
      formData.append("attachments", fileInput.files[0]);
      formData.append("descriptions", descInput?.value?.trim() || "");
    }
  });

  if (Array.isArray(removedAttachmentIds) && removedAttachmentIds.length) {
    removedAttachmentIds.forEach((id) =>
      formData.append("removeAttachmentIds", id)
    );
  }

  try {
    loadingUtils.show();

    const url = editingTaskId
      ? `${window.APP.CONTEXT_PATH}/api/tasks/${editingTaskId}?organisationId=${currentOrganisationId}&employeeId=${currentEmployeeId}`
      : `${window.APP.CONTEXT_PATH}/api/tasks?organisationId=${currentOrganisationId}&reporterId=${currentEmployeeId}`;

    const method = editingTaskId ? "PUT" : "POST";

    const response = await fetch(url, {
      method,
      body: formData,
    });

    const result = await response.json();

    if (!response.ok) throw new Error(result?.message || "Failed to save task");

    if (typeof showToast === "function") {
      showToast("success", "Task saved successfully");
    }
    modalUtils.close("selfTaskModal");

    await loadSelfTasks();

    editingTaskId = null;
    removedAttachmentIds = [];
    existingAttachments = [];
    $("#attachmentRows").empty();
    addAttachmentRow();
    $("#newAttachmentsPreview").empty();
  } catch (error) {
    console.error("Error saving task:", error);
    if (typeof showToast === "function") {
      showToast("error", error.message || "Failed to save task");
    }
  } finally {
    loadingUtils.hide();
  }
}

// --------------------------------------------
// EDIT EXISTING TASK
// --------------------------------------------
async function editSelfTask(taskId) {
  try {
    editingTaskId = taskId;
    removedAttachmentIds = [];

    const res = await taskAPI.getById(taskId);
    const task = res?.data?.data || res?.data || res || {};

    modalUtils.resetForm("selfTaskModal");

    Object.keys(task).forEach((key) => {
      const input = $(`[name="${key}"]`);
      if (input.length) {
        const type = input.attr("type");
        if (type === "file") return;

        if (type === "datetime-local" && task[key]) {
          input.val(String(task[key]).slice(0, 16));
        } else if (input.is("select")) {
          input.val(task[key]);
        } else {
          input.val(task[key] ?? "");
        }
      }
    });

    $("#taskStatusSelect").trigger("change");
    if (task.reminderAt) {
      $('[name="reminderAt"]').val(String(task.reminderAt).slice(0, 16));
    }

    $("#currentAttachment").html(
      Array.isArray(task.attachments) && task.attachments.length
        ? task.attachments
            .map((a) => `<div>${escapeHtml(a.filename || a.fileName || "")}</div>`)
            .join("")
        : ""
    );

    const attachRes = await taskAPI.getAttachments(taskId);
    existingAttachments = attachRes?.data || attachRes || [];
    renderExistingAttachments(existingAttachments);

    $("#attachmentRows").empty();
    addAttachmentRow();
    $("#newAttachmentsPreview").empty();

    $("#selfTaskModalTitle").text("Edit Task / Reminder");
    modalUtils.open("selfTaskModal");
  } catch (error) {
    console.error("Edit task error:", error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load task details");
    }
  }
}

// --------------------------------------------
// RENDER EXISTING ATTACHMENTS
// --------------------------------------------
function renderExistingAttachments(attachments) {
  const container = $("#existingAttachments");
  container.empty();

  if (!attachments.length) {
    container.html('<p class="form-text mb-0">No attachments yet.</p>');
    return;
  }

  const html = attachments
    .map(
      (a) => `
      <div class="attachment-item wk-file">
        <span class="wk-file-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
        <div class="wk-file-main">
          <a href="${resolveAttachmentHref(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="wk-file-name">${escapeHtml(a.fileName)}</a>
        </div>
        <button type="button" class="wk-icon-btn is-danger" onclick="removeAttachment(${a.id})" title="Remove attachment" aria-label="Remove ${escapeHtml(a.fileName)}">
          <i class="fas fa-xmark"></i>
        </button>
      </div>
    `
    )
    .join("");

  container.html(html);
}

function removeAttachment(id) {
  removedAttachmentIds.push(id);
  $(`button[onclick="removeAttachment(${id})"]`)
    .closest(".attachment-item")
    .remove();
}

// --------------------------------------------
// DELETE TASK
// --------------------------------------------
async function deleteSelfTask(id) {
  modalUtils.confirm(
    "Delete Task",
    "Are you sure you want to delete this task?",
    async () => {
      try {
        await taskAPI.delete(id);
        if (typeof showToast === "function") {
          showToast("success", "Task deleted successfully");
        }
        loadSelfTasks();
      } catch (error) {
        if (typeof showToast === "function") {
          showToast("error", "Failed to delete task");
        }
      }
    }
  );
}

function addAttachmentRow() {
  $("#attachmentRows").append(`
    <div class="attachment-row d-flex flex-column flex-sm-row align-items-sm-center gap-2 mb-2">
      <input type="file" class="form-control" name="attachments">
      <input type="text" class="form-control" name="attachmentDescriptions"
             placeholder="Add note or description (optional)">
      <button type="button" class="wk-icon-btn is-danger flex-shrink-0"
              onclick="$(this).closest('.attachment-row').remove()" title="Remove row" aria-label="Remove attachment row">
        <i class="fas fa-xmark"></i>
      </button>
    </div>
  `);
}

// ============================================================
// SUBORDINATE TASKS SECTION
// ============================================================
async function loadSubordinateTasks() {
  try {
    if (!$("#subTaskDateFilter").val()) {
      $("#subTaskDateFilter").val(new Date().toISOString().split("T")[0]);
    }
    if (!$("#subTaskDateFilterEnd").val()) {
      $("#subTaskDateFilterEnd").val(new Date().toISOString().split("T")[0]);
    }
    const startDate = $("#subTaskDateFilter").val();
    const endDate = $("#subTaskDateFilterEnd").val();

    const res = await taskAPI.getSubordinateTasks(
      window.APP.EMPLOYEE_ID,
      startDate,
      endDate
    );
    const data = res?.data || res;
    subordinateTasks = Array.isArray(data) ? data : [];

    if (subordinateTasks.length > 0) {
      $("#subordinateTasksSection").show();
      await populateEmployeeFilter();
      filteredSubordinateTasks = [...subordinateTasks];
      renderSubordinateTasks(filteredSubordinateTasks);
    } else {
      try {
        const subCheck = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
        const subs = subCheck?.data || subCheck;
        if (Array.isArray(subs) && subs.length > 0) {
          $("#subordinateTasksSection").show();
          renderSubordinateTasks([]);
        }
      } catch {
        // No subordinates — hide the section
      }
    }
  } catch (error) {
    console.error("Failed to load subordinate tasks", error);
  }
}

async function populateEmployeeFilter() {
  const select = $("#subTaskEmployeeFilter");
  select.find("option:not(:first)").remove();

  try {
    const res = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
    const subordinates = res?.data || res || [];

    subordinates.forEach((emp) => {
      select.append(`<option value="${emp.id}">${escapeHtml(emp.fullName)}</option>`);
    });
  } catch (err) {
    console.error("Failed to populate employee filter", err);
  }
}

function filterSubordinateTasks() {
  const searchTerm = ($("#subTaskSearch").val() || "").toLowerCase().trim();
  const statusFilter = $("#subTaskStatusFilter").val();
  const employeeFilter = $("#subTaskEmployeeFilter").val();

  filteredSubordinateTasks = subordinateTasks.filter((task) => {
    if (searchTerm) {
      const matchesSearch =
        (task.title || "").toLowerCase().includes(searchTerm) ||
        (task.description || "").toLowerCase().includes(searchTerm) ||
        (task.createdByName || "").toLowerCase().includes(searchTerm) ||
        (task.assigneeName || "").toLowerCase().includes(searchTerm) ||
        (task.reporterName || "").toLowerCase().includes(searchTerm);
      if (!matchesSearch) return false;
    }

    if (statusFilter && task.status !== statusFilter) return false;

    if (employeeFilter) {
      const empId = parseInt(employeeFilter, 10);
      if (
        task.createdById !== empId &&
        task.assigneeId !== empId &&
        task.reporterId !== empId
      ) {
        return false;
      }
    }

    return true;
  });

  renderSubordinateTasks(filteredSubordinateTasks);
}

function renderSubordinateTasks(tasks) {
  const tbody = $("#subordinateTasksTable tbody");

  if (!tasks || !tasks.length) {
    tbody.html(`
      <tr>
        <td colspan="7" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-users" aria-hidden="true"></i></span>
            <div class="wk-empty-title">No team tasks in this window</div>
            <p class="wk-empty-text">Try widening the date range, or clear the status and employee filters.</p>
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const html = tasks
    .map((task) => {
      const employeeName =
        task.createdByName || task.assigneeName || task.reporterName || "Unknown";
      const initials = String(employeeName)
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part.charAt(0))
        .join("")
        .toUpperCase();

      const typeChip = task.isSelfTask
        ? '<span class="wk-chip wk-chip--muted">Self task</span>'
        : task.projectName
        ? `<span class="wk-chip wk-chip--open" title="${escapeHtml(task.projectName)}">${escapeHtml(task.projectName)}</span>`
        : '<span class="wk-chip wk-chip--muted">General</span>';

      return `
        <tr>
          <td>
            <div class="wk-identity">
              <span class="wk-identity-icon"><i class="fas fa-list-check" aria-hidden="true"></i></span>
              <div class="wk-identity-main">
                <span class="wk-identity-title">${escapeHtml(task.title)}</span>
                ${task.description ? `<div class="wk-identity-sub">${escapeHtml(task.description)}</div>` : ""}
              </div>
            </div>
          </td>
          <td>
            <span class="wk-person">
              <span class="wk-avatar">${escapeHtml(initials || "?")}</span>
              <span class="wk-person-name">${escapeHtml(employeeName)}</span>
            </span>
          </td>
          <td>${getStatusBadge(task.status)}</td>
          <td>${typeChip}</td>
          <td class="is-num">${
            task.reminderAt
              ? `<span class="wk-meta-item"><i class="fas fa-bell" aria-hidden="true"></i>${formatDateTime(task.reminderAt)}</span>`
              : '<span class="wk-text-muted">—</span>'
          }</td>
          <td class="is-num">${formatDate(task.createdAt)}</td>
          <td class="is-actions">
            <div class="wk-table-actions">
              <button type="button" class="wk-icon-btn is-primary" onclick="viewSubordinateTaskDetail(${task.id})" title="View details" aria-label="View ${escapeHtml(task.title)}">
                <i class="fas fa-eye"></i>
              </button>
            </div>
          </td>
        </tr>
      `;
    })
    .join("");

  tbody.html(html);
}

async function viewSubordinateTaskDetail(taskId) {
  const modal = new bootstrap.Modal(document.getElementById("subTaskDetailModal"));
  const body = $("#subTaskDetailBody");

  body.html(`
    <div class="text-center py-5">
      <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
    </div>
  `);
  modal.show();

  try {
    const res = await taskAPI.getById(taskId);
    const task = res?.data?.data || res?.data || res;

    $("#subTaskDetailTitle").text(task.title || "Task Details");
    $("#subTaskDetailLink").attr(
      "href",
      `${window.APP.CONTEXT_PATH}/work/tasks/${taskId}`
    );

    body.html(buildSubTaskDetailHtml(task));

    try {
      const attachRes = await taskAPI.getAttachments(taskId);
      const attachments = attachRes?.data || attachRes || [];
      renderSubTaskAttachments(attachments);
    } catch {
      $("#subTaskAttachmentsList").html(
        '<p class="text-muted small mb-0">Could not load attachments.</p>'
      );
    }

    try {
      const actRes = await taskAPI.getActivities(taskId);
      const activities = actRes?.data || actRes || [];
      renderSubTaskActivities(activities);
    } catch {
      $("#subTaskActivityLog").html(
        '<p class="text-muted small mb-0">Could not load activity log.</p>'
      );
    }
  } catch (error) {
    console.error("Failed to load task details:", error);
    body.html(`
      <div class="text-center text-danger py-5">
        <i class="fas fa-exclamation-triangle fa-2x mb-2 d-block"></i>
        <p class="small mb-0">Failed to load task details</p>
      </div>
    `);
  }
}

function buildSubTaskDetailHtml(task) {
  const people = [
    ["Created by", task.createdByName],
    ["Reporter", task.reporterName],
    ["Assignee", task.assigneeName],
  ];

  return `
    <div class="wk-detail-summary">
      <div class="wk-summary-box">
        <span class="wk-summary-label">Status</span>
        ${getStatusBadge(task.status)}
      </div>
      <div class="wk-summary-box">
        <span class="wk-summary-label">Context</span>
        <div class="wk-chip-row">
          ${task.isSelfTask ? '<span class="wk-chip wk-chip--muted">Self task</span>' : ""}
          ${
            task.projectName
              ? `<span class="wk-chip wk-chip--open">${escapeHtml(task.projectName)}</span>`
              : ""
          }
          ${
            task.ticketTitle
              ? `<span class="wk-chip wk-chip--warning">Ticket: ${escapeHtml(task.ticketTitle)}</span>`
              : ""
          }
          ${
            !task.isSelfTask && !task.projectName && !task.ticketTitle
              ? '<span class="wk-chip wk-chip--muted">General</span>'
              : ""
          }
        </div>
      </div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-align-left" aria-hidden="true"></i> Description</div>
      <div class="wk-prose">${
        task.description ? escapeHtml(task.description) : '<span class="wk-text-muted">No description provided.</span>'
      }</div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-users" aria-hidden="true"></i> People</div>
      <dl class="wk-facts wk-facts--3">
        ${people
          .map(
            ([label, value]) => `
          <div class="wk-fact">
            <dt>${label}</dt>
            <dd>${escapeHtml(value || "—")}</dd>
          </div>`,
          )
          .join("")}
      </dl>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-clock" aria-hidden="true"></i> Timeline</div>
      <dl class="wk-facts wk-facts--3">
        <div class="wk-fact">
          <dt>Created</dt>
          <dd>${formatDateTime(task.createdAt)}</dd>
        </div>
        <div class="wk-fact">
          <dt>Updated</dt>
          <dd>${task.updatedAt ? formatDateTime(task.updatedAt) : "—"}</dd>
        </div>
        <div class="wk-fact">
          <dt>Reminder</dt>
          <dd>${task.reminderAt ? formatDateTime(task.reminderAt) : "—"}</dd>
        </div>
      </dl>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-paperclip" aria-hidden="true"></i> Attachments</div>
      <div id="subTaskAttachmentsList">
        <div class="text-center py-2">
          <div class="spinner-border spinner-border-sm" role="status"></div>
        </div>
      </div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-clock-rotate-left" aria-hidden="true"></i> Activity log</div>
      <div id="subTaskActivityLog" style="max-height: 220px; overflow-y: auto;">
        <div class="text-center py-2">
          <div class="spinner-border spinner-border-sm" role="status"></div>
        </div>
      </div>
    </div>
  `;
}

function renderSubTaskAttachments(attachments) {
  const container = $("#subTaskAttachmentsList");

  if (!attachments || !attachments.length) {
    container.html('<p class="text-muted small mb-0">No attachments.</p>');
    return;
  }

  const html = attachments
    .map(
      (a) => `
      <div class="wk-file">
        <span class="wk-file-icon"><i class="fas fa-file" aria-hidden="true"></i></span>
        <div class="wk-file-main">
          <a href="${resolveAttachmentHref(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="wk-file-name">${escapeHtml(a.fileName)}</a>
          ${a.description ? `<div class="wk-file-desc">${escapeHtml(a.description)}</div>` : ""}
          <div class="wk-file-meta">${a.fileSizeKB ? `${Math.round(a.fileSizeKB)} KB` : "Attachment"}</div>
        </div>
      </div>
    `
    )
    .join("");

  container.html(html);
}

function renderSubTaskActivities(activities) {
  const container = $("#subTaskActivityLog");

  if (!activities || !activities.length) {
    container.html('<p class="text-muted small mb-0">No activity yet.</p>');
    return;
  }

  const icons = {
    TASK_CREATED: "plus-circle",
    TASK_UPDATED: "edit",
    STATUS_CHANGED: "exchange-alt",
    ATTACHMENT_UPLOADED: "paperclip",
    ATTACHMENT_REMOVED: "times-circle",
    REMINDER_SET: "bell",
    REMINDER_TOGGLE: "bell-slash",
    COMMENT: "comment",
  };

  const html = activities
    .map(
      (a) => `
      <div class="wk-timeline-item">
        <div class="wk-timeline-title">${escapeHtml(a.employeeName || "System")} · ${escapeHtml(
          (a.activityType || "").replace(/_/g, " ").toLowerCase()
        )}</div>
        ${
          a.oldValue && a.newValue
            ? `<div class="wk-timeline-text">${escapeHtml(a.oldValue)} → ${escapeHtml(a.newValue)}</div>`
            : a.newValue
            ? `<div class="wk-timeline-text">${escapeHtml(a.newValue)}</div>`
            : ""
        }
        <div class="wk-timeline-time">${formatDateTime(a.createdAt)}</div>
      </div>
    `
    )
    .join("");

  container.html(`<ul class="wk-timeline">${html}</ul>`);
}