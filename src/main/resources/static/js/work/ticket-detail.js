let ticketId =
  window.ticketId || document.getElementById("taskTicketId")?.value || null;

let ticketData = null;
let allEmployees = [];
let editingTaskId = null;
let existingAttachments = [];
let removedAttachmentIds = [];

$(document).ready(async function () {
  await loadTicketDetails();
  await loadEmployees();
});

async function loadTicketDetails() {
  try {
    const res = await ticketAPI.getById(
      ticketId,
      window.APP.ORG_ID,
      window.APP.EMPLOYEE_ID,
    );
    ticketData = res;

    console.log(res);

    $("#ticketTitle").text(ticketData.title);
    $("#ticketDescription").text(ticketData.description || "-").css("white-space", "pre-wrap");
    $("#ticketProject").text(ticketData.projectName || "-");
    $("#ticketStartDate").text(ticketData.startDate || "-");
    $("#ticketEndDate").text(ticketData.endDate || "-");
    $("#ticketCreatedBy").text(ticketData.createdByName || "-");
    $("#ticketAssignees").text(
      (ticketData.assigneeNames || []).join(", ") || "-",
    );
    $("#ticketStatusBadge").html(getStatusBadge(ticketData.status));

    renderTasks(ticketData.tasks || []);
    await loadTicketAttachments(ticketId);
    await loadTicketActivity(ticketId);
  } catch (err) {
    console.error(err);
    showToast("error", "Failed to load ticket details");
  }
}

// ============================================================
// TASKS
// ============================================================
async function loadEmployees() {
  try {
    allEmployees = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
    const options = allEmployees
      .map(
        (e) => `<option value="${e.id}">${e.firstName} ${e.lastName}</option>`,
      )
      .join("");
    $('#taskForm [name="assigneeId"]').html(options);
  } catch (err) {
    console.error(err);
  }
}

function renderTasks(tasks) {
  const tbody = $("#tasksTable tbody");
  if (!tasks.length) {
    tbody.html(
      '<tr><td colspan="7" class="is-flush"><div class="wk-empty" style="padding: 12px 8px;"><span class="wk-empty-icon"><i class="fas fa-tasks" aria-hidden="true"></i></span><div class="wk-empty-title">No tasks yet</div><p class="wk-empty-text">Work updates for this ticket will appear here.</p></div></td></tr>',
    );
    return;
  }

  const html = tasks
    .map(
      (t) => `
    <tr>
      <td>
        <a href="${window.APP.CONTEXT_PATH}/work/tasks/${t.id}" class="wk-identity-title">${t.title}</a>
      </td>
      <td>${getTaskStatusBadge(t.status)}</td>
      <td>${getPriorityBadge(t.priority)}</td>
      <td class="wk-text-muted small">${t.assigneeName || "-"}</td>
      <td class="is-num">${t.reminderEnabled ? formatDateTime(t.reminderAt) : "-"}</td>
      <td class="is-actions">
        <div class="wk-table-actions">
          <button class="wk-icon-btn is-primary" onclick="editTask(${t.id})" title="Edit task" aria-label="Edit ${t.title}">
            <i class="fas fa-pen"></i>
          </button>
          <button class="wk-icon-btn is-danger" onclick="deleteTask(${t.id})" title="Delete task" aria-label="Delete ${t.title}">
            <i class="fas fa-trash"></i>
          </button>
        </div>
      </td>
    </tr>
  `,
    )
    .join("");
  tbody.html(html);
}

function openTaskModal() {
  editingTaskId = null;
  $("#taskModalTitle").text("Add Task");
  $("#taskForm")[0].reset();
  $("#taskTicketId").val(ticketId);
  modalUtils.open("taskModal");
}

async function editTask(id) {
  try {
    const res = await taskAPI.getById(id);
    const t = res.data;
    editingTaskId = id;

    $("#taskModalTitle").text("Edit Task");
    Object.entries(t).forEach(([k, v]) => {
      const el = $(`#taskForm [name="${k}"]`);
      if (el.length) {
        if (el.attr("type") === "datetime-local" && v)
          el.val(v.replace(" ", "T"));
        else el.val(v);
      }
    });
    modalUtils.open("taskModal");
  } catch (err) {
    console.error(err);
    showToast("error", "Failed to load task");
  }
}

