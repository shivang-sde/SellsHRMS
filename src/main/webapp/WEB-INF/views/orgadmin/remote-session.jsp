<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<div class="container py-4">
  <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
    <div>
      <h3 class="mb-0">Remote session</h3>
      <p class="text-muted mb-0" id="remoteRefText">Loading…</p>
    </div>
    <button id="refreshRemoteSessionBtn" class="btn btn-outline-primary" type="button">
      <i class="fa-solid fa-rotate me-1"></i>Refresh
    </button>
  </div>

  <div id="remoteSessionStatus" class="mb-2" role="status" aria-live="polite">Loading session…</div>

  <div class="card mb-3">
    <div class="card-body">
      <dl class="row mb-0">
        <dt class="col-sm-3">Employee</dt><dd class="col-sm-9" id="rsEmployee">—</dd>
        <dt class="col-sm-3">Device</dt><dd class="col-sm-9" id="rsDevice">—</dd>
        <dt class="col-sm-3">Requester</dt><dd class="col-sm-9" id="rsRequester">—</dd>
        <dt class="col-sm-3">Organisation</dt><dd class="col-sm-9" id="rsOrg">—</dd>
        <dt class="col-sm-3">Session state</dt><dd class="col-sm-9" id="rsStatus">—</dd>
        <dt class="col-sm-3">Viewing</dt><dd class="col-sm-9" id="rsView">—</dd>
        <dt class="col-sm-3">Control</dt><dd class="col-sm-9" id="rsControl">—</dd>
        <dt class="col-sm-3">Consent</dt><dd class="col-sm-9" id="rsConsent">—</dd>
        <dt class="col-sm-3">Started</dt><dd class="col-sm-9" id="rsStarted">—</dd>
      </dl>
    </div>
  </div>

  <div class="card mb-3">
    <div class="card-body">
      <h5 class="card-title mb-3">Actions</h5>
      <div class="d-flex flex-wrap gap-2">
        <button id="rsViewTokenBtn" class="btn btn-primary btn-sm" type="button" style="display:none" disabled>
          <i class="fa-solid fa-eye me-1"></i>Get viewing pass
        </button>
        <button id="rsPresenterBtn" class="btn btn-outline-primary btn-sm" type="button" style="display:none" disabled>
          <i class="fa-solid fa-share-screen me-1"></i>Share my screen
        </button>
        <button id="rsControlRequestBtn" class="btn btn-warning btn-sm" type="button" style="display:none" disabled>
          <i class="fa-solid fa-keyboard me-1"></i>Request control
        </button>
        <button id="rsControlTokenBtn" class="btn btn-warning btn-sm" type="button" style="display:none" disabled>
          <i class="fa-solid fa-keyboard me-1"></i>Get control pass
        </button>
        <a id="rsConsentLink" class="btn btn-outline-secondary btn-sm" href="#" style="display:none">
          <i class="fa-solid fa-user-check me-1"></i>Employee consent screen
        </a>
        <button id="rsEndBtn" class="btn btn-outline-secondary btn-sm" type="button" style="display:none" disabled>End session</button>
        <button id="rsTerminateBtn" class="btn btn-danger btn-sm" type="button" style="display:none" disabled>
          <i class="fa-solid fa-octagon-xmark me-1"></i>Emergency terminate
        </button>
      </div>
      <p class="small text-muted mt-2 mb-0">A viewing pass cannot send keyboard or mouse input. A control pass exists only after the employee accepts a separate control request. Emergency termination revokes control on the server at once. Privacy: the current helper shares the whole monitor.</p>
      <div id="rsActionStatus" class="mt-2" role="status" aria-live="polite"></div>
      <div id="rsPassHint" class="small text-muted mt-1"></div>
    </div>
  </div>

  <div class="card">
    <div class="card-body">
      <h5 class="card-title mb-2">Audit trail</h5>
      <div id="rsAuditStatus" class="small text-muted mb-2">Not loaded.</div>
      <ul id="rsAuditList" class="list-group list-group-flush"></ul>
    </div>
  </div>
</div>
