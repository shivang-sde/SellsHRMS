let allProjects = [];
let allEmployees = [];
let editingProjectId = null;
const empId = window.APP.EMPLOYEE_ID;

$(document).ready(async function () {
  await loadProjects();
  $("#searchInput").on("input", debounce(handleSearch, 500));
  $("#statusFilter, #typeFilter").on("change", filterProjects);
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

// =========================== LOAD PROJECTS ===========================
async function loadProjects() {
  try {
    loadingUtils.show("#projectsTable tbody");
    allProjects = await projectAPI.getByEmployee();
    renderProjects(allProjects || []);
  } catch (error) {
    console.error("Failed to load projects:", error);
    if (typeof showToast === "function") {
      showToast("error", error?.message || "Failed to load projects");
    }
  } finally {
    loadingUtils.hide();
  }
}

// =========================== RENDER ===========================
function renderProjects(projects) {
  const tbody = $("#projectsTable tbody");
  if (!projects || projects.length === 0) {
    tbody.html(`
      <tr>
        <td colspan="8" class="text-center text-muted py-5">
          <i class="fas fa-folder-open fa-2x mb-2 opacity-50 d-block"></i>
          <span class="small">No projects found</span>
        </td>
      </tr>
    `);
    return;
  }

  const html = projects
    .map(
      (p) => `
      <tr>
        <td class="ps-4">
          <a href="${window.APP.CONTEXT_PATH}/work/projects/${p.id}"
             class="fw-semibold text-slate-900 text-decoration-none">
            ${escapeHtml(p.name)}
          </a>
        </td>
        <td>
          <span class="badge bg-info bg-opacity-10 text-info border border-info border-opacity-25">
            ${escapeHtml(p.projectType || "-")}
          </span>
        </td>
        <td>${getStatusBadge(p.status)}</td>
        <td>${getPriorityBadge(p.priority)}</td>
        <td class="text-muted small tabular-nums">${formatDate(p.startDate)}</td>
        <td class="text-muted small tabular-nums">${formatDate(p.endDate)}</td>
        <td class="text-slate-700 small">${escapeHtml(p.createdByName || "-")}</td>
        <td class="text-end pe-4">
          <div class="btn-group btn-group-sm">
            <button type="button" class="btn btn-light text-primary" onclick="viewProject(${p.id})" title="View Details">
              <i class="fas fa-eye"></i>
            </button>
            <button type="button" class="btn btn-light text-warning" onclick="editProject(${p.id})" title="Edit">
              <i class="fas fa-edit"></i>
            </button>
            <button type="button" class="btn btn-light text-danger" onclick="deleteProject(${p.id})" title="Delete">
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

// =========================== OPEN MODAL ===========================
async function openProjectModal() {
  editingProjectId = null;
  $("#modalTitle").text("Add New Project");
  modalUtils.resetForm("projectModal");

  $('[name="status"]').val("PLANNING");
  $('[name="priority"]').val("MEDIUM");

  await loadSubordinatesForProject();
  modalUtils.open("projectModal");
}

// =========================== EDIT PROJECT ===========================
async function editProject(id) {
  try {
    loadingUtils.show();
    const project = await projectAPI.getById(id);
    editingProjectId = id;
    $("#modalTitle").text("Edit Project");
    modalUtils.resetForm("projectModal");

    Object.entries(project || {}).forEach(([key, value]) => {
      const el = $(`[name="${key}"]`);
      if (el.length) {
        if (el.attr("type") === "date" && value) {
          el.val(String(value).split("T")[0]);
        } else {
          el.val(value ?? "");
        }
      }
    });

    await loadSubordinatesForProject();

    if (project.projectManagerId) {
      $("#projectManagerSelect").val(project.projectManagerId);
    }
    if (project.projectTeamLeadId) {
      $("#projectTeamLeadSelect").val(project.projectTeamLeadId);
    }

    modalUtils.open("projectModal");
  } catch (error) {
    console.error(error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to load project details");
    }
  } finally {
    loadingUtils.hide();
  }
}

// =========================== SAVE PROJECT ===========================
async function saveProject() {
  const form = document.getElementById("projectForm");
  if (!form.checkValidity()) {
    form.reportValidity();
    return;
  }

  const formData = new FormData(form);
  const data = {};
  formData.forEach((v, k) => {
    data[k] = v || null;
  });

  try {
    loadingUtils.show();
    if (editingProjectId) {
      await projectAPI.update(editingProjectId, data);
      if (typeof showToast === "function") {
        showToast("success", "Project updated successfully");
      }
    } else {
      await projectAPI.create(data);
      if (typeof showToast === "function") {
        showToast("success", "Project created successfully");
      }
    }
    modalUtils.close("projectModal");
    await loadProjects();
  } catch (error) {
    console.error(error);
    if (typeof showToast === "function") {
      showToast("error", "Failed to save project");
    }
  } finally {
    loadingUtils.hide();
  }
}

// =========================== DELETE PROJECT ===========================
function deleteProject(id) {
  modalUtils.confirm(
    "Delete Project",
    "Are you sure you want to delete this project?",
    async () => {
      try {
        loadingUtils.show();
        await projectAPI.delete(id);
        if (typeof showToast === "function") {
          showToast("success", "Project deleted successfully");
        }
        await loadProjects();
      } catch (error) {
        if (typeof showToast === "function") {
          showToast("error", "Failed to delete project");
        }
      } finally {
        loadingUtils.hide();
      }
    }
  );
}

async function loadSubordinatesForProject() {
  try {
    const res = await employeeAPI.getSubordinates(
      window.APP.EMPLOYEE_ID,
      window.APP.ORG_ID
    );
    const subs = res || [];
    allEmployees = subs;

    const options = subs
      .map(
        (e) =>
          `<option value="${e.id}">${escapeHtml(e.fullName)} ${escapeHtml(
            e.employeeCode || ""
          )} (${escapeHtml(e.department || "N/A")} - ${escapeHtml(
            e.designation || ""
          )})</option>`
      )
      .join("");

    $("#projectManagerSelect")
      .html('<option value="">-- Default: You --</option>')
      .append(options);
    $("#projectTeamLeadSelect")
      .html('<option value="">Select Team Lead</option>')
      .append(options);
  } catch (err) {
    console.error("Failed to load subordinates:", err);
  }
}

// =========================== SEARCH + FILTER ===========================
async function handleSearch() {
  const keyword = $("#searchInput").val().trim();
  if (keyword.length < 2) {
    filterProjects();
    return;
  }

  try {
    const results = await projectAPI.search(keyword);
    renderProjects(results || []);
  } catch (error) {
    console.error("Search failed:", error);
  }
}

function filterProjects() {
  const status = $("#statusFilter").val();
  const type = $("#typeFilter").length ? $("#typeFilter").val() : "";

  let filtered = [...allProjects];
  if (status) filtered = filtered.filter((p) => p.status === status);
  if (type) filtered = filtered.filter((p) => p.projectType === type);
  renderProjects(filtered);
}

function resetFilters() {
  $("#searchInput, #statusFilter, #typeFilter").val("");
  renderProjects(allProjects);
}

// =========================== UTILITY ===========================
function debounce(func, delay) {
  let timeout;
  return function (...args) {
    clearTimeout(timeout);
    timeout = setTimeout(() => func.apply(this, args), delay);
  };
}

function viewProject(id) {
  window.location.href = `${window.APP.CONTEXT_PATH}/work/projects/${id}`;
}