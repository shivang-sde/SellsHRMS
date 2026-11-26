// project-details.js
// Full, production-ready file for Project Details page (attachments, tickets, members, drag-drop, etc.)

let projectId = window.projectId;
let projectData = null;
let allSubordinates = [];
let editingTicketId = null;

const currentEmployeeId =
  typeof employeeId !== "undefined" ? employeeId : window.APP?.EMPLOYEE_ID;
const currentOrganisationId =
  typeof organisationId !== "undefined" ? organisationId : window.APP?.ORG_ID;

$(document).ready(async function () {
  await loadProjectDetails();
  await loadSubordinates();
});

$(document).on("change", "#attachmentType", function () {
  const type = $(this).val();
  if (type === "FILE") {
    $("#fileInputContainer").show();
    $("#linkInputContainer").hide();
  } else {
    $("#fileInputContainer").hide();
    $("#linkInputContainer").show();
  }
});

$("#attachmentModal").on("shown.bs.modal", function () {
  $("#attachmentType").trigger("change");
});

// ============================================================
// PROJECT DETAILS LOADING
// ============================================================
async function loadProjectDetails() {
  try {
    loadingUtils.show();
    const res = await projectAPI.getById(projectId);
    projectData = res || {};
    const tickets = await ticketAPI.getByProject(projectId);
    projectData.tickets = tickets || [];

    // Render Project Info
    $("#projectName").text(projectData.name || "-");
    $("#projectDescription").text(projectData.description || "No project description provided.");
    $("#projectMethodology").text(projectData.methodology || "-");
    $("#projectType").text(projectData.projectType || "-");
    $("#projectPriority").text(projectData.priority || "-");
    $("#projectStartDate").text(formatDate(projectData.startDate));
    $("#projectEndDate").text(formatDate(projectData.endDate));
    $("#projectManager").text(projectData.projectManagerName || "-");
    $("#projectTeamLead").text(projectData.projectTeamLeadName || "-");
    $("#projectStatusBadge").html(getStatusBadge(projectData.status));

    renderMembers(projectData.members || []);
    renderTickets(projectData.tickets || []);
    await loadAttachments(window.projectId);

    const isManagerOrLead =
      String(currentEmployeeId) === String(projectData.createdById) ||
      String(currentEmployeeId) === String(projectData.projectManagerId) ||
      String(currentEmployeeId) === String(projectData.projectTeamLeadId);

    if (isManagerOrLead) {
      $("#createTicketBtn").show();
      $("#addMemberBtn").show();
    } else {
      $("#createTicketBtn").hide();
      $("#addMemberBtn").hide();
    }

    $("#createTicketBtn").off("click").on("click", openTicketModal);
  } catch (err) {
    console.error("Error loading project:", err);
    showToast("error", err.message || "Failed to load project details");
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// MEMBERS RENDERING & MANAGEMENT
// ============================================================
function renderMembers(members) {
  const tbody = $("#membersTable tbody");
  if (!members || !members.length) {
    tbody.html(
      '<tr><td colspan="3" class="text-center text-muted py-4 small">No members added yet</td></tr>'
    );
    return;
  }

  const isCreator = String(currentEmployeeId) === String(projectData.createdById);
  const isPM = String(currentEmployeeId) === String(projectData.projectManagerId);
  const isTL = String(currentEmployeeId) === String(projectData.projectTeamLeadId);

  const html = members
    .map((m) => {
      const targetId = String(m.employeeId);
      const isTargetCreator = targetId === String(projectData.createdById);
      const isTargetPM = targetId === String(projectData.projectManagerId);
      const isTargetTL = targetId === String(projectData.projectTeamLeadId);

      let canDelete = false;
      if (isCreator) {
        canDelete = !isTargetCreator;
      } else if (isPM) {
        canDelete = !isTargetCreator && !isTargetPM;
      } else if (isTL) {
        canDelete = !isTargetCreator && !isTargetPM && !isTargetTL;
      }

      return `
        <tr>
          <td>
            <span class="wk-person">
              <span class="wk-avatar">${escapeHtml(
                m.employeeName
                  .split(/\s+/)
                  .filter(Boolean)
                  .slice(0, 2)
                  .map((part) => part.charAt(0))
                  .join("")
                  .toUpperCase() || "?"
              )}</span>
              <span class="wk-person-name">${escapeHtml(m.employeeName)}</span>
            </span>
          </td>
          <td class="wk-text-muted small">${escapeHtml(m.departmentName || "-")}</td>
          <td class="is-actions">
            <div class="wk-table-actions">
              ${
                canDelete
                  ? `<button type="button" class="wk-icon-btn is-danger" onclick="removeMember(${m.employeeId})" title="Remove member" aria-label="Remove ${escapeHtml(m.employeeName)}">
                       <i class="fas fa-trash"></i>
                     </button>`
                  : ""
              }
            </div>
          </td>
        </tr>`;
    })
    .join("");

  tbody.html(html);
  const isAnyLead = isCreator || isPM || isTL;
  $("#addMemberBtn").toggle(isAnyLead).off("click").on("click", openAddMemberModal);
}

async function openAddMemberModal() {
  try {
    loadingUtils.show();
    const res = await employeeAPI.getSubordinates(currentEmployeeId, currentOrganisationId);
    const employees = res || [];
    const existingIds = (projectData.members || []).map((m) => m.employeeId);
    const available = employees.filter((e) => !existingIds.includes(e.id));

    if (!available.length) {
      showToast("info", "No new subordinates available to add.");
      return;
    }

    const options = available
      .map(
        (e) =>
          `<option value="${e.id}">${escapeHtml(e.fullName)} ${escapeHtml(
            e.employeeCode || ""
          )} (${escapeHtml(e.department || "N/A")})</option>`
      )
      .join("");
    $("#addMemberSelect").html(options);
    modalUtils.open("addMemberModal");
  } catch (err) {
    console.error("Failed to load subordinates:", err);
    showToast("error", "Failed to load employees list");
  } finally {
    loadingUtils.hide();
  }
}

async function saveMembers() {
  const selected = $("#addMemberSelect").val() || [];
  if (!selected.length) return showToast("warning", "Please select at least one employee.");

  try {
    loadingUtils.show();
    await apiClient.post(
      `/projects/${projectId}/members?organisationId=${currentOrganisationId}&employeeId=${currentEmployeeId}`,
      { employeeIds: selected.map(Number) }
    );
    showToast("success", "Members added successfully");
    modalUtils.close("addMemberModal");
    await loadProjectDetails();
    await loadSubordinates();
  } catch (err) {
    console.error("Error adding members:", err);
    showToast("error", "Failed to add members");
  } finally {
    loadingUtils.hide();
  }
}

async function removeMember(empId) {
  await modalUtils.confirm("Remove Member", "Are you sure you want to remove this member?", async () => {
    try {
      loadingUtils.show();
      if (!projectId || !currentOrganisationId || !currentEmployeeId) {
        throw new Error(
          `Missing IDs: Project:${projectId}, Org:${currentOrganisationId}, Emp:${currentEmployeeId}`
        );
      }

      const url = `/projects/${projectId}/members/${empId}?organisationId=${currentOrganisationId}&employeeId=${currentEmployeeId}`;
      await apiClient.delete(url);

      showToast("success", "Member removed successfully");
      await loadProjectDetails();
      await loadSubordinates();
    } catch (err) {
      console.error("Error removing member:", err);
      showToast(err.message || "Failed to remove member", "error");
    } finally {
      loadingUtils.hide();
    }
  });
}

// ============================================================
// TICKETS
// ============================================================
function renderTickets(tickets) {
  const tbody = $("#ticketsTable tbody");

  if (!projectData || !projectData.members) {
    console.warn("Attempted to render tickets before projectData was ready.");
    return;
  }

  if (!tickets || !tickets.length) {
    tbody.html(`
      <tr>
        <td colspan="6" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-ticket" aria-hidden="true"></i></span>
            <div class="wk-empty-title">No tickets found</div>
            <p class="wk-empty-text">Create a ticket to track work on this project.</p>
            ${
              $("#createTicketBtn").is(":visible")
                ? '<button type="button" class="wk-btn wk-btn-secondary" onclick="openTicketModal()"><i class="fas fa-plus"></i> New ticket</button>'
                : ""
            }
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const isManagerOrLead =
    String(currentEmployeeId) === String(projectData.createdById) ||
    String(currentEmployeeId) === String(projectData.projectManagerId) ||
    String(currentEmployeeId) === String(projectData.projectTeamLeadId);

  const html = tickets
    .map((t) => {
      const isUserMember = projectData.members.some(
        (m) => String(m.employeeId || m.id) === String(currentEmployeeId)
      );
      const isUnassigned = !t.assigneeIds || t.assigneeIds.length === 0;
      const canPick = !isManagerOrLead && isUnassigned && isUserMember;

      return `
        <tr>
          <td>
            <a href="${window.APP.CONTEXT_PATH}/work/tickets/${t.id}" class="wk-identity-title">${escapeHtml(t.title)}</a>
          </td>
          <td>${getStatusBadge(t.status)}</td>
          <td class="wk-text-muted small">${escapeHtml((t.assigneeNames || []).join(", ") || "-")}</td>
          <td class="is-num">${formatDate(t.startDate)}</td>
          <td class="is-num">${formatDate(t.endDate)}</td>
          <td class="is-actions">
            <div class="wk-table-actions">
              <button type="button" class="wk-icon-btn" onclick="ticketStatusModal(${t.id})" title="Update status" aria-label="Update status of ${escapeHtml(t.title)}">
                <i class="fas fa-tasks"></i>
              </button>
              ${
                isManagerOrLead
                  ? `
                    <button type="button" class="wk-icon-btn" onclick="editTicket(${t.id})" title="Edit ticket" aria-label="Edit ${escapeHtml(t.title)}">
                      <i class="fas fa-pen"></i>
                    </button>
                    <button type="button" class="wk-icon-btn is-danger" onclick="deleteTicket(${t.id})" title="Delete ticket" aria-label="Delete ${escapeHtml(t.title)}">
                      <i class="fas fa-trash"></i>
                    </button>`
                  : canPick
                  ? `<button type="button" class="wk-btn wk-btn-secondary wk-text-warning" onclick="pickTicket(${t.id})" title="Pick ticket" aria-label="Pick ${escapeHtml(t.title)}">
                       Pick
                     </button>`
                  : `<button type="button" class="wk-icon-btn is-primary" onclick="viewTicket(${t.id})" title="View ticket" aria-label="View ${escapeHtml(t.title)}">
                       <i class="fas fa-eye"></i>
                     </button>`
              }
            </div>
          </td>
        </tr>`;
    })
    .join("");

  tbody.html(html);
}

function openTicketModal() {
  editingTicketId = null;
  $("#ticketModalTitle").text("Create Ticket");
  $("#ticketForm")[0].reset();
  $("#ticketProjectId").val(projectId);
  modalUtils.open("ticketModal");
}

function ticketStatusModal(ticketId) {
  editingTicketId = ticketId;
  $("#ticketStatusModalTitle").text("Update Ticket Status");
  $("#ticketStatusForm")[0].reset();
  modalUtils.open("ticketStatusModal");
}

async function saveTicket() {
  const form = document.getElementById("ticketForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formData = new FormData(form);
  formData.delete("attachments");

  const data = Object.fromEntries(formData.entries());
  data.assigneeIds = $("#ticketAssigneesSelect").val()?.map(Number) || [];
  data.organisationId = currentOrganisationId;
  data.createdById = currentEmployeeId;
  data.projectId = projectId;

  try {
    loadingUtils.show();
    let created;
    if (editingTicketId) {
      await ticketAPI.update(editingTicketId, data);
      showToast("success", "Ticket updated successfully");
    } else {
      created = await ticketAPI.create(data);
      showToast("success", "Ticket created successfully");

      const filesInput = document.getElementById("ticketAttachments");
      const files = filesInput ? filesInput.files : null;
      if (files && files.length > 0 && created?.id) {
        await uploadTicketAttachments(created.id);
      }
    }
    modalUtils.close("ticketModal");
    await loadProjectDetails();
  } catch (err) {
    console.error(err);
    showToast("error", err.message || "Failed to save ticket");
  } finally {
    loadingUtils.hide();
  }
}

async function editTicket(id) {
  try {
    const t = await ticketAPI.getById(id);
    editingTicketId = id;

    $("#ticketModalTitle").text("Edit Ticket");
    $('#ticketForm [name="title"]').val(t.title);
    $('#ticketForm [name="description"]').val(t.description);
    $('#ticketForm [name="status"]').val(t.status);
    $('#ticketForm [name="startDate"]').val(t.startDate ? String(t.startDate).split("T")[0] : "");
    $('#ticketForm [name="endDate"]').val(t.endDate ? String(t.endDate).split("T")[0] : "");
    $("#ticketAssigneesSelect").val((t.assigneeIds || []).map(String));

    modalUtils.open("ticketModal");
  } catch (err) {
    console.error(err);
    showToast("error", "Failed to load ticket");
  }
}

function viewTicket(id) {
  window.location.href = `${window.APP.CONTEXT_PATH}/work/tickets/${id}`;
}

async function deleteTicket(id) {
  modalUtils.confirm("Delete Ticket", "Are you sure you want to delete this ticket?", async () => {
    try {
      loadingUtils.show();
      await ticketAPI.delete(id);
      showToast("success", "Ticket deleted successfully");
      await loadProjectDetails();
    } catch (err) {
      console.error(err);
      showToast("error", "Failed to delete ticket");
    } finally {
      loadingUtils.hide();
    }
  });
}

async function pickTicket(id) {
  try {
    const ticket = await ticketAPI.getById(id);
    const assigneeIds = ticket.assigneeIds || [];
    if (!assigneeIds.includes(currentEmployeeId)) assigneeIds.push(currentEmployeeId);

    await ticketAPI.update(id, {
      ...ticket,
      assigneeIds,
      organisationId: currentOrganisationId,
      employeeId: currentEmployeeId,
    });
    showToast("success", "You have picked this ticket");
    await loadProjectDetails();
  } catch (err) {
    console.error("Error picking ticket:", err);
    showToast("error", "Failed to pick this ticket");
  }
}

async function saveTicketStatus() {
  const status = $("#ticketStatusSelect").val();
  try {
    loadingUtils.show();
    await ticketAPI.updateStatus(editingTicketId, status);
    showToast("success", "Ticket status updated successfully");
    modalUtils.close("ticketStatusModal");
    await loadProjectDetails();
  } catch (err) {
    console.error(err);
    showToast("error", err.message || "Failed to update ticket status");
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// TICKET ATTACHMENTS
// ============================================================
async function uploadTicketAttachments(ticketId) {
  const files = $("#ticketAttachments")[0]?.files;
  if (!files || files.length === 0) {
    showToast("warning", "Please select at least one file.");
    return;
  }

  const formData = new FormData();
  for (let i = 0; i < files.length; i++) {
    formData.append("files", files[i]);
  }

  try {
    loadingUtils.show();
    await ticketAPI.addAttachments(ticketId, formData);
    showToast("success", "Attachments uploaded successfully");
  } catch (err) {
    console.error(err);
    showToast("error", "Failed to upload ticket attachments");
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// ATTACHMENTS (Files + Links)
// ============================================================
async function saveAttachment() {
  const title = $("#attachmentTitle").val().trim();
  const description = $("#attachmentDescription").val().trim();
  const type = $("#attachmentType").val();
  const files = $("#attachmentFiles")[0]?.files;
  const link = $("#attachmentUrl").val().trim();

  if (!title) return showToast("warning", "Please enter a title");

  const saveBtn = $("#saveAttachmentBtn");
  saveBtn.prop("disabled", true).text("Saving...");

  try {
    if (type === "FILE") {
      if (!files || files.length === 0) return showToast("warning", "Please select at least one file");
      await uploadAndSaveFiles(files, title, description, type);
      showToast("success", "File(s) uploaded successfully");
    } else {
      if (!link) return showToast("warning", "Please provide a valid link");
      const dto = { title, description, type, url: link };
      await projectAPI.addAttachment(projectId, dto);
      showToast("success", "Link added successfully");
    }

    $("#attachmentTitle, #attachmentDescription, #attachmentUrl, #attachmentFiles").val("");
    modalUtils.close("attachmentModal");
    await loadAttachments(projectId);
  } catch (err) {
    console.error(err);
    showToast("error", err.message || "Failed to save attachment");
  } finally {
    saveBtn.prop("disabled", false).text("Save");
  }
}

async function uploadAndSaveFiles(files, title, description, type) {
  const uploadedFiles = await fileAPI.upload(files, "projects", `project-${projectId}`);
  for (const file of uploadedFiles) {
    const dto = {
      title,
      description,
      type,
      url: file.fileUrl,
    };
    await apiClient.post(`/projects/${projectId}/attachments?employeeId=${currentEmployeeId}`, dto);
  }
}

async function loadAttachments(projectId) {
  try {
    const res = await projectAPI.getAttachments(projectId);
    const list = $("#attachmentList");
    list.empty();

    if (!res || !res.length) {
      list.append('<div class="wk-empty" style="padding: 18px 12px;"><span class="wk-empty-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span><div class="wk-empty-title">No attachments yet</div><p class="wk-empty-text">Files and links added to this project appear here.</p></div>');
      return;
    }

    res.forEach((a) => {
      const isFile = String(a.type).toUpperCase() === "FILE";
      const icon = getFileIcon(a.fileType || a.type || "");
      const safeUrl = sanitizeUrl(a.url);
      list.append(`
        <div class="list-group-item d-flex justify-content-between align-items-center gap-3">
          <div class="d-flex align-items-center gap-3 min-w-0">
            <i class="fas ${icon} attachment-icon flex-shrink-0"></i>
            <div class="min-w-0">
              <div class="fw-semibold text-slate-900 text-truncate">${escapeHtml(
                a.title || a.fileName || "(Untitled)"
              )}</div>
              <a href="${safeUrl}" target="_blank" rel="noopener noreferrer" class="small text-truncate d-block">
                ${escapeHtml(a.url)}
              </a>
              ${
                a.description
                  ? `<p class="text-muted small mb-0 mt-1">${escapeHtml(a.description)}</p>`
                  : ""
              }
            </div>
          </div>
          <div class="flex-shrink-0">
            ${
              isFile
                ? `<button type="button" class="btn btn-sm btn-light rounded-pill px-3 fw-semibold text-slate-700" onclick="downloadAttachment('${encodeURI(
                    a.url
                  )}')">
                     <i class="fas fa-download me-1"></i> Download
                   </button>`
                : ""
            }
          </div>
        </div>
      `);
    });
  } catch (err) {
    console.error(err);
    showToast("error", err.message || "Failed to load attachments");
  }
}

async function deleteAttachment(id) {
  try {
    await apiClient.delete(`/projects/${projectId}/attachments/${id}?employeeId=${currentEmployeeId}`);
    showToast("success", "Attachment deleted");
    await loadAttachments(projectId);
  } catch (err) {
    console.error(err);
    showToast("error", "Failed to delete attachment");
  }
}

function downloadAttachment(fileUrl) {
  fileAPI.download(fileUrl);
}

// ============================================================
// DRAG-AND-DROP UPLOAD (project-level)
// ============================================================
const uploadArea = document.getElementById("uploadArea");
if (uploadArea) {
  uploadArea.addEventListener("dragover", (e) => {
    e.preventDefault();
    uploadArea.classList.add("dragover");
  });
  uploadArea.addEventListener("dragleave", () => uploadArea.classList.remove("dragover"));
  uploadArea.addEventListener("drop", (e) => {
    e.preventDefault();
    uploadArea.classList.remove("dragover");
    uploadFiles(e.dataTransfer.files);
  });
}
$("#attachmentFile").on("change", (e) => uploadFiles(e.target.files));

async function uploadFiles(files) {
  if (!files || !files.length) return;
  if ($("#attachmentModal").hasClass("show")) return;

  const formData = new FormData();
  for (const f of files) formData.append("files", f);
  formData.append("module", "projects");
  formData.append("entityFolder", `project-${projectId}`);

  $("#uploadProgressContainer").show();
  const progressBar = $("#uploadProgressBar");
  progressBar.css("width", "0%").text("0%");

  try {
    const xhr = new XMLHttpRequest();
    xhr.open("POST", `${apiClient.baseURL}/files/upload`);
    xhr.upload.onprogress = (e) => {
      if (e.lengthComputable) {
        const percent = Math.round((e.loaded / e.total) * 100);
        progressBar.css("width", percent + "%").text(percent + "%");
      }
    };

    xhr.onload = async () => {
      $("#uploadProgressContainer").hide();
      if (xhr.status === 200) {
        try {
          const data = JSON.parse(xhr.responseText);
          const uploaded = data.data || [];
          for (const file of uploaded) {
            const dto = { title: file.fileName, description: "", type: "FILE", url: file.fileUrl };
            await apiClient.post(`/projects/${projectId}?employeeId=${currentEmployeeId}`, dto);
          }
          showToast("success", "Files uploaded successfully");
          await loadAttachments(projectId);
        } catch (parseErr) {
          console.error("Upload parse error", parseErr);
          showToast("error", "Upload succeeded but response parsing failed");
        }
      } else {
        showToast("error", "Upload failed");
      }
    };

    xhr.onerror = () => {
      $("#uploadProgressContainer").hide();
      showToast("error", "Upload error");
    };

    xhr.send(formData);
  } catch (err) {
    console.error(err);
    showToast("error", "Upload error");
    $("#uploadProgressContainer").hide();
  }
}

// ============================================================
// SUBORDINATES (for assignee dropdown)
// ============================================================
async function loadSubordinates() {
  try {
    const res = await employeeAPI.getSubordinates(currentEmployeeId, currentOrganisationId);
    allSubordinates = res || [];

    const memberIds = new Set((projectData.members || []).map((m) => String(m.employeeId)));
    const filteredSubordinates = allSubordinates.filter((e) => memberIds.has(String(e.id)));

    const options = filteredSubordinates
      .map(
        (e) =>
          `<option value="${e.id}">${escapeHtml(e.fullName)} ${escapeHtml(
            e.employeeCode || ""
          )} (${escapeHtml(e.department || "N/A")})</option>`
      )
      .join("");
    $("#ticketAssigneesSelect").html(options);
  } catch (err) {
    console.error(err);
    showToast("error", err.message || "Failed to load subordinates");
  }
}

// ============================================================
// HELPERS
// ============================================================
function getFileIcon(fileType = "") {
  const ft = String(fileType).toLowerCase();
  if (ft.includes("image")) return "fa-file-image text-primary";
  if (ft.includes("pdf")) return "fa-file-pdf text-danger";
  if (ft.includes("video")) return "fa-file-video text-warning";
  if (ft.includes("word") || ft.includes("doc")) return "fa-file-word text-info";
  if (ft.includes("excel") || ft.includes("sheet")) return "fa-file-excel text-success";
  return "fa-file text-secondary";
}

function sanitizeUrl(url) {
  if (!url) return "#";
  const trimmed = String(url).trim();
  if (/^(https?:\/\/|\/)/i.test(trimmed)) return trimmed;
  return "#";
}

function escapeHtml(unsafe) {
  if (unsafe === null || unsafe === undefined) return "";
  return String(unsafe)
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

function formatDate(dateStr) {
  if (!dateStr) return "-";
  try {
    const d = new Date(dateStr);
    return d.toLocaleDateString();
  } catch {
    return dateStr;
  }
}

function getStatusBadge(status) {
  const s = String(status || "").toUpperCase();
  switch (s) {
    case "IN_PROGRESS":
      return '<span class="wk-chip wk-chip--progress">In Progress</span>';
    case "COMPLETED":
      return '<span class="wk-chip wk-chip--success">Completed</span>';
    case "ON_HOLD":
      return '<span class="wk-chip wk-chip--hold">On Hold</span>';
    case "CANCELLED":
      return '<span class="wk-chip wk-chip--danger">Cancelled</span>';
    default:
      return '<span class="wk-chip wk-chip--muted">Planning</span>';
  }
}