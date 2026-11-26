// task-detail.js
let currentTask = null;
const taskId = $("#currentTaskId").val();

$(document).ready(function () {
  loadTaskDetails();
  loadActivities();
  loadAttachments();
});

async function loadTaskDetails() {
  try {
    currentTask = await taskAPI.getById(taskId);
    renderTaskDetails(currentTask);
    renderQuickInfo(currentTask);
  } catch (error) {
    console.error("Failed to load task:", error);
    showToast("erro", "Failed to load task details");
  }
}

function renderTaskDetails(task) {
  console.log("task details", task);
  $("#taskTitle").html(`
        <i class="fas fa-tasks text-warning me-2"></i>${task.title}
    `);

  const html = `
        <dl class="wk-facts wk-facts--3">
            <div class="wk-fact">
                <dt>Status</dt>
                <dd>${getStatusBadge(task.status)}</dd>
            </div>
            <div class="wk-fact">
                <dt>Assigned to</dt>
                <dd>${task.assignedToName || "Unassigned"}</dd>
            </div>
            <div class="wk-fact">
                <dt>Due date</dt>
                <dd>${formatDate(task.dueDate)}</dd>
            </div>
            <div class="wk-fact">
                <dt>Estimated hours</dt>
                <dd>${task.estimatedHours || "N/A"}</dd>
            </div>
            <div class="wk-fact">
                <dt>Actual hours</dt>
                <dd>${task.actualHours || "N/A"}</dd>
            </div>
        </dl>

        <div class="wk-form-section" style="margin-top: 14px;">
            <div class="wk-form-section-title"><i class="fas fa-align-left" aria-hidden="true"></i> Description</div>
            <div class="wk-prose">${task.description || '<span class="wk-text-muted">No description provided.</span>'}</div>
        </div>
    `;

  $("#taskDetails").html(html);
}

function renderQuickInfo(task) {
  console.log("quick info of task", task);
  const progress =
    task.actualHours && task.estimatedHours
      ? Math.round((task.actualHours / task.estimatedHours) * 100)
      : 0;

  const html = `
        <div class="wk-progress-block">
            <div class="wk-progress-head">
                <span>Progress</span>
                <strong>${progress}%</strong>
            </div>
            <div class="wk-progress">
                <div class="wk-progress-bar" role="progressbar"
                     style="width: ${progress}%"
                     aria-valuenow="${progress}" aria-valuemin="0" aria-valuemax="100"></div>
            </div>
        </div>

        <dl class="wk-facts wk-facts--3">
            <div class="wk-fact">
                <dt>Created by</dt>
                <dd>${task.createdByName || "Unknown"}</dd>
            </div>
            <div class="wk-fact">
                <dt>Created date</dt>
                <dd>${formatDateTime(task.createdDate)}</dd>
            </div>
            ${
              task.updatedDate
                ? `
                <div class="wk-fact">
                    <dt>Last updated</dt>
                    <dd>${formatDateTime(task.updatedDate)}</dd>
                </div>
            `
                : ""
            }
        </dl>
    `;

  $("#quickInfo").html(html);
}

async function loadActivities() {
  try {
    const activities = await taskAPI.getActivities(taskId);
    renderActivities(activities);
  } catch (error) {
    console.error("Failed to load activities:", error);
    $("#activityLog").html(`
            <p class="text-muted text-center">Failed to load activity log</p>
        `);
  }
}

function renderActivities(activities) {
  if (activities.length === 0) {
    $("#activityLog").html(`
            <p class="text-muted text-center">No activity yet</p>
        `);
    return;
  }

  const html = activities
    .map(
      (activity) => `
        <div class="wk-timeline-item">
          <div class="wk-timeline-title">${activity.performedByName} · ${getActivityIcon(activity.activityType)}</div>
          <div class="wk-timeline-text">${activity.activityDescription}</div>
          <div class="wk-timeline-time">${formatDateTime(activity.activityDate)}</div>
        </div>
    `,
    )
    .join("");

  $("#activityLog").html(`<ul class="wk-timeline">${html}</ul>`);
}

async function loadAttachments() {
  try {
    const attachments = await taskAPI.getAttachments(taskId);
    renderAttachments(attachments);
  } catch (error) {
    console.error("Failed to load attachments:", error);
    $("#attachmentsList").html(`
            <div class="wk-empty" style="padding: 12px 8px;">
              <span class="wk-empty-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
              <div class="wk-empty-title">No attachments</div>
              <p class="wk-empty-text">Files attached to this task appear here.</p>
            </div>
        `);
  }
}

function renderAttachments(attachments) {
  if (attachments.length === 0) {
    $("#attachmentsList").html(`
            <div class="wk-empty" style="padding: 12px 8px;">
              <span class="wk-empty-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
              <div class="wk-empty-title">No attachments</div>
              <p class="wk-empty-text">Files attached to this task appear here.</p>
            </div>
        `);
    return;
  }

  const html = attachments
    .map(
      (att) => `
        <div class="wk-file">
          <span class="wk-file-icon"><i class="fas fa-file" aria-hidden="true"></i></span>
          <div class="wk-file-main">
            <a href="${att.fileUrl}" target="_blank" rel="noopener noreferrer" class="wk-file-name" style="text-decoration: none;">${att.fileName}</a>
            ${att.description ? `<div class="wk-file-desc">${att.description}</div>` : ""}
          </div>
        </div>
    `,
    )
    .join("");

  $("#attachmentsList").html(html);
}

function openAttachmentModal() {
  modalUtils.resetForm("attachmentModal");
  modalUtils.open("attachmentModal");
}

async function uploadAttachment() {
  const form = document.getElementById("attachmentForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formData = new FormData(form);

  try {
    loadingUtils.show();
    await taskAPI.addAttachment(taskId, formData);
    showToast("success", "Attachment uploaded successfully");
    modalUtils.close("attachmentModal");
    loadAttachments();
  } catch (error) {
    showToast("error", "Failed to upload attachment");
  } finally {
    loadingUtils.hide();
  }
}

function editCurrentTask() {
  window.location.href = `${window.APP.CONTEXT_PATH}/work/tasks?edit=${taskId}`;
}

function deleteCurrentTask() {
  modalUtils.confirm(
    "Delete Task",
    "Are you sure you want to delete this task? This action cannot be undone.",
    async () => {
      try {
        loadingUtils.show();
        await taskAPI.delete(taskId);
        showToast("success", "Task deleted successfully");
        window.location.href = `${window.APP.CONTEXT_PATH}/work/tasks`;
      } catch (error) {
        console.error("failed to delete task", error);
        showToast("error", "Failed to delete task");
        loadingUtils.hide();
      }
    },
  );
}

function getActivityIcon(type) {
  const icons = {
    CREATED: "plus-circle",
    UPDATED: "edit",
    STATUS_CHANGED: "exchange-alt",
    COMMENT: "comment",
    ATTACHMENT: "paperclip",
  };
  return icons[type] || "circle";
}
