(function () {
  const CONNECT_API = 'http://localhost:3200';
  const CONNECT_APP = 'http://localhost:5190';
  const btn = document.getElementById('launchConnectBtn');
  const status = document.getElementById('launchStatus');

  function setStatus(msg, isError) {
    if (!status) return;
    status.textContent = msg;
    status.className = isError ? 'mt-3 text-danger' : 'mt-3 text-muted';
  }

  async function launch() {
    btn.disabled = true;
    setStatus('Preparing secure handoff...', false);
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
      setStatus('Redirecting to Connect...', false);
      window.location.href = CONNECT_APP + '/chatapp';
    } catch (e) {
      setStatus(e && e.message ? e.message : 'Launch failed', true);
      btn.disabled = false;
    }
  }

  if (btn) btn.addEventListener('click', launch);
})();