async function saveTicketWorkUpdate() {
  const form = document.getElementById("taskForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formFields = Object.fromEntries(new FormData(form).entries());

  // 1️⃣ Build base task object
  const taskData = {
    ticketId: ticketId,
    title: formFields.title || "",
    description: formFields.description || "",
    status: "DONE", // work update is inherently done
    isSelfTask: false,
    priority: "MEDIUM",
    reporterId: ticketData.createdById, // ticket creator (manager/team lead)
    createdById: window.APP.EMPLOYEE_ID, // current logged-in employee
    createdAt: getLocalDateTime(),
    updatedAt: getLocalDateTime(),
  };

  // 2️⃣ Prepare multipart form
  const formData = new FormData();
  formData.append(
    "task",
    new Blob([JSON.stringify(taskData)], { type: "application/json" }),
  );

  // 3️⃣ Add attachments
  const attachmentRows = document.querySelectorAll(
    "#attachmentRows .attachment-row",
  );
  attachmentRows.forEach((row) => {
    const fileInput = row.querySelector('input[name="attachments"]');
    const descInput = row.querySelector('input[name="attachmentDescriptions"]');
    if (fileInput?.files.length) {
      formData.append("attachments", fileInput.files[0]);
      formData.append("descriptions", descInput?.value?.trim() || "");
    }
  });

  try {
    loadingUtils.show();

    const url = editingTaskId
      ? `${window.APP.CONTEXT_PATH}/api/tasks/${editingTaskId}?organisationId=${window.APP.ORG_ID}&employeeId=${window.APP.EMPLOYEE_ID}`
      : `${window.APP.CONTEXT_PATH}/api/tasks?organisationId=${window.APP.ORG_ID}&reporterId=${ticketData.createdById}`;

    const method = editingTaskId ? "PUT" : "POST";

    const response = await fetch(url, { method, body: formData });
    const result = await response.json();

    if (!response.ok)
      throw new Error(result?.message || "Failed to save work update");

    showToast("success", "Work update saved successfully");
    modalUtils.close("taskModal");

    // Refresh ticket detail to show latest updates
    await loadTicketDetails();

    // Reset
    editingTaskId = null;
    $("#attachmentRows").empty();
    addAttachmentRow();
  } catch (error) {
    console.error("Error saving work update:", error);
    showToast("error", error.message || "Failed to save update");
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// EDIT WORK UPDATE
// ============================================================
async function editTicketWorkUpdate(id) {
  try {
    loadingUtils.show();
    editingTaskId = id;

    const t = await taskAPI.getById(id);

    // Fill modal fields
    $("#taskModalTitle").text("Edit Work Update");
    $('#taskForm [name="title"]').val(t.title || "");
    $('#taskForm [name="description"]').val(t.description || "");
    $("#taskTicketId").val(t.ticketId);


    // Load existing attachments
    await loadExistingAttachments(t.attachments || []);

    modalUtils.open("taskModal");
  } catch (err) {
    console.error("Error loading task for edit:", err);
    showToast("error", "Failed to load work update");
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// LOAD EXISTING ATTACHMENTS IN EDIT MODE
// ============================================================
async function loadExistingAttachments(attachments) {
  existingAttachments = attachments || [];
  removedAttachmentIds = [];
  const container = $("#attachmentRows");
  container.empty();

  if (!attachments.length) {
    addAttachmentRow();
    return;
  }

  attachments.forEach((att) => {
    container.append(`
      <div class="wk-file">
        <span class="wk-file-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
        <div class="wk-file-main">
          <a href="${att.fileUrl}" target="_blank" rel="noopener noreferrer" class="wk-file-name" style="text-decoration: none;">${att.fileName}</a>
          ${att.fileSizeKB?.toFixed(1) ? `<div class="wk-file-meta">${att.fileSizeKB.toFixed(1)} KB</div>` : ""}
          ${att.description ? `<div class="wk-file-desc">${att.description}</div>` : ""}
        </div>
        <button type="button" class="wk-icon-btn is-danger" onclick="removeExistingAttachment(${att.id}, this)" title="Remove attachment" aria-label="Remove ${att.fileName}">
          <i class="fas fa-xmark"></i>
        </button>
      </div>
    `);
  });

  // Add new attachment option
  container.append(`
    <div class="text-end mt-2">
      <button type="button" class="btn btn-sm btn-outline-secondary" onclick="addAttachmentRow()">
        <i class="fas fa-plus me-1"></i> Add New Attachment
      </button>
    </div>
  `);
}

// ============================================================
// REMOVE EXISTING ATTACHMENT (MARK FOR DELETE)
// ============================================================
function removeExistingAttachment(id, btn) {
  removedAttachmentIds.push(id);
  $(btn).closest(".wk-file").remove();
}

// ============================================================
// ADD NEW ATTACHMENT ROW (FOR UPLOAD)
// ============================================================
function addAttachmentRow() {
  $("#attachmentRows").append(`
    <div class="attachment-row d-flex align-items-center gap-2 mb-2">
      <input type="file" class="form-control me-2" name="attachments">
      <input type="text" class="form-control" name="attachmentDescriptions" placeholder="Add note or description (optional)">
      <button type="button" class="wk-icon-btn is-danger flex-shrink-0" onclick="$(this).parent().remove()" title="Remove row" aria-label="Remove attachment row">
        <i class="fas fa-xmark"></i>
      </button>
    </div>
  `);
}

function renderTasks(tasks) {
  const tbody = $("#tasksTable tbody");
  if (!tasks.length) {
    tbody.html(
      '<tr><td colspan="6" class="is-flush"><div class="wk-empty" style="padding: 12px 8px;"><span class="wk-empty-icon"><i class="fas fa-tasks" aria-hidden="true"></i></span><div class="wk-empty-title">No work updates yet</div><p class="wk-empty-text">Add a work update to record progress on this ticket.</p></div></td></tr>',
    );
    return;
  }

  const html = tasks
    .map(
      (t) => `
    <tr>
      <td>
        <span class="wk-identity-title">${t.title}</span>
      </td>
      <td class="wk-text-muted small">
        <div class="wk-identity-sub" style="font-size: 11px;">${t.description || "-"}</div>
      </td>
      <td class="wk-text-muted small">${t.createdByName || "-"}</td>
      <td class="is-num">${formatDateTime(t.createdAt)}</td>
      <td class="is-num wk-mono">${t.attachments?.length ? `${t.attachments.length} file(s)` : "-"}</td>
      <td class="is-actions">
        <div class="wk-table-actions">
          <button class="wk-icon-btn is-warning" onclick="editTicketWorkUpdate(${t.id})" title="Edit work update" aria-label="Edit ${t.title}">
            <i class="fas fa-pen"></i>
          </button>
          <button class="wk-icon-btn is-danger" onclick="deleteTask(${t.id})" title="Delete work update" aria-label="Delete ${t.title}">
            <i class="fas fa-trash"></i>
          </button>
        </div>
      </td>
    </tr>
  `,
    )
    .join("");

  tbody.html(html);
}

async function deleteTask(id) {
  modalUtils.confirm("Delete Task", "Are you sure?", async () => {
    try {
      await taskAPI.delete(id);
      showToast("success", "Task deleted");
      await loadTicketDetails();
    } catch (err) {
      showToast("error", "Failed to delete task");
    }
  });
}

// ============================================================
// ATTACHMENTS & ACTIVITY
// ============================================================

async function loadTicketAttachments(ticketId) {
  try {
    const attachments = await ticketAPI.getAttachments(ticketId);
    const list = $("#ticketAttachmentsList");

    console.log("attachment ", attachments);
    if (!attachments.length) {
      list.html('<div class="wk-empty" style="padding: 10px 8px;"><span class="wk-empty-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span><div class="wk-empty-title">No attachments yet</div><p class="wk-empty-text">Files attached to this ticket appear here.</p></div>');
      return;
    }

    const html = attachments
      .map(
        (a) => `
        <div class="wk-file">
          <span class="wk-file-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
          <div class="wk-file-main">
            <a href="${a.fileUrl}" target="_blank" rel="noopener noreferrer" class="wk-file-name" style="text-decoration: none;">${a.fileName}</a>
            <div class="wk-file-meta">${a.fileSizeKB?.toFixed(1) ? `${a.fileSizeKB.toFixed(1)} KB · ` : ""}by ${a.uploadedByName || "N/A"} on ${formatDateTime(a.uploadedAt)}</div>
          </div>
        </div>
      `,
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketAttachmentsList").html(
      '<div class="wk-empty" style="padding: 10px 8px;"><div class="wk-empty-title wk-text-danger">Failed to load attachments</div></div>',
    );
  }
}

async function loadTicketActivity(ticketId) {
  try {
    const activities = await ticketAPI.getActivities(ticketId);
    const list = $("#ticketActivityList");

    if (!activities.length) {
      list.html(
        '<li class="wk-empty"><div class="wk-empty-title">No activity yet</div><p class="wk-empty-text">Changes to this ticket will be recorded here.</p></li>',
      );
      return;
    }

    const html = activities
      .map(
        (a) => `
        <li class="wk-timeline-item">
          <div class="wk-timeline-title">${a.employeeName}</div>
          <div class="wk-timeline-text">${a.activityType}: ${a.description || ""}</div>
          <div class="wk-timeline-time">${formatDateTime(a.createdAt)}</div>
        </li>
      `,
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketActivityList").html(
      '<li class="small wk-text-danger py-3">Failed to load activities</li>',
    );
  }
}


function formatDateTime(isoString) {
  if (!isoString) return "-";
  const date = new Date(isoString);
  return date.toLocaleString("en-IN", {
    day: "2-digit",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
  });
}


// local date time
function getLocalDateTime() {
  const now = new Date();
  const offset = now.getTimezoneOffset() * 60000;
  return new Date(now - offset).toISOString().slice(0, 19);
}