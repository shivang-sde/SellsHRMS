(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var listEl = document.getElementById('meetList');
  var statusEl = document.getElementById('meetListStatus');
  var emptyEl = document.getElementById('meetEmpty');
  var createCard = document.getElementById('meetCreateCard');

  function esc(value) {
    return String(value == null ? '' : value)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function friendly(error) {
    var code = (error && error.code) || '';
    if (code === 'SOURCE_USER_UNMAPPED' || code === 'SOURCE_USER_UNVERIFIED') {
      return 'Your HRMS account is not linked to Connect yet. Ask your administrator to complete the identity mapping.';
    }
    if (code === 'connect_unavailable' || code === 'CONNECT_UNAVAILABLE') {
      return 'Meet is temporarily unavailable. Please try again shortly.';
    }
    if (code === 'principal_ineligible') {
      return 'Your account or organisation is not active.';
    }
    return 'Could not load meetings. Please refresh.';
  }

  function whenText(m) {
    if (m.startsAt) { return esc(m.startsAt.replace('T', ' ').slice(0, 16)); }
    return 'Any time';
  }

  function render(meetings) {
    listEl.innerHTML = '';
    emptyEl.style.display = meetings.length ? 'none' : 'block';
    meetings.forEach(function (m) {
      var col = document.createElement('div');
      col.className = 'col-12 col-md-6 col-xl-4';
      var local = m.localSyncStatus;
      var html = '<div class="card h-100"><div class="card-body">' +
        '<div class="d-flex justify-content-between align-items-start gap-2">' +
        '<h5 class="card-title mb-1">' + esc(m.title || 'Untitled meeting') + '</h5>' +
        '<span class="badge text-bg-secondary">' + esc(m.status || '') + '</span></div>' +
        '<p class="text-muted small mb-2">' + whenText(m) + ' · ' + esc(m.durationMin || 30) + ' min</p>';
      if (m.description) { html += '<p class="small">' + esc(m.description) + '</p>'; }
      if (local) {
        html += '<p class="small text-warning">Sync: ' + esc(local) + '</p>';
      }
      html += '<div class="d-flex flex-wrap gap-2">';
      if (m.status !== 'cancelled' && m.status !== 'ended' && !local) {
        html += '<a class="btn btn-primary btn-sm" href="' + ctx +
          '/org/meet/' + encodeURIComponent(m.externalMeetingRef) + '/room">' +
          '<i class="fa-solid fa-video me-1"></i>Join</a>';
      }
      if (m.myRole === 'host' && local === 'FAILED') {
        html += '<button class="btn btn-warning btn-sm" type="button" data-retry="' +
          esc(m.externalMeetingRef) + '">Retry sync</button>';
      }
      if (m.myRole === 'host' && m.status === 'scheduled') {
        html += '<button class="btn btn-outline-danger btn-sm" type="button" data-cancel="' +
          esc(m.externalMeetingRef) + '">Cancel</button>';
      }
      html += '</div></div></div>';
      col.innerHTML = html;
      listEl.appendChild(col);
    });
  }

  function load() {
    statusEl.textContent = 'Loading meetings…';
    fetch(ctx + '/api/hrms/meet', { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        statusEl.textContent = '';
        createCard.style.display = r.body.canCreate ? 'block' : 'none';
        render(r.body.meetings || []);
      })
      .catch(function (err) {
        statusEl.innerHTML = '<span class="text-danger">' + esc(friendly(err)) + '</span>';
        render([]);
      });
  }

  listEl.addEventListener('click', function (ev) {
    var retry = ev.target.closest('[data-retry]');
    var cancel = ev.target.closest('[data-cancel]');
    if (retry) {
      fetch(ctx + '/api/hrms/meet/' + encodeURIComponent(retry.dataset.retry) + '/retry-sync',
        { method: 'POST', credentials: 'same-origin' }).then(load);
    }
    if (cancel) {
      fetch(ctx + '/api/hrms/meet/' + encodeURIComponent(cancel.dataset.cancel) + '/cancel',
        { method: 'POST', credentials: 'same-origin' }).then(load);
    }
  });

  var refresh = document.getElementById('refreshMeetBtn');
  if (refresh) { refresh.addEventListener('click', load); }

  var form = document.getElementById('meetCreateForm');
  var createStatus = document.getElementById('meetCreateStatus');
  if (form) {
    form.addEventListener('submit', function (ev) {
      ev.preventDefault();
      var startsAt = document.getElementById('meetStartsAt').value;
      var body = {
        title: document.getElementById('meetTitle').value.trim(),
        description: document.getElementById('meetDescription').value.trim() || null,
        durationMin: Number(document.getElementById('meetDuration').value || 30),
        timezone: document.getElementById('meetTimezone').value.trim() || 'Asia/Kolkata',
        waitingRoom: true
      };
      if (startsAt) { body.startsAt = startsAt + ':00'; }
      createStatus.textContent = 'Creating…';
      fetch(ctx + '/api/hrms/meet', {
        method: 'POST', credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body)
      }).then(function (res) {
        return res.json().then(function (data) { return { ok: res.ok, body: data }; });
      }).then(function (r) {
        if (!r.ok) { createStatus.innerHTML = '<span class="text-danger">' + esc(friendly(r.body)) + '</span>'; return; }
        createStatus.innerHTML = '<span class="text-success">Created.</span>';
        form.reset();
        load();
      }).catch(function () {
        createStatus.innerHTML = '<span class="text-danger">Could not create the meeting.</span>';
      });
    });
  }

  load();
})();
