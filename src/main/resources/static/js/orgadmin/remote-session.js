(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var path = window.location.pathname;
  var ref = path.split('/org/remote/')[1] || '';
  ref = decodeURIComponent(ref.split('/')[0] || '');

  var statusEl = document.getElementById('remoteSessionStatus');
  var actionStatus = document.getElementById('rsActionStatus');
  var passHint = document.getElementById('rsPassHint');
  var auditStatus = document.getElementById('rsAuditStatus');
  var auditList = document.getElementById('rsAuditList');
  var current = null;
  var canControl = false;
  // Passes live in memory only. They are never written to local storage or a URL.
  var lastPass = null;

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function friendly(error) {
    var code = (error && error.code) || '';
    if (code === 'forbidden') { return 'You do not have permission for that action.'; }
    if (code === 'CONTROL_NOT_ACTIVE') { return 'Control is not active. The employee must accept a control request first.'; }
    if (code === 'VIEW_NOT_ACTIVE') { return 'Viewing is not active yet.'; }
    if (code === 'connect_unavailable' || code === 'CONNECT_UNAVAILABLE') { return 'Remote Desk is temporarily unavailable.'; }
    if (code === 'principal_ineligible') { return 'Your account or organisation is not active.'; }
    return 'Could not complete the request.';
  }

  function setText(id, value) {
    var el = document.getElementById(id);
    if (el) { el.textContent = value == null || value === '' ? '—' : String(value); }
  }

  function showButton(id, show, enabled) {
    var el = document.getElementById(id);
    if (!el) { return; }
    el.style.display = show ? '' : 'none';
    el.disabled = !enabled;
  }

  function render(s) {
    current = s;
    canControl = !!s.canControl;
    document.getElementById('remoteRefText').textContent = 'Session ' + (s.externalRemoteRef || ref);
    setText('rsEmployee', '#' + (s.employeeSourceUserId || '—'));
    setText('rsDevice', s.deviceId);
    setText('rsRequester', '#' + (s.requesterSourceUserId || '—'));
    setText('rsOrg', s.sourceTenantId);
    setText('rsStatus', s.status);
    setText('rsView', s.viewStatus);
    setText('rsControl', s.controlStatus + (s.controlActive ? ' (active)' : ''));
    var consent = '—';
    if (s.status === 'PENDING_EMPLOYEE_CONSENT') { consent = 'Waiting for employee viewing decision'; }
    else if (s.status === 'CONTROL_PENDING') { consent = 'Waiting for employee control decision'; }
    else if (s.controlActive) { consent = 'Control consent active'; }
    else if (s.viewActive) { consent = 'Viewing accepted; control not granted'; }
    setText('rsConsent', consent);
    setText('rsStarted', s.createdAt ? String(s.createdAt).replace('T', ' ').slice(0, 19) : null);

    var terminal = ['REJECTED', 'CONSENT_WITHDRAWN', 'ENDED', 'EXPIRED', 'TERMINATED', 'FAILED'].indexOf(s.status) >= 0;
    var viewReady = !terminal && s.viewStatus === 'ACTIVE';
    showButton('rsViewTokenBtn', viewReady, viewReady);
    showButton('rsPresenterBtn', viewReady, viewReady);
    showButton('rsControlRequestBtn', viewReady && s.status === 'VIEW_ACTIVE', viewReady && s.status === 'VIEW_ACTIVE' && canControl);
    if (viewReady && !canControl && s.status === 'VIEW_ACTIVE') {
      actionStatus.innerHTML = '<span class="text-muted">You have viewing access only. Control needs the remote.control permission and a separate employee accept.</span>';
    }
    showButton('rsControlTokenBtn', s.status === 'CONTROL_ACTIVE', s.status === 'CONTROL_ACTIVE' && canControl);
    var consentLink = document.getElementById('rsConsentLink');
    if (consentLink) {
      consentLink.href = ctx + '/org/remote/' + encodeURIComponent(ref) + '/consent';
      consentLink.style.display = '';
    }
    showButton('rsEndBtn', !terminal, !terminal);
    showButton('rsTerminateBtn', !terminal, !terminal);
  }

  function load() {
    statusEl.textContent = 'Loading session…';
    fetch(ctx + '/api/hrms/remote/sessions/' + encodeURIComponent(ref), { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        statusEl.textContent = '';
        render(r.body);
        loadAudit();
      })
      .catch(function (err) {
        statusEl.innerHTML = '<span class="text-danger">' + esc(friendly(err)) + '</span>';
      });
  }

  function loadAudit() {
    auditStatus.textContent = 'Loading audit trail…';
    fetch(ctx + '/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/audit', { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        auditList.innerHTML = '';
        if (!r.ok) {
          auditStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>';
          return;
        }
        auditStatus.textContent = '';
        (r.body.events || []).forEach(function (e) {
          var li = document.createElement('li');
          li.className = 'list-group-item small';
          li.textContent = (e.createdAt ? String(e.createdAt).replace('T', ' ').slice(0, 19) + ' · ' : '') +
            e.eventType + ' · ' + e.outcome;
          auditList.appendChild(li);
        });
      })
      .catch(function () {
        auditStatus.textContent = 'Audit trail unavailable.';
      });
  }

  function act(url, body, done) {
    actionStatus.textContent = 'Working…';
    fetch(ctx + url, {
      method: 'POST', credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body || {})
    }).then(function (res) {
      return res.json().then(function (data) { return { ok: res.ok, body: data }; });
    }).then(function (r) {
      if (!r.ok) {
        actionStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>';
        return;
      }
      actionStatus.innerHTML = '<span class="text-success">Done.</span>';
      if (done) { done(r.body); }
      load();
    }).catch(function () {
      actionStatus.innerHTML = '<span class="text-danger">Could not complete the request.</span>';
    });
  }

  function passDone(label) {
    return function (pass) {
      lastPass = pass;
      passHint.textContent = label + ' issued for this page only (role: ' + (pass.role || '—') + '). It is kept in memory and not stored.';
    };
  }

  function bind(id, fn) {
    var el = document.getElementById(id);
    if (el) { el.addEventListener('click', fn); }
  }

  bind('rsViewTokenBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/view-token', { device: 'hrms-web' }, passDone('Viewing pass'));
  });
  bind('rsPresenterBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/presenter-token', { device: 'hrms-web' }, passDone('Presenter pass'));
  });
  bind('rsControlRequestBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/control-request', {}, null);
  });
  bind('rsControlTokenBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/control-token', { device: 'hrms-web' }, passDone('Control pass'));
  });
  bind('rsEndBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/end', {}, null);
  });
  bind('rsTerminateBtn', function () {
    act('/api/hrms/remote/sessions/' + encodeURIComponent(ref) + '/terminate', { reason: 'hrms_ui' }, null);
  });

  var refresh = document.getElementById('refreshRemoteSessionBtn');
  if (refresh) { refresh.addEventListener('click', load); }

  load();
})();
