<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<div class="container py-4">
  <div class="mb-3">
    <h3 class="mb-0">Remote access request</h3>
    <p class="text-muted mb-0" id="consentRefText">Loading…</p>
  </div>

  <div id="consentLoadStatus" class="mb-2" role="status" aria-live="polite">Loading request…</div>

  <div class="card mb-3">
    <div class="card-body">
      <dl class="row mb-0">
        <dt class="col-sm-3">Who asks</dt><dd class="col-sm-9" id="cRequester">—</dd>
        <dt class="col-sm-3">Organisation</dt><dd class="col-sm-9" id="cOrg">—</dd>
        <dt class="col-sm-3">Employee</dt><dd class="col-sm-9" id="cEmployee">—</dd>
        <dt class="col-sm-3">Device</dt><dd class="col-sm-9" id="cDevice">—</dd>
        <dt class="col-sm-3">Kind of access</dt><dd class="col-sm-9" id="cAccess">—</dd>
        <dt class="col-sm-3">What they can do</dt><dd class="col-sm-9" id="cEffect">—</dd>
        <dt class="col-sm-3">Current state</dt><dd class="col-sm-9" id="cState">—</dd>
        <dt class="col-sm-3">Consent deadline</dt><dd class="col-sm-9" id="cDeadline">—</dd>
      </dl>
    </div>
  </div>

  <div class="alert alert-warning">
    <strong>Privacy:</strong> the current Connect helper shares the <strong>whole monitor</strong>, not one window.
    You will see a visible session state while sharing is active. You can end the session at any time.
    No one can view your screen without your accept here, and no one can control your keyboard or mouse
    without a separate control accept from you.
  </div>

  <div class="card">
    <div class="card-body">
      <h5 class="card-title mb-3">Your decision</h5>
      <div class="d-flex flex-wrap gap-2">
        <button id="cAcceptViewBtn" class="btn btn-success btn-sm" type="button" style="display:none">
          <i class="fa-solid fa-eye me-1"></i>Accept viewing
        </button>
        <button id="cRejectViewBtn" class="btn btn-outline-danger btn-sm" type="button" style="display:none">Reject viewing</button>
        <button id="cAcceptControlBtn" class="btn btn-warning btn-sm" type="button" style="display:none">
          <i class="fa-solid fa-keyboard me-1"></i>Accept control
        </button>
        <button id="cRejectControlBtn" class="btn btn-outline-danger btn-sm" type="button" style="display:none">Reject control</button>
        <button id="cWithdrawBtn" class="btn btn-danger btn-sm" type="button" style="display:none">
          <i class="fa-solid fa-hand me-1"></i>Withdraw control consent
        </button>
        <button id="cEndBtn" class="btn btn-outline-secondary btn-sm" type="button" style="display:none">End session</button>
      </div>
      <p class="small text-muted mt-2 mb-0">Withdrawing control consent stops keyboard and mouse input at once. Viewing consent and control consent are two separate decisions. You can also report that your device disconnected, which voids any control grant.</p>
      <div id="consentActionStatus" class="mt-2" role="status" aria-live="polite"></div>
    </div>
  </div>
</div>
