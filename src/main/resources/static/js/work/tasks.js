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
        <td colspan="5" class="text-center text-muted py-5">
          <i class="fas fa-tasks fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No personal tasks found</span>
        </td>
      </tr>
    `);
    return;
  }

  const html = tasks
    .map(
      (task) => `
      <tr>
        <td class="ps-4">
          <div class="fw-semibold text-slate-900">${escapeHtml(task.title)}</div>
          ${
            task.description
              ? `<div class="small text-muted text-truncate" style="max-width: 360px;">${escapeHtml(
                  task.description
                )}</div>`
              : ""
          }
        </td>
        <td>${getStatusBadge(task.status)}</td>
        <td class="text-muted small tabular-nums">
          ${
            task.reminderAt
              ? `<i class="fas fa-bell text-warning me-1"></i>${formatDateTime(task.reminderAt)}`
              : '<span class="text-muted">-</span>'
          }
        </td>
        <td class="text-muted small tabular-nums">${formatDate(task.createdAt)}</td>
        <td class="pe-4 text-end">
          <div class="btn-group btn-group-sm">
            <button type="button" class="btn btn-light text-warning" onclick="editSelfTask(${task.id})" title="Edit Task">
              <i class="fas fa-edit"></i>
            </button>
            <button type="button" class="btn btn-light text-danger" onclick="deleteSelfTask(${task.id})" title="Delete Task">
              <i class="fas fa-trash"></i>
            </button>
          </div>
        </td>
      </tr>
    `
    )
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
    container.html('<p class="text-muted small mb-0">No attachments yet.</p>');
    return;
  }

  const html = attachments
    .map(
      (a) => `
      <div class="attachment-item d-flex justify-content-between align-items-center border rounded-3 p-2 mb-2 bg-slate-50">
        <a href="${resolveAttachmentHref(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="small fw-semibold text-decoration-none text-truncate">
          <i class="fas fa-paperclip me-2 text-primary"></i>${escapeHtml(a.fileName)}
        </a>
        <button type="button" class="btn btn-sm btn-light text-danger" onclick="removeAttachment(${a.id})" title="Remove Attachment">
          <i class="fas fa-times"></i>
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
      <button type="button" class="btn btn-sm btn-light text-danger"
              onclick="$(this).closest('.attachment-row').remove()" title="Remove Row">
        <i class="fas fa-times"></i>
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
        <td colspan="7" class="text-center text-muted py-5">
          <i class="fas fa-clipboard-list fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No subordinate tasks found</span>
        </td>
      </tr>
    `);
    return;
  }

  const html = tasks
    .map((task) => {
      const employeeName =
        task.createdByName || task.assigneeName || task.reporterName || "Unknown";

      const typeLabel = task.isSelfTask
        ? '<span class="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25">Self Task</span>'
        : task.projectName
        ? `<span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25">${escapeHtml(
            task.projectName
          )}</span>`
        : '<span class="badge bg-info bg-opacity-10 text-info border border-info border-opacity-25">General</span>';

      const desc = task.description || "";
      const shortDesc = `${desc.substring(0, 80)}${desc.length > 80 ? "..." : ""}`;

      return `
        <tr>
          <td class="ps-4">
            <div class="fw-semibold text-slate-900">${escapeHtml(task.title)}</div>
            ${
              shortDesc
                ? `<small class="text-muted text-truncate d-block" style="max-width:300px;">${escapeHtml(
                    shortDesc
                  )}</small>`
                : ""
            }
          </td>
          <td class="text-slate-700 small">
            <div class="d-flex align-items-center">
              <i class="fas fa-user-circle text-muted me-2"></i>
              <span>${escapeHtml(employeeName)}</span>
            </div>
          </td>
          <td>${getStatusBadge(task.status)}</td>
          <td>${typeLabel}</td>
          <td class="text-muted small tabular-nums">
            ${
              task.reminderAt
                ? formatDateTime(task.reminderAt)
                : '<span class="text-muted">-</span>'
            }
          </td>
          <td class="text-muted small tabular-nums">${formatDate(task.createdAt)}</td>
          <td class="pe-4 text-end">
            <button type="button" class="btn btn-sm btn-light text-primary" onclick="viewSubordinateTaskDetail(${task.id})"
                    title="View Details">
              <i class="fas fa-eye"></i>
            </button>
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
  return `
    <div class="row g-4">
      <div class="col-md-6">
        <div class="border rounded-3 p-3 bg-white h-100">
          <h6 class="text-muted small text-uppercase fw-bold mb-2">
            <i class="fas fa-info-circle me-1"></i> Status &amp; Type
          </h6>
          <div class="mb-2">${getStatusBadge(task.status)}</div>
          <div class="d-flex flex-wrap gap-1">
            ${
              task.isSelfTask
                ? '<span class="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25">Self Task</span>'
                : ""
            }
            ${
              task.projectName
                ? `<span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25">${escapeHtml(
                    task.projectName
                  )}</span>`
                : ""
            }
            ${
              task.ticketTitle
                ? `<span class="badge bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25">Ticket: ${escapeHtml(
                    task.ticketTitle
                  )}</span>`
                : ""
            }
          </div>
        </div>
      </div>

      <div class="col-md-6">
        <div class="border rounded-3 p-3 bg-white h-100">
          <h6 class="text-muted small text-uppercase fw-bold mb-2">
            <i class="fas fa-users me-1"></i> People
          </h6>
          <div class="d-flex flex-column gap-1 small">
            <div><strong>Created By:</strong> ${escapeHtml(task.createdByName || "N/A")}</div>
            <div><strong>Reporter:</strong> ${escapeHtml(task.reporterName || "N/A")}</div>
            <div><strong>Assignee:</strong> ${escapeHtml(task.assigneeName || "Unassigned")}</div>
          </div>
        </div>
      </div>

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-align-left me-1"></i> Description
        </h6>
        <div class="border rounded-3 p-3 bg-white small" style="min-height: 60px;">
          ${
            task.description
              ? escapeHtml(task.description)
              : '<em class="text-muted">No description provided</em>'
          }
        </div>
      </div>

      <div class="col-md-4">
        <div class="small">
          <strong><i class="fas fa-calendar-plus me-1"></i> Created:</strong><br>
          <span class="tabular-nums">${formatDateTime(task.createdAt)}</span>
        </div>
      </div>
      <div class="col-md-4">
        <div class="small">
          <strong><i class="fas fa-calendar-check me-1"></i> Updated:</strong><br>
          <span class="tabular-nums">${
            task.updatedAt ? formatDateTime(task.updatedAt) : '<span class="text-muted">—</span>'
          }</span>
        </div>
      </div>
      ${
        task.reminderAt
          ? `
        <div class="col-md-4">
          <div class="small">
            <strong><i class="fas fa-bell me-1"></i> Reminder:</strong><br>
            <span class="tabular-nums">${formatDateTime(task.reminderAt)}</span>
          </div>
        </div>
      `
          : ""
      }

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-paperclip me-1"></i> Attachments
        </h6>
        <div id="subTaskAttachmentsList">
          <div class="text-center py-2">
            <div class="spinner-border spinner-border-sm text-primary"></div>
          </div>
        </div>
      </div>

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-history me-1"></i> Activity Log
        </h6>
        <div id="subTaskActivityLog" class="border rounded-3 p-3 bg-white" style="max-height: 200px; overflow-y: auto;">
          <div class="text-center py-2">
            <div class="spinner-border spinner-border-sm text-primary"></div>
          </div>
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
      <div class="d-flex align-items-center gap-2 mb-2 p-2 border rounded-3 bg-white">
        <i class="fas fa-file text-muted"></i>
        <div class="flex-grow-1 small min-w-0">
          <a href="${resolveAttachmentHref(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="fw-semibold text-decoration-none">
            ${escapeHtml(a.fileName)}
          </a>
          ${
            a.description
              ? `<div class="text-muted">${escapeHtml(a.description)}</div>`
              : ""
          }
        </div>
        ${
          a.fileSizeKB
            ? `<span class="text-muted small tabular-nums">${Math.round(a.fileSizeKB)} KB</span>`
            : ""
        }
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
      <div class="d-flex gap-2 mb-2 small">
        <div class="flex-shrink-0">
          <i class="fas fa-${icons[a.activityType] || "circle"} text-primary mt-1"></i>
        </div>
        <div class="flex-grow-1">
          <strong class="text-slate-900">${escapeHtml(a.employeeName || "System")}</strong>
          <span class="text-muted ms-1">${escapeHtml(
            (a.activityType || "").replace(/_/g, " ")
          )}</span>
          ${
            a.oldValue && a.newValue
              ? `<span class="text-muted">: ${escapeHtml(a.oldValue)} → ${escapeHtml(
                  a.newValue
                )}</span>`
              : !a.oldValue && a.newValue
              ? `<span class="text-muted">: ${escapeHtml(a.newValue)}</span>`
              : ""
          }
          <div class="text-muted" style="font-size: 0.75rem;">${formatDateTime(a.createdAt)}</div>
        </div>
      </div>
    `
    )
    .join("");

  container.html(html);
}