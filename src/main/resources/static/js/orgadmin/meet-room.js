(function () {
  'use strict';
  var ctx = (window.APP && window.APP.CONTEXT_PATH) || '';
  var refLabel = document.getElementById('meetRefLabel');
  var ref = refLabel ? refLabel.textContent.trim() : '';
  var statusEl = document.getElementById('roomStatus');
  var gridEl = document.getElementById('roomGrid');
  var micBtn = document.getElementById('toggleMicBtn');
  var camBtn = document.getElementById('toggleCamBtn');
  var leaveBtn = document.getElementById('leaveBtn');
  var endBtn = document.getElementById('endForAllBtn');

  var room = null;
  var tiles = new Map();
  var micOn = true;
  var camOn = true;
  var isHost = false;
  var left = false;

  function setStatus(text, kind) {
    statusEl.textContent = text;
    statusEl.className = 'alert ' + (kind || 'alert-info');
  }

  function deviceId() {
    var key = 'hrms-meet-device';
    var value = '';
    try {
      value = sessionStorage.getItem(key) || '';
      if (!value) {
        value = Math.random().toString(36).slice(2, 10);
        sessionStorage.setItem(key, value);
      }
    } catch (e) { value = 'browser'; }
    return value;
  }

  function tileFor(participant) {
    var id = participant.identity;
    if (tiles.has(id)) { return tiles.get(id); }
    var col = document.createElement('div');
    col.className = 'col-12 col-md-6';
    var wrap = document.createElement('div');
    wrap.className = 'position-relative bg-dark rounded overflow-hidden';
    wrap.style.minHeight = '220px';
    var video = document.createElement('video');
    video.autoplay = true; video.playsInline = true; video.muted = participant.isLocal;
    video.style.width = '100%'; video.style.height = '100%'; video.style.objectFit = 'cover';
    var audio = document.createElement('audio');
    audio.autoplay = true;
    audio.muted = participant.isLocal;
    audio.style.display = 'none';
    var label = document.createElement('span');
    label.className = 'position-absolute bottom-0 start-0 m-2 badge text-bg-dark';
    label.textContent = participant.name || id;
    wrap.appendChild(video); wrap.appendChild(audio); wrap.appendChild(label);
    col.appendChild(wrap);
    gridEl.appendChild(col);
    var tile = { col: col, video: video, audio: audio, label: label };
    tiles.set(id, tile);
    return tile;
  }

  function attachTrack(pub, tile) {
    if (!pub || !pub.track) { return; }
    if (pub.track.kind === 'video') { pub.track.attach(tile.video); }
    else if (pub.track.kind === 'audio') { pub.track.attach(tile.audio); }
  }

  function attach(participant) {
    var tile = tileFor(participant);
    var pubs = [];
    if (participant.trackPublications) {
      participant.trackPublications.forEach(function (pub) { pubs.push(pub); });
    } else if (participant.tracks) {
      participant.tracks.forEach(function (pub) { pubs.push(pub); });
    }
    pubs.forEach(function (pub) { attachTrack(pub, tile); });
  }

  function cleanup() {
    if (left) { return; }
    left = true;
    tiles.forEach(function (tile) {
      try { tile.video.srcObject = null; } catch (e) { /* noop */ }
      try { tile.audio.srcObject = null; } catch (e) { /* noop */ }
      tile.col.remove();
    });
    tiles.clear();
    if (room) {
      try { room.disconnect(); } catch (e) { /* noop */ }
      room = null;
    }
  }

  async function join() {
    if (!window.LivekitClient) {
      setStatus('Meeting library could not be loaded. Please reload the page.', 'alert-danger');
      return;
    }
    setStatus('Requesting your meeting pass…');
    var res = await fetch(ctx + '/api/hrms/meet/' + encodeURIComponent(ref) + '/join-token', {
      method: 'POST', credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ device: deviceId() })
    });
    var data = await res.json().catch(function () { return {}; });
    if (!res.ok) {
      var code = data.code || data.error || '';
      var msg = 'You could not join this meeting.';
      if (code === 'MEETING_CANCELLED') { msg = 'This meeting was cancelled.'; }
      else if (code === 'MEETING_ENDED') { msg = 'This meeting has ended.'; }
      else if (code === 'SOURCE_USER_UNMAPPED' || code === 'SOURCE_USER_UNVERIFIED') {
        msg = 'Your HRMS account is not linked to Connect yet.';
      }
      setStatus(msg, 'alert-danger');
      return;
    }
    isHost = data.role === 'host' || data.role === 'cohost';
    if (isHost) { endBtn.style.display = ''; }

    room = new window.LivekitClient.Room({ adaptiveStream: true, dynacast: true });
    room.on(window.LivekitClient.RoomEvent.TrackSubscribed, function (track, pub, participant) {
      var tile = tileFor(participant);
      if (track.kind === 'video') { track.attach(tile.video); }
      else if (track.kind === 'audio') { track.attach(tile.audio); }
    });
    room.on(window.LivekitClient.RoomEvent.TrackUnsubscribed, function (track, pub, participant) {
      var tile = tiles.get(participant.identity);
      if (tile) {
        if (track.kind === 'video') { track.detach(tile.video); }
        else if (track.kind === 'audio') { track.detach(tile.audio); }
      }
    });
    room.on(window.LivekitClient.RoomEvent.TrackMuted, function (pub, participant) {
      /* keep the last frame; status is reflected by button state */
    });
    room.on(window.LivekitClient.RoomEvent.ParticipantConnected, function (p) {
      tileFor(p);
    });
    room.on(window.LivekitClient.RoomEvent.ParticipantDisconnected, function (p) {
      var tile = tiles.get(p.identity);
      if (tile) { tile.col.remove(); tiles.delete(p.identity); }
    });
    room.on(window.LivekitClient.RoomEvent.Disconnected, function () {
      if (!left) { setStatus('Disconnected. You can rejoin from the meeting list.', 'alert-warning'); }
      cleanup();
    });
    room.on(window.LivekitClient.RoomEvent.Reconnecting, function () {
      setStatus('Reconnecting…', 'alert-warning');
    });
    room.on(window.LivekitClient.RoomEvent.Reconnected, function () {
      setStatus('Connected. You are the only participant so far.', 'alert-success');
    });

    try {
      await room.connect(data.url, data.token);
      await room.localParticipant.enableCameraAndMicrophone();
      attach(room.localParticipant);
    } catch (e) {
      setStatus('Could not connect media. Check camera/microphone permission and reload.', 'alert-danger');
      cleanup();
      return;
    }
    micBtn.disabled = false; camBtn.disabled = false; leaveBtn.disabled = false;
    setStatus('Connected.', 'alert-success');
  }

  micBtn.addEventListener('click', async function () {
    if (!room) { return; }
    micOn = !micOn;
    await room.localParticipant.setMicrophoneEnabled(micOn);
    micBtn.innerHTML = '<i class="fa-solid fa-microphone me-1"></i>' + (micOn ? 'Mic on' : 'Mic off');
  });
  camBtn.addEventListener('click', async function () {
    if (!room) { return; }
    camOn = !camOn;
    await room.localParticipant.setCameraEnabled(camOn);
    camBtn.innerHTML = '<i class="fa-solid fa-video me-1"></i>' + (camOn ? 'Camera on' : 'Camera off');
  });
  leaveBtn.addEventListener('click', function () {
    cleanup();
    window.location.href = ctx + '/org/meet';
  });
  endBtn.addEventListener('click', async function () {
    var res = await fetch(ctx + '/api/hrms/meet/' + encodeURIComponent(ref) + '/end', {
      method: 'POST', credentials: 'same-origin'
    });
    if (res.ok) {
      setStatus('Meeting ended for everyone.', 'alert-success');
    } else {
      setStatus('Could not end the meeting for everyone.', 'alert-danger');
    }
    cleanup();
    window.location.href = ctx + '/org/meet';
  });
  window.addEventListener('beforeunload', cleanup);

  join();
})();
