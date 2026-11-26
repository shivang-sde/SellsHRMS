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
    const res = await projectAPI.getByEmployee(window.APP.EMPLOYEE_ID);
    allProjects = Array.isArray(res) ? res : (res?.data || []);
    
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
    const subsRes = await employeeAPI.getSubordinates(window.APP.EMPLOYEE_ID);
    allSubordinates = Array.isArray(subsRes) ? subsRes : (subsRes?.data || []);
    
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
// LOAD & RENDER TICKETS (FIXED)
// ============================================================
// ============================================================
// LOAD & RENDER TICKETS (BULLETPROOF FIX)
// ============================================================
async function loadTickets() {
  try {
    showingOnlyMyTickets = false;
    if ($("#ticketsTable tbody").length) loadingUtils.show("#ticketsTable tbody");
    
    const res = await ticketAPI.getById(window.APP.EMPLOYEE_ID);
    
    // --- DEBUG LOG ---
    console.log("RAW API RESPONSE:", res);
    // -----------------

    // Bulletproof extraction: find the array no matter how it's wrapped
    let ticketArray = null;

    if (Array.isArray(res)) {
      ticketArray = res;
    } else if (res && typeof res === "object") {
      // Try common keys first
      if (Array.isArray(res.data)) ticketArray = res.data;
      else if (Array.isArray(res.content)) ticketArray = res.content;
      else if (Array.isArray(res.items)) ticketArray = res.items;
      else if (Array.isArray(res.results)) ticketArray = res.results;
      else {
        // Deep search: find the first array of objects in the response
        const findArray = (obj) => {
          for (let key in obj) {
            if (Array.isArray(obj[key])) return obj[key];
            if (obj[key] && typeof obj[key] === "object") {
              const found = findArray(obj[key]);
              if (found) return found;
            }
          }
          return null;
        };
        ticketArray = findArray(res);
      }
    }

    // Final fail-safe
    allTickets = Array.isArray(ticketArray) ? ticketArray : [];
    
    renderTickets(allTickets);
  } catch (error) {
    console.error("Failed to load tickets:", error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load tickets");
    }
    renderTickets([]); // Ensure UI still shows empty state, not a crash
  } finally {
    if (typeof loadingUtils !== 'undefined') loadingUtils.hide();
  }
}

