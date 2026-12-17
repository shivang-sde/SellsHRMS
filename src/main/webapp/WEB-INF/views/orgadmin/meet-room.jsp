<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<div class="container py-4">
  <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
    <a class="btn btn-outline-secondary" href="${pageContext.request.contextPath}/org/meet">
      <i class="fa-solid fa-arrow-left me-1"></i>All meetings
    </a>
    <span id="meetRefLabel" class="text-muted small">${fn:escapeXml(meetingRef)}</span>
  </div>

  <div id="roomStatus" class="alert alert-info" role="status" aria-live="polite">Joining…</div>

  <div id="roomGrid" class="row g-2"></div>

  <div class="d-flex flex-wrap gap-2 mt-3">
    <button id="toggleMicBtn" class="btn btn-primary" type="button" disabled>
      <i class="fa-solid fa-microphone me-1"></i>Mic on
    </button>
    <button id="toggleCamBtn" class="btn btn-primary" type="button" disabled>
      <i class="fa-solid fa-video me-1"></i>Camera on
    </button>
    <button id="endForAllBtn" class="btn btn-danger" type="button" style="display:none">
      <i class="fa-solid fa-phone-slash me-1"></i>End for everyone
    </button>
    <button id="leaveBtn" class="btn btn-outline-danger" type="button" disabled>
      <i class="fa-solid fa-right-from-bracket me-1"></i>Leave
    </button>
  </div>
  <p class="text-muted small mt-2">Your meeting pass is fetched just now, kept only in this page's
    memory, and discarded when you leave.</p>
</div>
<script src="https://cdn.jsdelivr.net/npm/livekit-client@2.15.5/dist/livekit-client.umd.min.js"></script>
