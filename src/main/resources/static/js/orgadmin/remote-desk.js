(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var listEl = document.getElementById('remoteList');
  var statusEl = document.getElementById('remoteListStatus');
  var emptyEl = document.getElementById('remoteEmpty');
  var createCard = document.getElementById('remoteCreateCard');
  var warnEl = document.getElementById('remoteAccessWarn');
  var employeeSel = document.getElementById('remoteEmployee');
  var employeeNames = {};
  var employeeEmails = {};

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function friendly(error) {
    var code = (error && error.code) || '';
    if (code === 'SOURCE_USER_UNMAPPED' || code === 'SOURCE_USER_UNVERIFIED') {
      return 'This account is not linked to Connect yet. Ask your administrator to complete the identity mapping.';
    }
    if (code === 'forbidden') {
      return 'You do not have the remote.view permission for this action.';
    }
    if (code === 'connect_unavailable' || code === 'CONNECT_UNAVAILABLE') {
      return 'Remote Desk is temporarily unavailable. Please try again shortly.';
    }
    if (code === 'principal_ineligible') {
      return 'Your account or organisation is not active.';
    }
    return 'Could not complete the request. Please refresh.';
  }

  function whenText(iso) {
    if (!iso) { return '—'; }
    return esc(String(iso).replace('T', ' ').slice(0, 16));
  }

  function employeeLabel(id) {
    var name = employeeNames[id];
    return name ? name : 'Employee';
  }

  function render(sessions) {
    listEl.innerHTML = '';
    emptyEl.style.display = sessions.length ? 'none' : 'block';
    sessions.forEach(function (s) {
      var col = document.createElement('div');
      col.className = 'col-12 col-md-6 col-xl-4';
      var employeeLine = esc(employeeLabel(s.employeeSourceUserId));
      var email = employeeEmails[s.employeeSourceUserId];
      if (email) { employeeLine += '<br><span class="text-muted">' + esc(email) + '</span>'; }
      var html = '<div class="card h-100"><div class="card-body">' +
        '<div class="d-flex justify-content-between align-items-start gap-2">' +
        '<h5 class="card-title mb-1">Remote session</h5>' +
        '<span class="badge text-bg-secondary">' + esc(s.status || '') + '</span></div>' +
        '<p class="text-muted small mb-2">Viewing: ' + esc(s.viewStatus || '—') +
        ' · Control: ' + esc(s.controlStatus || '—') + '</p>' +
        '<p class="small mb-2">Employee: ' + employeeLine +
        '<br>Device: ' + esc(s.deviceId || '—') +
        '<br>Started: ' + whenText(s.createdAt) + '</p>' +
        '<div class="d-flex flex-wrap gap-2">' +
        '<a class="btn btn-primary btn-sm" href="' + ctx + '/org/remote/' +
        encodeURIComponent(s.externalRemoteRef) + '">Open session</a>' +
        '<a class="btn btn-outline-secondary btn-sm" href="' + ctx + '/org/remote/' +
        encodeURIComponent(s.externalRemoteRef) + '/consent">Consent screen</a>' +
        '</div></div></div>';
      col.innerHTML = html;
      listEl.appendChild(col);
    });
  }

  function load() {
    statusEl.textContent = 'Loading sessions…';
    fetch(ctx + '/api/hrms/remote/eligible', { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        employeeNames = {};
        employeeEmails = {};
        employeeSel.innerHTML = '';
        (r.body.employees || []).forEach(function (e) {
          employeeNames[e.sourceUserId] = e.displayName || 'Employee';
          if (e.email) { employeeEmails[e.sourceUserId] = e.email; }
          var opt = document.createElement('option');
          opt.value = e.sourceUserId;
          opt.textContent = (e.displayName || 'Employee') + (e.email ? ' — ' + e.email : '');
          employeeSel.appendChild(opt);
        });
        if (!(r.body.employees || []).length) {
          var emptyOpt = document.createElement('option');
          emptyOpt.value = '';
          emptyOpt.textContent = 'No mapped employees available';
          employeeSel.appendChild(emptyOpt);
        }
        return fetch(ctx + '/api/hrms/remote/sessions', { credentials: 'same-origin' });
      })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        statusEl.textContent = '';
        createCard.style.display = r.body.canView ? 'block' : 'none';
        warnEl.style.display = r.body.canView ? 'none' : 'block';
        if (!r.body.canView) {
          warnEl.textContent = 'You do not have the remote.view permission. Ask your administrator to grant it.';
        }
        render(r.body.sessions || []);
      })
      .catch(function (err) {
        statusEl.innerHTML = '<span class="text-danger">' + esc(friendly(err)) + '</span>';
        render([]);
      });
  }

  var refresh = document.getElementById('refreshRemoteBtn');
  if (refresh) { refresh.addEventListener('click', load); }

  var form = document.getElementById('remoteCreateForm');
  var createStatus = document.getElementById('remoteCreateStatus');
  if (form) {
    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var body = {
        employeeSourceUserId: employeeSel.value,
        deviceId: document.getElementById('remoteDevice').value.trim()
      };
      createStatus.textContent = 'Sending request…';
      fetch(ctx + '/api/hrms/remote/sessions', {
        method: 'POST', credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
      }).then(function (res) {
        return res.json().then(function (data) { return { ok: res.ok, body: data }; });
      }).then(function (r) {
        if (!r.ok) {
          createStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>';
          return;
        }
        createStatus.innerHTML = '<span class="text-success">Request sent. Waiting for the employee.</span>';
        load();
      }).catch(function () {
        createStatus.innerHTML = '<span class="text-danger">Could not send the request.</span>';
      });
    });
  }

  load();
})();
