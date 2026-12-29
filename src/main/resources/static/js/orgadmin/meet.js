(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var listEl = document.getElementById('meetList');
  var statusEl = document.getElementById('meetListStatus');
  var emptyEl = document.getElementById('meetEmpty');
  var createCard = document.getElementById('meetCreateCard');
  var searchInput = document.getElementById('meetEmployeeSearch');
  var resultsEl = document.getElementById('meetEmployeeResults');
  var selectedEl = document.getElementById('meetSelectedEmployees');
  var searchStatus = document.getElementById('meetEmployeeSearchStatus');
  var selectedEmployees = [];
  var searchTimer = null;
  var searchResults = [];
  var activeResultIndex = -1;
  var joinStatusEl = document.getElementById('meetJoinStatus');
  var meetPage = document.getElementById('meetPage');

  function trimSlash(value) {
    return String(value || '').replace(/\/+$/, '');
  }

  var CONNECT_API = trimSlash(meetPage && meetPage.dataset ? meetPage.dataset.connectApiBaseUrl : '');
  var CONNECT_APP = trimSlash(meetPage && meetPage.dataset ? meetPage.dataset.connectAppBaseUrl : '');
  var CONNECT_APP_BASE = null;
  try {
    var connectUrl = new URL(CONNECT_APP);
    if (connectUrl.protocol === 'https:' || connectUrl.protocol === 'http:') {
      CONNECT_APP_BASE = trimSlash(connectUrl.href);
    }
  } catch (_) { /* CONNECT_APP_BASE stays null */ }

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

  function setJoinStatus(message, isError) {
    if (!joinStatusEl) { return; }
    joinStatusEl.innerHTML = isError ? '<span class="text-danger">' + esc(message) + '</span>' : esc(message);
  }

  function joinMeeting(meetingCode, button) {
    if (!CONNECT_API || !CONNECT_APP_BASE) {
      setJoinStatus('Connect is not configured for this deployment.', true);
      return;
    }
    if (!meetingCode) {
      setJoinStatus('This meeting is not ready to join yet.', true);
      return;
    }

    // Open the new tab synchronously from the click so popup blockers allow it.
    // The handoff token is exchanged by POST and never goes into a URL.
    var newTab = window.open('about:blank', '_blank');
    if (!newTab) {
      setJoinStatus('Popup blocked. Allow popups for this site and try again.', true);
      return;
    }
    var meetingUrl = CONNECT_APP_BASE + '/meet/' + encodeURIComponent(meetingCode);
    if (button) { button.disabled = true; }
    setJoinStatus('Preparing secure handoff...', false);

    Promise.resolve().then(function () {
      var userId = String((window.APP && window.APP.USER_ID) || '');
      var tenantId = String((window.APP && window.APP.ORG_ID) || '');
      if (!userId || !tenantId) { throw new Error('Not authenticated'); }
      return fetch(ctx + '/api/hrms/connect-handoff', {
        method: 'POST', credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ userId: userId, tenantId: tenantId })
      });
    }).then(function (res) {
      return res.json().catch(function () { return {}; })
        .then(function (body) { return { ok: res.ok, body: body }; });
    }).then(function (r) {
      if (!r.ok) {
        throw new Error((r.body && (r.body.message || r.body.error)) || 'HRMS handoff failed');
      }
      var token = r.body && r.body.handoffToken;
      if (!token) { throw new Error('No handoff token returned'); }
      setJoinStatus('Exchanging handoff with Connect...', false);
      return fetch(CONNECT_API + '/api/connect/exchange-handoff', {
        method: 'POST', credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token: token })
      });
    }).then(function (res) {
      return res.json().catch(function () { return {}; })
        .then(function (body) { return { ok: res.ok, body: body }; });
    }).then(function (r) {
      if (!r.ok) {
        throw new Error((r.body && (r.body.message || r.body.error)) || 'Connect exchange failed');
      }
      setJoinStatus('Opening Connect...', false);
      // Navigate only after the exchange succeeds. Connect's cookies from the
      // exchange authenticate the new tab on the Connect origin.
      newTab.location.href = meetingUrl;
    }).catch(function (error) {
      try { newTab.close(); } catch (_) { /* ignore */ }
      if (button) { button.disabled = false; }
      setJoinStatus((error && error.message) ? error.message : 'Could not open the meeting.', true);
    });
  }

  function isSelected(id) {
    return selectedEmployees.some(function (e) { return e.sourceUserId === id; });
  }

  function renderSelected() {
    selectedEl.innerHTML = '';
    selectedEmployees.forEach(function (e) {
      var chip = document.createElement('span');
      chip.className = 'badge text-bg-light border d-inline-flex align-items-center gap-1';
      chip.innerHTML = esc(e.displayName || 'Employee') +
        (e.email ? ' <span class="text-muted">(' + esc(e.email) + ')</span>' : '') +
        ' <button type="button" class="btn-close btn-close-sm" aria-label="Remove ' + esc(e.displayName || 'employee') + '"></button>';
      chip.querySelector('button').addEventListener('click', function () {
        selectedEmployees = selectedEmployees.filter(function (x) { return x.sourceUserId !== e.sourceUserId; });
        renderSelected();
      });
      selectedEl.appendChild(chip);
    });
  }

  function renderSearchResults() {
    resultsEl.innerHTML = '';
    if (!searchResults.length) {
      resultsEl.style.display = 'none';
      searchInput.setAttribute('aria-expanded', 'false');
      return;
    }
    searchResults.forEach(function (e, index) {
      var button = document.createElement('button');
      button.type = 'button';
      button.className = 'list-group-item list-group-item-action' + (index === activeResultIndex ? ' active' : '');
      button.setAttribute('role', 'option');
      button.innerHTML = '<span class="fw-semibold">' + esc(e.displayName || 'Employee') + '</span>' +
        (e.email ? '<br><small class="text-muted">' + esc(e.email) + '</small>' : '');
      if (isSelected(e.sourceUserId)) {
        button.disabled = true;
        button.classList.add('disabled');
      }
      button.addEventListener('click', function () {
        if (isSelected(e.sourceUserId)) { return; }
        selectedEmployees.push({ sourceUserId: e.sourceUserId, displayName: e.displayName, email: e.email });
        renderSelected();
        searchInput.value = '';
        searchResults = [];
        renderSearchResults();
        searchStatus.textContent = 'Added ' + (e.displayName || 'employee') + '.';
      });
      resultsEl.appendChild(button);
    });
    resultsEl.style.display = 'block';
    searchInput.setAttribute('aria-expanded', 'true');
  }

  function runSearch() {
    var query = searchInput.value.trim();
    if (query.length < 2) {
      searchResults = [];
      renderSearchResults();
      searchStatus.textContent = query.length ? 'Type at least 2 characters.' : '';
      return;
    }
    searchStatus.textContent = 'Searching…';
    fetch(ctx + '/api/hrms/meet/employees?query=' + encodeURIComponent(query), { credentials: 'same-origin' })
      .then(function (res) {
        return res.json().then(function (body) { return { ok: res.ok, body: body }; });
      })
      .then(function (r) {
        if (!r.ok) { throw r.body; }
        searchResults = r.body.employees || [];
        activeResultIndex = searchResults.length ? 0 : -1;
        renderSearchResults();
        if (!searchResults.length) {
          searchStatus.textContent = 'No matching employees.';
        } else {
          searchStatus.textContent = searchResults.length + ' result' + (searchResults.length === 1 ? '' : 's') + '.';
        }
      })
      .catch(function (err) {
        searchResults = [];
        renderSearchResults();
        searchStatus.innerHTML = '<span class="text-danger">' + esc(friendly(err)) + '</span>';
      });
  }

  if (searchInput) {
    searchInput.addEventListener('input', function () {
      clearTimeout(searchTimer);
      searchTimer = setTimeout(runSearch, 300);
    });
    searchInput.addEventListener('keydown', function (ev) {
      if (ev.key === 'ArrowDown') {
        if (searchResults.length) {
          activeResultIndex = Math.min(activeResultIndex + 1, searchResults.length - 1);
          renderSearchResults();
          ev.preventDefault();
        }
      } else if (ev.key === 'ArrowUp') {
        if (searchResults.length) {
          activeResultIndex = Math.max(activeResultIndex - 1, 0);
          renderSearchResults();
          ev.preventDefault();
        }
      } else if (ev.key === 'Enter') {
        if (activeResultIndex >= 0 && searchResults[activeResultIndex]) {
          var item = resultsEl.querySelectorAll('button')[activeResultIndex];
          if (item && !item.disabled) { item.click(); }
          ev.preventDefault();
        }
      } else if (ev.key === 'Escape') {
        searchResults = [];
        renderSearchResults();
      }
    });
    document.addEventListener('click', function (ev) {
      if (!resultsEl.contains(ev.target) && ev.target !== searchInput) {
        searchResults = [];
        renderSearchResults();
      }
    });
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
        if (m.meetingCode) {
          html += '<button class="btn btn-primary btn-sm" type="button" data-join data-meeting-code="' +
            esc(m.meetingCode) + '"><i class="fa-solid fa-video me-1"></i>Join</button>';
        } else {
          html += '<button class="btn btn-outline-secondary btn-sm" type="button" disabled' +
            ' title="The meeting link is not ready yet.">' +
            '<i class="fa-solid fa-video me-1"></i>Join unavailable</button>';
        }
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
    var join = ev.target.closest('[data-join]');
    var retry = ev.target.closest('[data-retry]');
    var cancel = ev.target.closest('[data-cancel]');
    if (join) {
      joinMeeting(join.dataset.meetingCode || '', join);
      return;
    }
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
        var ref = r.body.externalMeetingRef || r.body.externalMeetingRef;
        var toInvite = selectedEmployees.slice();
        if (!ref || !toInvite.length) {
          createStatus.innerHTML = '<span class="text-success">Created.</span>';
          selectedEmployees = [];
          renderSelected();
          form.reset();
          load();
          return;
        }
        createStatus.textContent = 'Inviting selected employees…';
        var inviteChain = Promise.resolve();
        toInvite.forEach(function (e) {
          inviteChain = inviteChain.then(function () {
            return fetch(ctx + '/api/hrms/meet/' + encodeURIComponent(ref) + '/invitations', {
              method: 'POST', credentials: 'same-origin',
              headers: { 'Content-Type': 'application/json' },
              body: JSON.stringify({ participantSourceUserId: e.sourceUserId })
            }).then(function (res) {
              return res.json().then(function (data) { return { ok: res.ok, body: data }; });
            }).catch(function () { return { ok: false, body: {} }; });
          });
        });
        inviteChain.then(function () {
          createStatus.innerHTML = '<span class="text-success">Created and invitations sent.</span>';
          selectedEmployees = [];
          renderSelected();
          form.reset();
          load();
        });
      }).catch(function () {
        createStatus.innerHTML = '<span class="text-danger">Could not create the meeting.</span>';
      });
    });
  }

  load();
})();
