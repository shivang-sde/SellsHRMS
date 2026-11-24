<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<c:set var="pageTitle" value="Organisations" />
<c:set var="pageScript" value="organisation-list" />

<div class="container-fluid py-4 emp-dashboard-page">

  <!-- Page Header -->
  <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
    <div>
      <h2 class="fw-bold text-slate-900 mb-1">
        <i class="fas fa-building me-2 text-primary"></i>Organisations Management
      </h2>
      <p class="text-muted small mb-0">Overview and control of all registered entities.</p>
    </div>
    <a class="btn btn-dark rounded-pill px-4 py-2 fw-semibold shadow-sm"
       href="${pageContext.request.contextPath}/superadmin/create-organisation">
      <i class="fas fa-plus me-2"></i>Add Organisation
    </a>
  </div>

  <!-- Search & Filter Card -->
  <div class="card border-0 shadow-sm rounded-4 mb-4">
    <div class="card-body p-3 p-md-4">
      <div class="row g-3 align-items-center">
        <div class="col-md-5 col-lg-4">
          <div class="input-group">
            <span class="input-group-text bg-slate-50 border-end-0 text-muted">
              <i class="fa fa-search"></i>
            </span>
            <input type="text" id="orgSearchInput" class="form-control border-start-0 bg-slate-50"
                   placeholder="Search by name, domain, or email...">
          </div>
        </div>
      </div>
    </div>
  </div>

  <!-- Organisations Table Card -->
  <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
    <div class="card-body p-0">
      <div class="table-responsive">
        <table id="orgTable" class="table table-hover align-middle mb-0">
          <thead class="bg-slate-50 border-bottom">
            <tr class="text-muted small fw-bold">
              <th class="ps-4">ID</th>
              <th>ORGANISATION</th>
              <th>DOCUMENTS</th>
              <th>STATUS &amp; VERIFICATION</th>
              <th>CAPACITY</th>
              <th>VALIDITY</th>
              <th class="text-end pe-4">ACTIONS</th>
            </tr>
          </thead>
          <tbody id="orgTableBody">
          </tbody>
        </table>
      </div>
    </div>
  </div>
</div>

<!-- Edit Organisation Modal -->
<div class="modal fade" id="editOrgModal" tabindex="-1" aria-labelledby="editOrgModalLabel" aria-hidden="true">
  <div class="modal-dialog modal-lg modal-dialog-scrollable">
    <div class="modal-content border-0 shadow rounded-4">
      <div class="modal-header border-bottom px-4 py-3">
        <h5 class="modal-title fw-bold text-slate-900" id="editOrgModalLabel">Edit Organisation</h5>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
      </div>

      <div class="modal-body p-4">
        <form id="editOrgForm" class="row g-3">
          <h6 class="fw-bold text-primary text-uppercase small ls-1 mb-1">Organisation Details</h6>
          <input type="hidden" id="editOrgId">

          <div class="col-md-6">
            <label for="editOrgName" class="form-label small fw-semibold text-slate-700">Organisation Name</label>
            <input id="editOrgName" class="form-control" required>
          </div>

          <div class="col-md-6">
            <label for="editOrgDomain" class="form-label small fw-semibold text-slate-700">Domain</label>
            <input id="editOrgDomain" class="form-control" required>
          </div>

          <div class="col-md-6">
            <label for="editOrgEmail" class="form-label small fw-semibold text-slate-700">Contact Email</label>
            <input id="editOrgEmail" type="email" class="form-control" required>
          </div>

          <div class="col-md-6">
            <label for="editOrgPhone" class="form-label small fw-semibold text-slate-700">Contact Phone</label>
            <input id="editOrgPhone" class="form-control">
          </div>

          <div class="col-md-4">
            <label for="editOrgAddress" class="form-label small fw-semibold text-slate-700">Address</label>
            <input id="editOrgAddress" class="form-control">
          </div>

          <div class="col-md-4">
            <label for="editOrgCountry" class="form-label small fw-semibold text-slate-700">Country</label>
            <input id="editOrgCountry" class="form-control">
          </div>

          <div class="col-md-4">
            <label for="editLogoUrl" class="form-label small fw-semibold text-slate-700">Logo URL</label>
            <input id="editLogoUrl" class="form-control">
          </div>

          <div class="col-md-4">
            <label for="editOrgPan" class="form-label small fw-semibold text-slate-700">PAN</label>
            <input id="editOrgPan" class="form-control" required>
          </div>

          <div class="col-md-4">
            <label for="editOrgTan" class="form-label small fw-semibold text-slate-700">TAN</label>
            <input id="editOrgTan" class="form-control" required>
          </div>

          <div class="col-md-4">
            <label for="editMaxEmployees" class="form-label small fw-semibold text-slate-700">Max Employees</label>
            <input id="editMaxEmployees" type="number" class="form-control" required>
          </div>

          <div class="col-md-4">
            <label for="editValidity" class="form-label small fw-semibold text-slate-700">Validity</label>
            <input id="editValidity" type="date" class="form-control" required>
          </div>

          <!-- ADMIN SECTION (Disabled for edit) -->
          <div class="col-12 mt-4 pt-2 border-top">
            <h6 class="fw-bold text-muted text-uppercase small ls-1 mb-0">Admin Details (Not Editable)</h6>
          </div>

          <div class="col-md-6">
            <label for="editAdminFullName" class="form-label small fw-semibold text-muted">Full Name</label>
            <input id="editAdminFullName" class="form-control bg-slate-50" disabled>
          </div>

          <div class="col-md-6">
            <label for="editAdminEmail" class="form-label small fw-semibold text-muted">Email</label>
            <input id="editAdminEmail" type="email" class="form-control bg-slate-50" disabled>
          </div>
        </form>
      </div>

      <div class="modal-footer border-top px-4 py-3">
        <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
        <button id="saveOrgBtn" type="button" class="btn btn-dark rounded-pill px-4 fw-semibold">Save Changes</button>
      </div>
    </div>
  </div>
