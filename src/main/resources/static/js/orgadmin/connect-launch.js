(function () {
  const btn = document.getElementById('launchConnectBtn');
  const status = document.getElementById('launchStatus');

  function trimSlash(value) {
    return String(value || '').replace(/\\/+$/, '');
  }

  const CONNECT_API = trimSlash(btn && btn.dataset ? btn.dataset.connectApiBaseUrl : '');
  const CONNECT_APP = trimSlash(btn && btn.dataset ? btn.dataset.connectAppBaseUrl : '');

  function setStatus(msg, isError) {
    if (!status) return;
    status.textContent = msg;
    status.className = isError ? 'mt-3 text-danger' : 'mt-3 text-muted';
  }

  async function launch() {
    if (!CONNECT_API || !CONNECT_APP) {
      setStatus('Connect is not configured for this deployment.', true);
      return;
    }

    btn.disabled = true;
    setStatus('Preparing secure handoff...', false);

    // Open a new tab synchronously from the user click to avoid popup blockers.
    const newTab = window.open('about:blank', '_blank', 'noopener,noreferrer');
    if (!newTab) {
      setStatus('Popup blocked. Allow popups for this site and try again.', true);
      btn.disabled = false;
      return;
    }

    try {
      const userId = String((window.APP && window.APP.USER_ID) || '');
      const tenantId = String((window.APP && window.APP.ORG_ID) || '');
      if (!userId || !tenantId) throw new Error('Not authenticated');

      const hrRes = await fetch('/api/hrms/connect-handoff', {
        method: 'POST',
        credentials: 'same-origin',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ userId: userId, tenantId: tenantId })
      });
      const hrData = await hrRes.json().catch(() => ({}));
      if (!hrRes.ok) {
        throw new Error((hrData && hrData.message) || 'HRMS handoff failed');
      }
      const token = hrData.handoffToken;
      if (!token) throw new Error('No handoff token returned');

      setStatus('Exchanging handoff with Connect...', false);
      const exRes = await fetch(CONNECT_API + '/api/connect/exchange-handoff', {
        method: 'POST',
        credentials: 'include',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token: token })
      });
      const exData = await exRes.json().catch(() => ({}));
      if (!exRes.ok) {
        throw new Error((exData && exData.message) || 'Connect exchange failed');
      }
      setStatus('Opening Connect...', false);
      // Navigate the already-opened tab; the handoff token never appears in the URL.
      newTab.location.href = CONNECT_APP + '/chatapp';
    } catch (e) {
      // Close the blank tab on failure so the user is not left with an empty page.
      try { newTab.close(); } catch (_) { /* ignore */ }
      setStatus(e && e.message ? e.message : 'Launch failed', true);
      btn.disabled = false;
    }
  }

  if (btn) btn.addEventListener('click', launch);
})();