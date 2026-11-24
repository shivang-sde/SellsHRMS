<%--=============================--%>
<%-- Punch In/Out + Attendance Summary --%>
<%--=============================--%>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/employee/punch-in-out-section.css">

<section class="punch-section-wrapper" aria-label="Attendance and daily summary">
    <div class="row g-3 align-items-stretch">
        <div class="col-12 col-lg-5">
            <article class="card punch-card-premium h-100" id="mainPunchCard" aria-busy="true">
                <div class="status-indicator-glow" aria-hidden="true"></div>
                <div class="card-body p-3 p-md-4 d-flex flex-column gap-3">
                    <header class="punch-card-header">
                        <div class="d-flex flex-wrap align-items-center gap-2">
                            <div id="punchStatusBadge" role="status" aria-live="polite">
                                <span class="status-badge status-badge--offduty">
                                    <span class="status-badge__dot"></span>
                                    <i class="status-badge__icon fas fa-circle-notch fa-spin" aria-hidden="true"></i>
                                    <span class="status-badge__label">Syncing...</span>
                                </span>
                            </div>
                            <div id="punchFlags" class="d-flex flex-wrap gap-1" aria-live="polite"></div>
                        </div>
                        <div class="punch-clock-block text-end">
                            <div id="currentDate" class="punch-date-label">Loading date...</div>
                            <div id="currentTime" class="punch-time fw-bold" aria-live="off">--:--:--</div>
                        </div>
                    </header>

                    <div class="punch-action-content">
                        <div id="punchedFromDiv" class="punch-location">
                            <label class="form-label punch-field-label mb-2">Work location</label>
                            <div class="work-mode-toggle" role="group" aria-label="Select work location">
                                <input type="radio" class="btn-check" name="punchedFromRadio" id="modeWFO" value="WFO" checked>
                                <label class="work-mode-option" for="modeWFO">
                                    <i class="fas fa-building" aria-hidden="true"></i>
                                    <span>Office (WFO)</span>
                                </label>

                                <input type="radio" class="btn-check" name="punchedFromRadio" id="modeWFH" value="WFH">
                                <label class="work-mode-option" for="modeWFH">
                                    <i class="fas fa-home" aria-hidden="true"></i>
                                    <span>Home (WFH)</span>
                                </label>
                            </div>
                            <input type="hidden" id="punchedFrom" value="WFO">
                        </div>

                        <div id="workingHours" class="active-timer-box" style="display:none;">
                            <span class="active-timer-label">Active shift</span>
                            <div id="hoursWorked" class="active-timer-value fw-bold">00h 00m 00s</div>
                        </div>
                    </div>

                    <div class="punch-controls">
                        <button id="btnPunchIn" type="button" class="btn punch-btn punch-btn--in w-100"
                            aria-describedby="punchReason" aria-disabled="true" disabled>
                            <i class="fas fa-play me-2" aria-hidden="true"></i> Start workday
                        </button>
                        <button id="btnPunchOut" type="button" class="btn punch-btn punch-btn--out w-100"
                            aria-describedby="punchReason" aria-disabled="true" disabled style="display:none;">
                            <i class="fas fa-stop-circle me-2" aria-hidden="true"></i> End workday
                        </button>

                        <div id="openPunchWarning" class="alert alert-warning small mb-0" role="alert" style="display:none;"></div>
                        <div id="punchReason" class="punch-reason-text text-center" role="status" aria-live="polite">
                            Checking attendance status...
                        </div>
                        <div class="punch-policy-footer">
                            <i class="fas fa-business-time" aria-hidden="true"></i>
                            <span id="shiftPolicyInfo">Loading shift policy...</span>
                        </div>
                    </div>
                </div>
            </article>
        </div>

        <div class="col-12 col-lg-7">
            <div class="attendance-summary-panel h-100" aria-label="Today's attendance details">
                <div class="row g-2 h-100">
                    <div class="col-6">
                        <article class="summary-card h-100">
                            <div class="summary-card__head">
                                <span class="summary-label">Punch in</span>
                                <span class="summary-icon summary-icon--blue" aria-hidden="true">
                                    <i class="fas fa-sign-in-alt"></i>
                                </span>
                            </div>
                            <div id="todayPunchIn" class="summary-value">--:--</div>
                            <span id="punchInSubtext" class="summary-subtext">First check-in of the day</span>
                        </article>
                    </div>
                    <div class="col-6">
                        <article class="summary-card h-100">
                            <div class="summary-card__head">
                                <span class="summary-label">Punch out</span>
                                <span class="summary-icon summary-icon--red" aria-hidden="true">
                                    <i class="fas fa-sign-out-alt"></i>
                                </span>
                            </div>
                            <div id="todayPunchOut" class="summary-value">--:--</div>
                            <span id="punchOutSubtext" class="summary-subtext">End of shift log</span>
                        </article>
                    </div>
                    <div class="col-6">
                        <article class="summary-card h-100">
                            <div class="summary-card__head">
                                <span class="summary-label">Logged hours</span>
                                <span class="summary-icon summary-icon--green" aria-hidden="true">
                                    <i class="fas fa-hourglass-half"></i>
                                </span>
                            </div>
                            <div id="todayTotalHours" class="summary-value">0.00h</div>
                            <span id="hoursSubtext" class="summary-subtext">Net working duration today</span>
                        </article>
                    </div>
                    <div class="col-6">
                        <article class="summary-card h-100">
                            <div class="summary-card__head">
                                <span class="summary-label">Monthly presence</span>
                                <span class="summary-icon summary-icon--cyan" aria-hidden="true">
                                    <i class="fas fa-calendar-check"></i>
                                </span>
                            </div>
                            <div id="monthDaysPresent" class="summary-value">0 Days</div>
                            <span id="monthBreakdownText" class="summary-subtext">Loading monthly breakdown...</span>
                        </article>
                    </div>
                </div>
            </div>
        </div>
    </div>
</section>

<script src="${pageContext.request.contextPath}/js/employee/punch-in-out-section.js"></script>
