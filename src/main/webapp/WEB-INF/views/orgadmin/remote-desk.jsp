<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<div class="container py-4">
  <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
    <div>
      <h3 class="mb-0">Remote Desk</h3>
      <p class="text-muted mb-0">Request to view an employee screen. Remote control is a separate request and needs the employee's explicit consent first.</p>
    </div>
    <button id="refreshRemoteBtn" class="btn btn-outline-primary" type="button">
      <i class="fa-solid fa-rotate me-1"></i>Refresh
    </button>
  </div>

  <div id="remoteAccessWarn" class="alert alert-warning" style="display:none"></div>

  <div id="remoteCreateCard" class="card mb-3" style="display:none">
    <div class="card-body">
      <h5 class="card-title mb-3">Request remote viewing</h5>
      <form id="remoteCreateForm">
        <div class="row g-2">
          <div class="col-12 col-md-6">
            <label class="form-label" for="remoteEmployee">Employee</label>
            <select id="remoteEmployee" class="form-select" required></select>
          </div>
          <div class="col-12 col-md-6">
            <label class="form-label" for="remoteDevice">Device label shown to the employee</label>
            <input id="remoteDevice" class="form-control" required maxlength="64" placeholder="e.g. laptop-42">
          </div>
        </div>
        <p class="text-muted small mt-2 mb-0">The employee must accept this request before you can view. Viewing never gives keyboard or mouse control. Privacy note: the current Connect helper shares the whole monitor, not one window.</p>
        <button class="btn btn-primary mt-3" type="submit">
          <i class="fa-solid fa-desktop me-1"></i>Request viewing
        </button>
        <span id="remoteCreateStatus" class="ms-2" role="status" aria-live="polite"></span>
      </form>
    </div>
  </div>

  <div id="remoteListStatus" class="mb-2" role="status" aria-live="polite">Loading sessions…</div>
  <div id="remoteList" class="row g-3"></div>
  <div id="remoteEmpty" class="alert alert-info" style="display:none">No remote sessions yet.</div>
</div>