function renderTickets(tickets) {
  const tbody = $("#ticketsTable tbody");

  // Hard fail-safe: If it's STILL not an array, force empty state
  if (!tickets || !Array.isArray(tickets) || tickets.length === 0) {
    tbody.html(`
      <tr>
        <td colspan="6" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-ticket" aria-hidden="true"></i></span>
            <div class="wk-empty-title">No tickets found</div>
            <p class="wk-empty-text">Create a ticket to track an issue, or clear the filters to see everything again.</p>
            <button type="button" class="wk-btn wk-btn-secondary" onclick="openTicketModal()">
              <i class="fas fa-plus"></i> New ticket
            </button>
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const html = tickets
    .map((t) => {
      return `
        <tr class="ticket-row">
          <td>
            <div class="wk-identity">
              <span class="wk-identity-icon"><i class="fas fa-ticket" aria-hidden="true"></i></span>
              <div class="wk-identity-main">
                <a href="${window.APP.CONTEXT_PATH}/work/tickets/${t.id}" class="wk-identity-title">${escapeHtml(t.title)}</a>
                ${t.description ? `<div class="wk-identity-sub">${escapeHtml(t.description)}</div>` : ""}
              </div>
            </div>
          </td>
          <td>${getStatusBadge(t.status)}</td>
          <td>${escapeHtml(t.createdByName || "-")}</td>
          <td class="is-num">${formatDate(t.startDate)}</td>
          <td class="is-num">${formatDate(t.endDate)}</td>
          <td class="is-actions">
            <div class="wk-table-actions">
              ${
                t.status === "OPEN"
                  ? `<button type="button" class="wk-btn wk-btn-secondary" onclick="startTicket(${t.id})">Start</button>`
                  : ""
              }
              ${
                t.status === "IN_PROGRESS"
                  ? `<button type="button" class="wk-btn wk-btn-secondary" onclick="completeTicket(${t.id})">Complete</button>`
                  : ""
              }
              <button type="button" class="wk-icon-btn is-primary" onclick="viewTicket(${t.id})" title="View ticket" aria-label="View ${escapeHtml(t.title)}">
                <i class="fas fa-eye"></i>
              </button>
              <button type="button" class="wk-icon-btn" onclick="editTicket(${t.id})" title="Edit ticket" aria-label="Edit ${escapeHtml(t.title)}">
                <i class="fas fa-pen"></i>
              </button>
              <button type="button" class="wk-icon-btn is-danger" onclick="deleteTicket(${t.id})" title="Delete ticket" aria-label="Delete ${escapeHtml(t.title)}">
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
  showTicketDetailsTab();
  modalUtils.open("ticketModal");
}

function showTicketDetailsTab() {
  const tabEl = document.getElementById("ticketDetailsTab");
  if (tabEl && window.bootstrap?.Tab) {
    bootstrap.Tab.getOrCreateInstance(tabEl).show();
  }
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

    showTicketDetailsTab();
    modalUtils.open("ticketModal");  } catch (err) {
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
      <button type="button" class="wk-icon-btn is-danger flex-shrink-0" onclick="$(this).closest('.attachment-row').remove()" title="Remove row" aria-label="Remove attachment row">
        <i class="fas fa-xmark"></i>
      </button>
    </div>
  `);
}

async function loadTicketAttachments(ticketId) {
  try {
    const attachments = (await ticketAPI.getAttachments(ticketId)) || [];
    const list = $("#ticketAttachmentsList");

    if (!attachments.length) {
      list.html('<p class="form-text mb-0">No attachments yet.</p>');
      return;
    }

    const html = attachments
      .map(
        (a) => `
        <div class="wk-file">
          <span class="wk-file-icon"><i class="fas fa-paperclip" aria-hidden="true"></i></span>
          <div class="wk-file-main">
            <a href="${sanitizeUrl(a.fileUrl)}" target="_blank" rel="noopener noreferrer" class="wk-file-name">${escapeHtml(a.fileName)}</a>
            <div class="wk-file-meta">
              ${a.fileSizeKB !== undefined && a.fileSizeKB !== null ? `${Number(a.fileSizeKB).toFixed(1)} KB · ` : ""}
              ${escapeHtml(a.uploadedByName || "Unknown")} · ${formatDateTime(a.uploadedAt)}
            </div>
          </div>
        </div>
      `
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketAttachmentsList").html(
      '<p class="small wk-text-danger mb-0">Failed to load attachments</p>'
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
      list.html('<li class="wk-empty"><div class="wk-empty-title">No activity yet</div><p class="wk-empty-text">Changes to this ticket will be recorded here.</p></li>');
      return;
    }

    const html = activities
      .map(
        (a) => `
        <li class="wk-timeline-item">
          <div class="wk-timeline-title">${escapeHtml(a.employeeName || "System")} · ${escapeHtml(String(a.activityType || "").replace(/_/g, " ").toLowerCase())}</div>
          ${a.description ? `<div class="wk-timeline-text">${escapeHtml(a.description)}</div>` : ""}
          <div class="wk-timeline-time">${formatDateTime(a.createdAt)}</div>
        </li>
      `
      )
      .join("");
    list.html(html);
  } catch (err) {
    $("#ticketActivityList").html(
      '<li class="small wk-text-danger py-3">Failed to load activity</li>'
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

// ============================================================
// SEARCH & FILTER
// ============================================================
function loadMyTickets() {
  showingOnlyMyTickets = true;
  filterTickets();
}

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

  if (!tickets || !Array.isArray(tickets) || !tickets.length) {
    tbody.html(`
      <tr>
        <td colspan="7" class="is-flush">
          <div class="wk-empty">
            <span class="wk-empty-icon"><i class="fas fa-users" aria-hidden="true"></i></span>
            <div class="wk-empty-title">No team tickets in this window</div>
            <p class="wk-empty-text">Try widening the date range, or clear the status and employee filters.</p>
          </div>
        </td>
      </tr>
    `);
    return;
  }

  const html = tickets
    .map((t) => {
      const employeeName = t.createdByName || "Unknown";
      const initials = String(employeeName)
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map((part) => part.charAt(0))
        .join("")
        .toUpperCase();

      const names = t.assigneeNames || [];
      const assigneesHtml = names.length
        ? `<div class="wk-chip-row">
             ${names
               .slice(0, 2)
               .map((n) => `<span class="wk-chip wk-chip--muted">${escapeHtml(n)}</span>`)
               .join("")}
             ${names.length > 2 ? `<span class="wk-chip wk-chip--plain wk-text-muted">+${names.length - 2}</span>` : ""}
           </div>`
        : '<span class="wk-text-muted">Unassigned</span>';

      return `
        <tr>
          <td>
            <div class="wk-identity">
              <span class="wk-identity-icon"><i class="fas fa-ticket" aria-hidden="true"></i></span>
              <div class="wk-identity-main">
                <span class="wk-identity-title">${escapeHtml(t.title)}</span>
                ${t.description ? `<div class="wk-identity-sub">${escapeHtml(t.description)}</div>` : ""}
              </div>
            </div>
          </td>
          <td>
            <span class="wk-person">
              <span class="wk-avatar">${escapeHtml(initials || "?")}</span>
              <span class="wk-person-name">${escapeHtml(employeeName)}</span>
            </span>
          </td>
          <td>${getStatusBadge(t.status)}</td>
          <td>${assigneesHtml}</td>
          <td class="is-num">${formatDate(t.startDate)}</td>
          <td class="is-num">${formatDate(t.endDate)}</td>
          <td class="is-actions">
            <div class="wk-table-actions">
              <button type="button" class="wk-icon-btn is-primary" onclick="viewSubordinateTicketDetail(${t.id})" title="View details" aria-label="View ${escapeHtml(t.title)}">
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
      ? `<div class="wk-chip-row">${ticket.assigneeNames
          .map((n) => `<span class="wk-chip wk-chip--open">${escapeHtml(n)}</span>`)
          .join("")}</div>`
      : '<span class="wk-text-muted">Unassigned</span>';

  return `
    <div class="wk-detail-summary">
      <div class="wk-summary-box">
        <span class="wk-summary-label">Status</span>
        ${getStatusBadge(ticket.status)}
      </div>
      <div class="wk-summary-box">
        <span class="wk-summary-label">Type</span>
        <span class="wk-chip wk-chip--muted">Independent ticket</span>
      </div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-align-left" aria-hidden="true"></i> Description</div>
      <div class="wk-prose">${
        ticket.description
          ? escapeHtml(ticket.description)
          : '<span class="wk-text-muted">No description provided.</span>'
      }</div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-users" aria-hidden="true"></i> People</div>
      <dl class="wk-facts">
        <div class="wk-fact">
          <dt>Created by</dt>
          <dd>${escapeHtml(ticket.createdByName || "—")}</dd>
        </div>
        <div class="wk-fact">
          <dt>Assignees</dt>
          <dd>${assigneesHtml}</dd>
        </div>
      </dl>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-clock" aria-hidden="true"></i> Timeline</div>
      <dl class="wk-facts wk-facts--3">
        <div class="wk-fact">
          <dt>Start</dt>
          <dd>${ticket.startDate ? formatDate(ticket.startDate) : "—"}</dd>
        </div>
        <div class="wk-fact">
          <dt>Due</dt>
          <dd>${ticket.endDate ? formatDate(ticket.endDate) : "—"}</dd>
        </div>
        <div class="wk-fact">
          <dt>Completed</dt>
          <dd>${ticket.actualCompletionDate ? formatDate(ticket.actualCompletionDate) : "—"}</dd>
        </div>
      </dl>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-paperclip" aria-hidden="true"></i> Attachments</div>
      <div id="subTicketAttachmentsList">
        <div class="text-center py-2">
          <div class="spinner-border spinner-border-sm" role="status"></div>
        </div>
      </div>
    </div>

    <div class="wk-form-section">
      <div class="wk-form-section-title"><i class="fas fa-clock-rotate-left" aria-hidden="true"></i> Activity log</div>
      <div id="subTicketActivityLog" style="max-height: 220px; overflow-y: auto;">
        <div class="text-center py-2">
          <div class="spinner-border spinner-border-sm" role="status"></div>
        </div>
      </div>
    </div>
  `;
}

function renderSubTicketAttachments(attachments) {
  const container = $("#subTicketAttachmentsList");

  if (!attachments || !attachments.length) {
    container.html('<p class="form-text mb-0">No attachments.</p>');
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

function renderSubTicketActivities(activities) {
  const container = $("#subTicketActivityLog");

  if (!activities || !activities.length) {
    container.html('<p class="form-text mb-0">No activity yet.</p>');
    return;
  }

  const html = activities
    .map(
      (a) => `
      <div class="wk-timeline-item">
        <div class="wk-timeline-title">${escapeHtml(a.employeeName || "System")} · ${escapeHtml(
          (a.activityType || "").replace(/_/g, " ").toLowerCase()
        )}</div>
        ${a.description ? `<div class="wk-timeline-text">${escapeHtml(a.description)}</div>` : ""}
        <div class="wk-timeline-time">${formatDateTime(a.createdAt)}</div>
      </div>
    `
    )
    .join("");

  container.html(`<ul class="wk-timeline">${html}</ul>`);
}