</div>

<!-- Manage Modules Modal -->
<div class="modal fade" id="manageModulesModal" tabindex="-1" aria-labelledby="manageModulesLabel" aria-hidden="true">
  <div class="modal-dialog modal-lg">
    <div class="modal-content border-0 shadow rounded-4">
      <div class="modal-header border-bottom px-4 py-3">
        <h5 class="modal-title fw-bold text-slate-900" id="manageModulesLabel">Manage Modules for Organisation</h5>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
      </div>

      <div class="modal-body p-4">
        <form id="manageModulesForm" class="row g-3"></form>
      </div>

      <div class="modal-footer border-top px-4 py-3">
        <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
        <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" id="saveModulesBtn">Save Changes</button>
      </div>
    </div>
  </div>
</div>

<style>
  .text-slate-700 { color: #334155 !important; }
  .text-slate-900 { color: #0f172a !important; }
  .bg-slate-50 { background-color: #f8fafc !important; }

  .bg-soft-success {
    background-color: #dcfce7 !important;
    color: #15803d !important;
    border: 1px solid #bbf7d0;
  }

  .bg-soft-danger {
    background-color: #fee2e2 !important;
    color: #b91c1c !important;
    border: 1px solid #fecaca;
  }

  .x-small {
    font-size: 0.75rem;
  }

  .ls-1 {
    letter-spacing: 0.05em;
  }

  .dropdown-menu {
    border: 1px solid #e2e8f0;
    border-radius: 0.75rem;
    box-shadow: 0 10px 25px -5px rgba(15, 23, 42, 0.1);
  }

  .dropdown-menu .dropdown-item {
    font-size: 0.85rem;
    padding: 0.45rem 1rem;
    transition: background-color 0.15s ease;
  }

  .dropdown-menu .dropdown-item:hover {
    background-color: #f1f5f9;
  }

  .module-item.disabled-module {
    opacity: 0.65;
  }

  /* Organisation table layout */
  #orgTable {
    width: 100%;
    table-layout: fixed;
    border-collapse: collapse;
  }

  #orgTable th,
  #orgTable td {
    vertical-align: middle !important;
    box-sizing: border-box;
    border-color: #f1f5f9;
  }

  #orgTable thead th {
    border-top: none;
    text-transform: uppercase;
    letter-spacing: 0.05em;
    white-space: nowrap;
    font-size: 0.72rem;
    padding-top: 0.85rem;
    padding-bottom: 0.85rem;
  }

  /* Explicit column widths: total = 100% */
  #orgTable th:nth-child(1), #orgTable td:nth-child(1) { width: 5%; }
  #orgTable th:nth-child(2), #orgTable td:nth-child(2) { width: 16%; }
  #orgTable th:nth-child(3), #orgTable td:nth-child(3) { width: 27%; }
  #orgTable th:nth-child(4), #orgTable td:nth-child(4) { width: 17%; }
  #orgTable th:nth-child(5), #orgTable td:nth-child(5) { width: 12%; }
  #orgTable th:nth-child(6), #orgTable td:nth-child(6) { width: 13%; }
  #orgTable th:nth-child(7), #orgTable td:nth-child(7) { width: 10%; text-align: right; }

  /* Organisation details */
  #orgTable td:nth-child(2),
  #orgTable td:nth-child(2) .fw-bold {
    overflow-wrap: anywhere;
  }

  /* Documents column */
  #orgTable td:nth-child(3) {
    overflow: hidden;
  }

  .documents-container {
    display: flex;
    flex-direction: column;
    gap: 0.45rem;
    min-width: 0;
    width: 100%;
  }

  .doc-row {
    display: grid;
    grid-template-columns: 54px minmax(0, 1fr) auto;
    align-items: center;
    gap: 0.4rem;
    min-width: 0;
    font-size: 0.78rem;
  }

  .doc-label {
    min-width: 0;
    color: #64748b;
    font-weight: 600;
  }

  .doc-value {
    min-width: 0;
    overflow-wrap: anywhere;
    word-break: break-word;
  }

  .doc-row .btn {
    white-space: nowrap;
    flex-shrink: 0;
  }

  /* Verification, capacity & validity */
  #orgTable td:nth-child(4),
  #orgTable td:nth-child(5),
  #orgTable td:nth-child(6) {
    overflow-wrap: anywhere;
    font-size: 0.8rem;
  }

  .verification-summary {
    font-size: 0.8rem;
    color: #64748b;
  }

  #orgTable tbody tr {
    transition: background-color 0.2s ease;
  }

  #orgTable tbody tr:hover {
    background-color: #f8fafc;
  }

  @media (max-width: 992px) {
    #orgTable {
      min-width: 1050px;
    }

    .table-responsive {
      overflow-x: auto;
    }
  }
</style>