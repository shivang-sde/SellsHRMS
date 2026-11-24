let allTickets = [];
let allProjects = [];
let allSubordinates = [];
let editingTicketId = null;
let showingOnlyMyTickets = false;

// Subordinate tickets state
let subordinateTickets = [];
let filteredSubordinateTickets = [];

$(document).ready(async function () {
  await Promise.all([loadProjects(), loadTickets(), loadSubordinates()]);
  loadSubordinateTickets();

  $("#ticketStatusFilter, #ticketPriorityFilter, #ticketTypeFilter, #projectFilter").on(
    "change",
    filterTickets
  );
  $("#ticketSearchInput, #searchInput").on("input", debounce(handleSearch, 400));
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

function sanitizeUrl(url) {
  if (!url) return "#";
  const trimmed = String(url).trim();
  if (/^(https?:\/\/|\/)/i.test(trimmed)) return trimmed;
  return "#";
}

function resolveAttachmentHref(fileUrl) {
  if (!fileUrl) return "#";
  const trimmed = String(fileUrl).trim();
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  const prefix = window.APP?.CONTEXT_PATH || "";
  const normalized = trimmed.startsWith("/") ? trimmed : `/${trimmed}`;
  return sanitizeUrl(`${prefix}${normalized}`);
}

// ============================================================
// LOAD PROJECTS ACCESSIBLE TO CURRENT USER (MANAGER / CREATOR)
// ============================================================
async function loadProjects() {
  try {
    allProjects = (await projectAPI.getByEmployee(window.APP.EMPLOYEE_ID)) || [];
    const options = allProjects
      .map((p) => `<option value="${p.id}">${escapeHtml(p.name)}</option>`)
      .join("");
    $('[name="projectId"]')
      .html('<option value="">-- None (Independent Ticket) --</option>')
      .append(options);
  } catch (err) {
    console.error("Failed to load projects", err);
    if (typeof showToast === "function") {
      showToast("warning", "Could not load projects");
    }
  }
}

// ============================================================
// LOAD SUBORDINATES (FOR ASSIGNEES)
// ============================================================
async function loadSubordinates() {
  try {
    const subs = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
    allSubordinates = subs || [];
    const options = allSubordinates
      .map(
        (e) =>
          `<option value="${e.id}">${escapeHtml(e.fullName)} ${escapeHtml(
            e.employeeCode || ""
          )} (${escapeHtml(e.department || "N/A")} - ${escapeHtml(
            e.designation || ""
          )})</option>`
      )
      .join("");
    $("#ticketAssigneesSelect").html(options);
  } catch (err) {
    console.error("Failed to load subordinates", err);
    if (typeof showToast === "function") {
      showToast("warning", "Could not load subordinates");
    }
  }
}

// ============================================================
// LOAD & RENDER TICKETS
// ============================================================
async function loadTickets() {
  try {
    showingOnlyMyTickets = false;
    loadingUtils.show("#ticketsTable tbody");
    allTickets = (await ticketAPI.getIndependent()) || [];
    renderTickets(allTickets);
  } catch (error) {
    console.error("Failed to load tickets:", error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load tickets");
    }
  } finally {
    loadingUtils.hide();
  }
}

async function loadMyTickets() {
  try {
    showingOnlyMyTickets = true;
    loadingUtils.show("#ticketsTable tbody");
    const myId = String(window.APP.EMPLOYEE_ID);
    const source = allTickets.length ? allTickets : (await ticketAPI.getIndependent()) || [];
    const mine = source.filter(
      (t) =>
        String(t.createdById) === myId ||
        (Array.isArray(t.assigneeIds) && t.assigneeIds.map(String).includes(myId))
    );
    renderTickets(mine);
  } catch (error) {
    console.error("Failed to load my tickets:", error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to filter my tickets");
    }
  } finally {
    loadingUtils.hide();
  }
}

function renderTickets(tickets) {
  const tbody = $("#ticketsTable tbody");

  if (!tickets || tickets.length === 0) {
    tbody.html(`
      <tr>
        <td colspan="6" class="text-center text-muted py-5">
          <i class="fas fa-ticket-alt fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No tickets found</span>
        </td>
      </tr>
    `);
    return;
  }

  const html = tickets
    .map((t) => {
      const desc = t.description || "";
      const shortDesc = `${desc.substring(0, 60)}${desc.length > 60 ? "..." : ""}`;
      return `
        <tr class="ticket-row">
          <td class="ps-4">
            <a href="${window.APP.CONTEXT_PATH}/work/tickets/${t.id}"
               class="fw-semibold text-slate-900 text-decoration-none">
              ${escapeHtml(t.title)}
            </a>
            ${
              shortDesc
                ? `<div class="small text-muted mt-1">${escapeHtml(shortDesc)}</div>`
                : ""
            }
          </td>
          <td>${getStatusBadge(t.status)}</td>
          <td class="text-slate-700 small">${escapeHtml(t.createdByName || "-")}</td>
          <td class="text-muted small tabular-nums">${formatDate(t.startDate)}</td>
          <td class="text-muted small tabular-nums">${formatDate(t.endDate)}</td>
          <td class="pe-4 text-end">
            <div class="btn-group btn-group-sm">
              ${
                t.status === "OPEN"
                  ? `<button type="button" class="btn btn-outline-success rounded-pill px-2 fw-semibold me-1" onclick="startTicket(${t.id})">Start</button>`
                  : ""
              }
              ${
                t.status === "IN_PROGRESS"
                  ? `<button type="button" class="btn btn-outline-primary rounded-pill px-2 fw-semibold me-1" onclick="completeTicket(${t.id})">Complete</button>`
                  : ""
              }
              <button type="button" class="btn btn-light text-primary" onclick="viewTicket(${t.id})" title="View Details">
                <i class="fas fa-eye"></i>
              </button>
              <button type="button" class="btn btn-light text-warning" onclick="editTicket(${t.id})" title="Edit">
                <i class="fas fa-edit"></i>
              </button>
              <button type="button" class="btn btn-light text-danger" onclick="deleteTicket(${t.id})" title="Delete">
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

// ============================================================
// OPEN MODAL FOR CREATE
// ============================================================
function openTicketModal() {
  editingTicketId = null;
  $("#ticketModalTitle").text("Create New Ticket");
  modalUtils.resetForm("ticketModal");
  $('[name="status"]').val("OPEN");
  $("#ticketAttachmentsList").empty();
  $("#ticketActivityList").empty();
  $("#ticketDetailsTab").tab("show");
  modalUtils.open("ticketModal");
}

// ============================================================
// EDIT TICKET
// ============================================================
async function editTicket(id) {
  try {
    loadingUtils.show();
    const ticket = await ticketAPI.getById(id);
    editingTicketId = id;
    $("#ticketModalTitle").text("Edit Ticket");

    await Promise.all([loadTicketAttachments(id), loadTicketActivity(id), loadSubordinates()]);

    Object.entries(ticket || {}).forEach(([key, value]) => {
      const el = $(`[name="${key}"]`);
      if (el.length) {
        if (el.attr("type") === "date" && value) {
          el.val(String(value).split("T")[0]);
        } else {
          el.val(value ?? "");
        }
      }
    });

    $('[name="projectId"]').val(ticket.projectId || "");

    if (ticket.assigneeIds?.length) {
      $("#ticketAssigneesSelect").val(ticket.assigneeIds.map(String));
    }

    $("#ticketDetailsTab").tab("show");
    modalUtils.open("ticketModal");
  } catch (err) {
    console.error(err);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load ticket details");
    }
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// SAVE (CREATE / UPDATE)
// ============================================================
async function saveTicket() {
  const form = document.getElementById("ticketForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formData = new FormData(form);
  const data = {};
  formData.forEach((v, k) => {
    if (k !== "attachments" && k !== "attachmentDescriptions") {
      data[k] = v || null;
    }
  });

  const assigneeIds = $("#ticketAssigneesSelect").val() || [];
  data.assigneeIds = assigneeIds.map((id) => parseInt(id, 10));
  data.organisationId = window.APP.ORG_ID;
  data.createdById = window.APP.EMPLOYEE_ID;

  try {
    loadingUtils.show();

    if (editingTicketId) {
      await ticketAPI.update(editingTicketId, data);
      if (typeof showToast === "function") {
        showToast("success", "Ticket updated successfully");
      }
    } else {
      const created = await ticketAPI.create(data);
      if (typeof showToast === "function") {
        showToast("success", "Ticket created successfully");
      }

      const hasSelectedFiles = Array.from(document.querySelectorAll('[name="attachments"]')).some(
        (input) => input.files && input.files.length > 0
      );
      if (created?.id && hasSelectedFiles) {
        await uploadTicketAttachments(created.id);
      }
    }

    modalUtils.close("ticketModal");
    await loadTickets();
  } catch (error) {
    console.error(error);
    if (typeof showToast === "function") {
      showToast("error", error?.message || "Failed to save ticket");
    }
  } finally {
    loadingUtils.hide();
  }
}

function addAttachmentRow() {
  $("#attachmentRows").append(`
    <div class="attachment-row d-flex flex-column flex-sm-row align-items-sm-center gap-2 mb-2">
      <input type="file" class="form-control" name="attachments">
      <input type="text" class="form-control" name="attachmentDescriptions" placeholder="Add note or description (optional)">
      <button type="button" class="btn btn-sm btn-outline-danger rounded-pill px-3" onclick="$(this).closest('.attachment-row').remove()" aria-label="Remove attachment row">×</button>
    </div>
  `);
}

async function loadTicketAttachments(ticketId) {
  try {
    const attachments = (await ticketAPI.getAttachments(ticketId)) || [];
    const list = $("#ticketAttachmentsList");

    if (!attachments.length) {
      list.html('<p class="text-muted small mb-0">No attachments yet.</p>');
      return;
    }

    const html = attachments
      .map(
        (a) => `
        <div class="border rounded-3 p-2 mb-2 bg-white d-flex justify-content-between align-items-center gap-2">
          <div class="min-w-0">
            <i class="fas fa-paperclip me-2 text-primary"></i>
            <a href="${sanitizeUrl(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="fw-semibold text-decoration-none">
              ${escapeHtml(a.fileName)}
            </a>
            ${
              a.fileSizeKB !== undefined && a.fileSizeKB !== null
                ? `<small class="text-muted ms-1">(${Number(a.fileSizeKB).toFixed(1)} KB)</small>`
                : ""
            }
          </div>
          <span class="text-muted small flex-shrink-0">
            by ${escapeHtml(a.uploadedByName || "N/A")} on ${formatDateTime(a.uploadedAt)}
          </span>
        </div>
      `
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketAttachmentsList").html(
      '<p class="text-danger small mb-0">Failed to load attachments</p>'
    );
  }
}

async function startTicket(ticketId) {
  try {
    await ticketAPI.updateStatus(ticketId, "IN_PROGRESS");
    if (typeof showToast === "function") showToast("success", "Ticket started");
    await loadTickets();
  } catch (err) {
    if (typeof showToast === "function") {
      showToast("error", err?.message || "Failed to start ticket");
    }
  }
}

async function completeTicket(ticketId) {
  try {
    await ticketAPI.updateStatus(ticketId, "COMPLETED");
    if (typeof showToast === "function") showToast("success", "Ticket completed");
    await loadTickets();
  } catch (err) {
    if (typeof showToast === "function") {
      showToast("error", err?.message || "Failed to complete ticket");
    }
  }
}

async function loadTicketActivity(ticketId) {
  try {
    const activities = (await ticketAPI.getActivities(ticketId)) || [];
    const list = $("#ticketActivityList");

    if (!activities.length) {
      list.html('<li class="list-group-item text-muted text-center small py-4">No activity yet</li>');
      return;
    }

    const html = activities
      .map(
        (a) => `
        <li class="list-group-item px-3 py-2">
          <strong class="text-slate-900">${escapeHtml(a.employeeName || "System")}</strong>
          <span class="text-muted small ms-1">(${formatDateTime(a.createdAt)})</span><br>
          <span class="badge bg-info bg-opacity-10 text-info border border-info border-opacity-25 mt-1">
            ${escapeHtml(a.activityType || "")}: ${escapeHtml(a.description || "")}
          </span>
        </li>
      `
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketActivityList").html(
      '<li class="list-group-item text-danger text-center small py-4">Failed to load activities</li>'
    );
  }
}

// ============================================================
// FILE ATTACHMENT HANDLER
// ============================================================
async function uploadTicketAttachments(ticketId) {
  if (!ticketId) {
    if (typeof showToast === "function") {
      showToast("warning", "Please save the ticket first before uploading attachments.");
    }
    return;
  }

  const employeeId = window.APP.EMPLOYEE_ID;
  const rows = document.querySelectorAll(".attachment-row");

  if (!rows.length) {
    if (typeof showToast === "function") showToast("warning", "No attachments selected.");
    return;
  }

  const formData = new FormData();
  let fileCount = 0;

  rows.forEach((row) => {
    const fileInput = row.querySelector('[name="attachments"]');
    const descInput = row.querySelector('[name="attachmentDescriptions"]');
    const file = fileInput?.files?.[0];

    if (file) {
      formData.append("files", file);
      formData.append("descriptions", descInput?.value || "");
      fileCount += 1;
    }
  });

  if (!fileCount) {
    if (typeof showToast === "function") {
      showToast("warning", "Please choose at least one file to upload.");
    }
    return;
  }

  formData.append("employeeId", employeeId);

  try {
    loadingUtils.show();
    const response = await fetch(`/api/tickets/${ticketId}/attachments`, {
      method: "POST",
      body: formData,
    });

    if (!response.ok) throw new Error("Failed to upload attachments");
    const result = await response.json();

    if (typeof showToast === "function") {
      showToast("success", result.message || "Attachments uploaded successfully");
    }
    await loadTicketAttachments(ticketId);
  } catch (err) {
    console.error(err);
    if (typeof showToast === "function") {
      showToast("error", "Error uploading attachments");
    }
  } finally {
    loadingUtils.hide();
  }
}

// ============================================================
// DELETE
// ============================================================
function deleteTicket(id) {
  modalUtils.confirm(
    "Delete Ticket",
    "Are you sure you want to delete this ticket?",
    async () => {
      try {
        loadingUtils.show();
        await ticketAPI.delete(id);
        if (typeof showToast === "function") {
          showToast("success", "Ticket deleted successfully");
        }
        await loadTickets();
      } catch (err) {
        if (typeof showToast === "function") {
          showToast("error", "Failed to delete ticket");
        }
      } finally {
        loadingUtils.hide();
      }
    }
  );
}

function getStatusBadge(status) {
  const s = String(status || "").toUpperCase();
  const styles = {
    OPEN: "bg-info bg-opacity-10 text-info border border-info border-opacity-25",
    IN_PROGRESS: "bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25",
    ON_HOLD: "bg-warning bg-opacity-10 text-warning border border-warning border-opacity-25",
    COMPLETED: "bg-success bg-opacity-10 text-success border border-success border-opacity-25",
    RESOLVED: "bg-success bg-opacity-10 text-success border border-success border-opacity-25",
    CANCELLED: "bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25",
    CLOSED: "bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25",
  };
  const label = escapeHtml(s.replace(/_/g, " ") || "UNKNOWN");
  return `<span class="badge ${styles[s] || "bg-secondary bg-opacity-10 text-secondary"}">${label}</span>`;
}

// ============================================================
// SEARCH & FILTER
// ============================================================
async function handleSearch() {
  const keyword = ($("#ticketSearchInput").val() || $("#searchInput").val() || "").trim();
  if (keyword.length < 2) {
    filterTickets();
    return;
  }
  try {
    const results = (await ticketAPI.search(keyword)) || [];
    renderTickets(results);
  } catch (err) {
    console.error("Search failed:", err);
  }
}

function filterTickets() {
  const status = $("#ticketStatusFilter").val() || $("#statusFilter").val() || "";
  const priority = $("#ticketPriorityFilter").val() || "";
  const type = $("#ticketTypeFilter").val() || "";
  const projectId = $("#projectFilter").val() || "";

  let filtered = [...allTickets];
  if (showingOnlyMyTickets) {
    const myId = String(window.APP.EMPLOYEE_ID);
    filtered = filtered.filter(
      (t) =>
        String(t.createdById) === myId ||
        (Array.isArray(t.assigneeIds) && t.assigneeIds.map(String).includes(myId))
    );
  }
  if (status) filtered = filtered.filter((t) => t.status === status);
  if (priority) filtered = filtered.filter((t) => t.priority === priority);
  if (type) filtered = filtered.filter((t) => t.ticketType === type || t.type === type);
  if (projectId) filtered = filtered.filter((t) => String(t.projectId) === String(projectId));

  renderTickets(filtered);
}

function resetTicketFilters() {
  $("#ticketSearchInput, #searchInput").val("");
  $("#ticketStatusFilter, #ticketPriorityFilter, #ticketTypeFilter, #statusFilter, #projectFilter").val("");
  showingOnlyMyTickets = false;
  renderTickets(allTickets);
}

// ============================================================
// UTILS
// ============================================================
function debounce(func, wait) {
  let timeout;
  return function (...args) {
    clearTimeout(timeout);
    timeout = setTimeout(() => func.apply(this, args), wait);
  };
}

function viewTicket(id) {
  window.location.href = `${window.APP.CONTEXT_PATH}/work/tickets/${id}`;
}

// ============================================================
// SUBORDINATE TICKETS SECTION
// ============================================================
async function loadSubordinateTickets() {
  try {
    if (!$("#subTicketDateFilter").val()) {
      $("#subTicketDateFilter").val(new Date().toISOString().split("T")[0]);
    }
    if (!$("#subTicketDateFilterEnd").val()) {
      $("#subTicketDateFilterEnd").val(new Date().toISOString().split("T")[0]);
    }
    const startDate = $("#subTicketDateFilter").val();
    const endDate = $("#subTicketDateFilterEnd").val();

    const res = await ticketAPI.getSubordinateTickets(
      window.APP.EMPLOYEE_ID,
      startDate,
      endDate
    );
    const data = res?.data || res;
    subordinateTickets = Array.isArray(data) ? data : [];

    if (subordinateTickets.length > 0) {
      $("#subordinateTicketsSection").show();
      await populateSubTicketEmployeeFilter();
      filteredSubordinateTickets = [...subordinateTickets];
      renderSubordinateTickets(filteredSubordinateTickets);
    } else {
      try {
        const subCheck = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
        const subs = subCheck?.data || subCheck;
        if (Array.isArray(subs) && subs.length > 0) {
          $("#subordinateTicketsSection").show();
          renderSubordinateTickets([]);
        }
      } catch {
        // No subordinates — keep section hidden
      }
    }
  } catch (error) {
    console.error("Failed to load subordinate tickets", error);
  }
}

async function populateSubTicketEmployeeFilter() {
  const select = $("#subTicketEmployeeFilter");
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

function filterSubordinateTickets() {
  const searchTerm = ($("#subTicketSearch").val() || "").toLowerCase().trim();
  const statusFilter = $("#subTicketStatusFilter").val();
  const employeeFilter = $("#subTicketEmployeeFilter").val();

  filteredSubordinateTickets = subordinateTickets.filter((ticket) => {
    if (searchTerm) {
      const matchesSearch =
        (ticket.title || "").toLowerCase().includes(searchTerm) ||
        (ticket.description || "").toLowerCase().includes(searchTerm) ||
        (ticket.createdByName || "").toLowerCase().includes(searchTerm) ||
        (ticket.assigneeNames || []).some((n) => (n || "").toLowerCase().includes(searchTerm));
      if (!matchesSearch) return false;
    }

    if (statusFilter && ticket.status !== statusFilter) return false;

    if (employeeFilter) {
      const empId = parseInt(employeeFilter, 10);
      const isCreator = ticket.createdById === empId;
      const isAssignee = (ticket.assigneeIds || []).includes(empId);
      if (!isCreator && !isAssignee) return false;
    }

    return true;
  });

  renderSubordinateTickets(filteredSubordinateTickets);
}

function renderSubordinateTickets(tickets) {
  const tbody = $("#subordinateTicketsTable tbody");

  if (!tickets || !tickets.length) {
    tbody.html(`
      <tr>
        <td colspan="7" class="text-center text-muted py-5">
          <i class="fas fa-ticket-alt fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No subordinate tickets found</span>
        </td>
      </tr>
    `);
    return;
  }

  const html = tickets
    .map((t) => {
      const employeeName = t.createdByName || "Unknown";
      const assigneesHtml =
        t.assigneeNames && t.assigneeNames.length
          ? t.assigneeNames
              .map(
                (n) =>
                  `<span class="badge bg-light text-slate-700 border me-1">${escapeHtml(n)}</span>`
              )
              .join("")
          : '<span class="text-muted small">Unassigned</span>';

      const desc = t.description || "";
      const shortDesc = `${desc.substring(0, 80)}${desc.length > 80 ? "..." : ""}`;

      return `
        <tr>
          <td class="ps-4">
            <div class="fw-semibold text-slate-900">${escapeHtml(t.title)}</div>
            ${
              shortDesc
                ? `<small class="text-muted text-truncate d-block" style="max-width:300px;">${escapeHtml(shortDesc)}</small>`
                : ""
            }
          </td>
          <td class="text-slate-700 small">
            <div class="d-flex align-items-center">
              <i class="fas fa-user-circle text-muted me-2"></i>
              <span>${escapeHtml(employeeName)}</span>
            </div>
          </td>
          <td>${getStatusBadge(t.status)}</td>
          <td>${assigneesHtml}</td>
          <td class="text-muted small tabular-nums">${formatDate(t.startDate)}</td>
          <td class="text-muted small tabular-nums">${formatDate(t.endDate)}</td>
          <td class="pe-4 text-end">
            <button type="button" class="btn btn-sm btn-light text-primary" onclick="viewSubordinateTicketDetail(${t.id})"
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

async function viewSubordinateTicketDetail(ticketId) {
  const modal = new bootstrap.Modal(document.getElementById("subTicketDetailModal"));
  const body = $("#subTicketDetailBody");

  body.html(`
    <div class="text-center py-5">
      <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
    </div>
  `);
  modal.show();

  try {
    const res = await ticketAPI.getById(ticketId);
    const ticket = res?.data?.data || res?.data || res;

    $("#subTicketDetailTitle").text(ticket.title || "Ticket Details");
    $("#subTicketDetailLink").attr(
      "href",
      `${window.APP.CONTEXT_PATH}/work/tickets/${ticketId}`
    );

    body.html(buildSubTicketDetailHtml(ticket));

    try {
      const attachRes = await ticketAPI.getAttachments(ticketId);
      const attachments = attachRes?.data || attachRes || [];
      renderSubTicketAttachments(attachments);
    } catch {
      $("#subTicketAttachmentsList").html(
        '<p class="text-muted small mb-0">Could not load attachments.</p>'
      );
    }

    try {
      const actRes = await ticketAPI.getActivities(ticketId);
      const activities = actRes?.data || actRes || [];
      renderSubTicketActivities(activities);
    } catch {
      $("#subTicketActivityLog").html(
        '<p class="text-muted small mb-0">Could not load activity log.</p>'
      );
    }
  } catch (error) {
    console.error("Failed to load ticket details:", error);
    body.html(`
      <div class="text-center text-danger py-5">
        <i class="fas fa-exclamation-triangle fa-2x mb-2 d-block"></i>
        <p class="small mb-0">Failed to load ticket details</p>
      </div>
    `);
  }
}

function buildSubTicketDetailHtml(ticket) {
  const assigneesHtml =
    ticket.assigneeNames && ticket.assigneeNames.length
      ? ticket.assigneeNames
          .map(
            (n) =>
              `<span class="badge bg-primary bg-opacity-10 text-primary border border-primary border-opacity-25 me-1">${escapeHtml(
                n
              )}</span>`
          )
          .join("")
      : '<em class="text-muted">Unassigned</em>';

  return `
    <div class="row g-4">
      <div class="col-md-6">
        <div class="border rounded-3 p-3 bg-white h-100">
          <h6 class="text-muted small text-uppercase fw-bold mb-2">
            <i class="fas fa-info-circle me-1"></i> Status
          </h6>
          <div class="mb-2">${getStatusBadge(ticket.status)}</div>
          <span class="badge bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25">
            Independent Ticket
          </span>
        </div>
      </div>

      <div class="col-md-6">
        <div class="border rounded-3 p-3 bg-white h-100">
          <h6 class="text-muted small text-uppercase fw-bold mb-2">
            <i class="fas fa-users me-1"></i> People
          </h6>
          <div class="d-flex flex-column gap-1 small">
            <div><strong>Created By:</strong> ${escapeHtml(ticket.createdByName || "N/A")}</div>
            <div><strong>Assignees:</strong> ${assigneesHtml}</div>
          </div>
        </div>
      </div>

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-align-left me-1"></i> Description
        </h6>
        <div class="border rounded-3 p-3 bg-white small" style="min-height: 60px;">
          ${
            ticket.description
              ? escapeHtml(ticket.description)
              : '<em class="text-muted">No description provided</em>'
          }
        </div>
      </div>

      <div class="col-md-4">
        <div class="small">
          <strong><i class="fas fa-calendar-plus me-1"></i> Start Date:</strong><br>
          <span class="tabular-nums">${
            ticket.startDate ? formatDate(ticket.startDate) : '<span class="text-muted">—</span>'
          }</span>
        </div>
      </div>
      <div class="col-md-4">
        <div class="small">
          <strong><i class="fas fa-calendar-check me-1"></i> End Date:</strong><br>
          <span class="tabular-nums">${
            ticket.endDate ? formatDate(ticket.endDate) : '<span class="text-muted">—</span>'
          }</span>
        </div>
      </div>
      ${
        ticket.actualCompletionDate
          ? `
        <div class="col-md-4">
          <div class="small">
            <strong><i class="fas fa-flag-checkered me-1"></i> Completed:</strong><br>
            <span class="tabular-nums">${formatDate(ticket.actualCompletionDate)}</span>
          </div>
        </div>
      `
          : ""
      }

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-paperclip me-1"></i> Attachments
        </h6>
        <div id="subTicketAttachmentsList">
          <div class="text-center py-2">
            <div class="spinner-border spinner-border-sm text-primary"></div>
          </div>
        </div>
      </div>

      <div class="col-12">
        <h6 class="text-muted small text-uppercase fw-bold mb-2">
          <i class="fas fa-history me-1"></i> Activity Log
        </h6>
        <div id="subTicketActivityLog" class="border rounded-3 p-3 bg-white" style="max-height: 200px; overflow-y: auto;">
          <div class="text-center py-2">
            <div class="spinner-border spinner-border-sm text-primary"></div>
          </div>
        </div>
      </div>
    </div>
  `;
}

function renderSubTicketAttachments(attachments) {
  const container = $("#subTicketAttachmentsList");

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

function renderSubTicketActivities(activities) {
  const container = $("#subTicketActivityLog");

  if (!activities || !activities.length) {
    container.html('<p class="text-muted small mb-0">No activity yet.</p>');
    return;
  }

  const icons = {
    TICKET_CREATED: "plus-circle",
    TICKET_UPDATED: "edit",
    STATUS_CHANGED: "exchange-alt",
    ASSIGNEES_UPDATED: "user-plus",
    ATTACHMENT_UPLOADED: "paperclip",
    ATTACHMENT_REMOVED: "times-circle",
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
            a.description
              ? `<div class="text-muted">${escapeHtml(a.description)}</div>`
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