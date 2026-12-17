(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var path = window.location.pathname;
  var ref = path.split('/org/remote/')[1] || '';
  ref = decodeURIComponent(ref.split('/')[0] || '');

  var statusEl = document.getElementById('consentLoadStatus');
  var actionStatus = document.getElementById('consentActionStatus');

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function friendly(error) {
    var code = (error && error.code) || '';
    if (code === 'forbidden') { return 'Only the employee in this session can make this decision.'; }
    if (code === 'consent_unavailable') { return 'Consent signing is not set up on this server yet. No decision was recorded.'; }
    if (code === 'connect_unavailable' || code === 'CONNECT_UNAVAILABLE') { return 'Remote Desk is temporarily unavailable.'; }
    if (code === 'principal_ineligible') { return 'Your account or organisation is not active.'; }
    return 'Could not complete the request.';
  }

  function setText(id, value) {
    var el = document.getElementById(id);
    if (el) { el.textContent = value == null || value === '' ? '—' : String(value); }
  }

  function show(id, on) {
    var el = document.getElementById(id);
    if (el) { el.style.display = on ? '' : 'none'; }
  }

  function render(s) {
    document.getElementById('consentRefText').textContent = 'Session ' + (s.externalRemoteRef || ref);
    setText('cRequester', '#' + (s.requesterSourceUserId || '—'));
    setText('cOrg', s.sourceTenantId);
    setText('cEmployee', '#' + (s.employeeSourceUserId || '—'));
    setText('cDevice', s.deviceId);

    var access = '—';
    var effect = '—';
    if (s.status === 'PENDING_EMPLOYEE_CONSENT') {
      access = 'Viewing';
      effect = 'The requester can watch your whole monitor. They cannot send keyboard or mouse input.';
    } else if (s.status === 'CONTROL_PENDING') {
      access = 'Control';
      effect = 'The requester can view your whole monitor and send keyboard and mouse input on this device.';
    } else if (s.status === 'CONTROL_ACTIVE' || s.controlActive) {
      access = 'Control (active)';
      effect = 'Control is active now. You can withdraw consent below at any time.';
    } else if (s.viewActive) {
      access = 'Viewing (active)';
      effect = 'Viewing is active. Control is not granted unless you accept a separate control request.';
    }
    setText('cAccess', access);
    setText('cEffect', effect);
    setText('cState', s.status + ' · viewing: ' + s.viewStatus + ' · control: ' + s.controlStatus);
    var deadline = s.consentExpiresAt;
    if (s.status === 'CONTROL_PENDING' && s.controlConsentExpiresAt) { deadline = s.controlConsentExpiresAt; }
    setText('cDeadline', deadline ? String(deadline).replace('T', ' ').slice(0, 19) : '—');

    show('cAcceptViewBtn', s.status === 'PENDING_EMPLOYEE_CONSENT');
    show('cRejectViewBtn', s.status === 'PENDING_EMPLOYEE_CONSENT');
    show('cAcceptControlBtn', s.status === 'CONTROL_PENDING');
    show('cRejectControlBtn', s.status === 'CONTROL_PENDING');
    show('cWithdrawBtn', !!s.controlActive || s.status === 'CONTROL_PENDING');
    var terminal = ['REJECTED', 'CONSENT_WITHDRAWN', 'ENDED', 'EXPIRED', 'TERMINATED', 'FAILED'].indexOf(s.status) >= 0;
    show('cEndBtn', !terminal);
  }

  function load() {
    statusEl.textContent = 'Loading request…';
    fetch(ctx + '/api/hrms/remote/sessions/' + encodeURIComponent(ref), { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        statusEl.textContent = '';
        render(r.body);
      })
      .catch(function (err) {
        statusEl.innerHTML = '<span class="text-danger">' + esc(friendly(err)) + '</span>';
      });
  }

  function decide(access, decision) {
    actionStatus.textContent = 'Sending your decision…';
    fetch(ctx + '/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/consent', {
      method: 'POST', credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ access: access, decision: decision })
    }).then(function (res) {
      return res.json().then(function (body) { return { ok: res.ok, body: body }; });
    }).then(function (r) {
      if (!r.ok) {
        actionStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>';
        return;
      }
      actionStatus.innerHTML = '<span class="text-success">Decision recorded by the server.</span>';
      load();
    }).catch(function () {
      actionStatus.innerHTML = '<span class="text-danger">Could not send your decision.</span>';
    });
  }

  function endSession() {
    actionStatus.textContent = 'Ending session…';
    fetch(ctx + '/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/end', {
      method: 'POST', credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({})
    }).then(function (res) {
      return res.json().then(function (body) { return { ok: res.ok, body: body }; });
    }).then(function (r) {
      if (!r.ok) {
        actionStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>';
        return;
      }
      actionStatus.innerHTML = '<span class="text-success">Session ended.</span>';
      load();
    }).catch(function () {
      actionStatus.innerHTML = '<span class="text-danger">Could not end the session.</span>';
    });
  }

  function bind(id, fn) {
    var el = document.getElementById(id);
    if (el) { el.addEventListener('click', fn); }
  }

  bind('cAcceptViewBtn', function () { decide('view', 'accept'); });
  bind('cRejectViewBtn', function () { decide('view', 'reject'); });
  bind('cAcceptControlBtn', function () { decide('control', 'accept'); });
  bind('cRejectControlBtn', function () { decide('control', 'reject'); });
  bind('cWithdrawBtn', function () { decide('control', 'withdraw'); });
  bind('cEndBtn', endSession);

  load();
})();
