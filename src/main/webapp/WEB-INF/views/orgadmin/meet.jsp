<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

<div class="container py-4" id="meetPage"
  data-connect-api-base-url="${fn:escapeXml(connectApiBaseUrl)}"
  data-connect-app-base-url="${fn:escapeXml(connectAppBaseUrl)}">
  <div class="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
    <div>
      <h3 class="mb-0">Meet</h3>
      <p class="text-muted mb-0">Meetings powered by Sellpark Connect, inside HRMS.</p>
    </div>
    <button id="refreshMeetBtn" class="btn btn-outline-primary" type="button">
      <i class="fa-solid fa-rotate me-1"></i>Refresh
    </button>
  </div>

  <div id="meetCreateCard" class="card mb-3" style="display:none">
    <div class="card-body">
      <h5 class="card-title mb-3">Schedule a meeting</h5>
      <form id="meetCreateForm">
        <div class="row g-2">
          <div class="col-12 col-md-4">
            <label class="form-label" for="meetTitle">Title</label>
            <input id="meetTitle" class="form-control" required maxlength="200">
          </div>
          <div class="col-12 col-md-3">
            <label class="form-label" for="meetStartsAt">Start (optional)</label>
            <input id="meetStartsAt" type="datetime-local" class="form-control">
          </div>
          <div class="col-6 col-md-2">
            <label class="form-label" for="meetDuration">Minutes</label>
            <input id="meetDuration" type="number" min="5" max="600" value="30" class="form-control">
          </div>
          <div class="col-6 col-md-3">
            <label class="form-label" for="meetTimezone">Timezone</label>
            <input id="meetTimezone" class="form-control" value="Asia/Kolkata">
          </div>
          <div class="col-12">
            <label class="form-label" for="meetDescription">Description (optional)</label>
            <textarea id="meetDescription" class="form-control" rows="2" maxlength="2000"></textarea>
          </div>
          <div class="col-12">
            <label class="form-label" for="meetEmployeeSearch">Invite employees (optional)</label>
            <input id="meetEmployeeSearch" class="form-control" type="search"
              placeholder="Search by name or email" autocomplete="off"
              aria-controls="meetEmployeeResults" aria-expanded="false">
            <div id="meetEmployeeResults" class="list-group mt-1" style="display:none;max-height:220px;overflow:auto"
              role="listbox" aria-label="Employee search results"></div>
            <div id="meetSelectedEmployees" class="d-flex flex-wrap gap-2 mt-2" aria-live="polite"></div>
            <div id="meetEmployeeSearchStatus" class="small text-muted mt-1" role="status" aria-live="polite"></div>
          </div>
        </div>
        <button class="btn btn-primary mt-3" type="submit">
          <i class="fa-solid fa-video me-1"></i>Create meeting
        </button>
        <span id="meetCreateStatus" class="ms-2" role="status" aria-live="polite"></span>
      </form>
    </div>
  </div>

  <div id="meetListStatus" class="mb-2" role="status" aria-live="polite">Loading meetings…</div>
  <div id="meetJoinStatus" class="mb-2" role="status" aria-live="polite"></div>
  <div id="meetList" class="row g-3"></div>
  <div id="meetEmpty" class="alert alert-info" style="display:none">No meetings yet.</div>
</div>
