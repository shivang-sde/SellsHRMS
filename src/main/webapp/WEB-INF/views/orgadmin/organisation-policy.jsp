<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<c:set var="pageTitle" value="Organisation Policy" />
<c:set var="pageScript" value="orgadmin/organisation-policy" />
<c:set var="pageStyle" value="organisation-policy" />
<c:url var="smtpSettingsUrl" value="/org/notifications/smtp-settings" />

<div class="container-fluid py-4 emp-dashboard-page">

  <!-- Page Header -->
  <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
    <div>
      <h2 class="fw-bold text-slate-900 mb-1">
        <i class="fa fa-file-contract me-2 text-primary"></i>Organisation Policy
      </h2>
      <p class="text-muted small mb-0" style="max-width: 620px;">
        Configure your organisation's financial year, work hours, attendance, leave rules, and authentication settings.
      </p>
    </div>
  </div>

  <!-- No Policy Alert -->
  <div id="noPolicyAlert" class="alert alert-light border border-primary border-opacity-25 shadow-sm rounded-4 p-4 d-none mb-4" role="alert">
    <div class="d-flex flex-wrap align-items-center justify-content-between gap-3">
      <div class="d-flex align-items-center gap-3">
        <div class="icon-shape bg-soft-primary text-primary rounded-circle d-flex align-items-center justify-content-center" style="width: 42px; height: 42px;">
          <i class="fa fa-info-circle"></i>
        </div>
        <div>
          <strong class="text-slate-900 d-block">No policy configured yet</strong>
          <span class="text-muted small">Create an organisation policy to enable attendance, leave, and payroll rules.</span>
        </div>
      </div>
      <button type="button" id="createPolicyBtn" class="btn btn-dark rounded-pill px-4 fw-semibold">
        <i class="fa fa-plus me-1"></i> Create Policy
      </button>
    </div>
  </div>

  <!-- Standalone Card: Authentication & Security (Email OTP Login) -->
  <div class="card border-0 shadow-sm rounded-4 mb-4">
    <div class="card-body p-4 d-flex flex-wrap justify-content-between align-items-center gap-3">
      <div class="d-flex align-items-start gap-3">
        <div class="rounded-3 bg-primary bg-opacity-10 text-primary d-flex align-items-center justify-content-center flex-shrink-0" style="width: 44px; height: 44px;">
          <i class="fa fa-shield-alt"></i>
        </div>
        <div>
          <h6 class="fw-bold text-slate-900 mb-1">Email OTP Login</h6>
          <p class="text-muted small mb-0">
            Allow members in your organisation to sign in using a one-time verification code sent to their email.
          </p>
          <p id="otpSmtpStatus" class="text-muted small mt-2 mb-0" role="status" aria-live="polite">
            Checking organisation SMTP availability...
          </p>
          <a id="otpSmtpSettingsLink" class="btn btn-sm btn-outline-primary rounded-pill mt-2 d-none"
             href="${smtpSettingsUrl}">
            <i class="fa fa-envelope me-1"></i> Configure organisation SMTP
          </a>
        </div>
      </div>

      <div class="d-flex align-items-center gap-3 ms-auto">
        <div class="form-check form-switch m-0">
          <input class="form-check-input" type="checkbox" role="switch" id="otpLoginEnabled" disabled style="width: 2.6em; height: 1.35em; cursor: pointer;">
          <label class="form-check-label fw-semibold small ms-2 text-slate-700" for="otpLoginEnabled">
            Enable OTP Login
          </label>
        </div>
        <button type="button" id="saveOtpLoginBtn" class="btn btn-sm btn-primary rounded-pill px-3 fw-semibold" disabled>
          <i class="fa fa-check me-1"></i> Save OTP Setting
        </button>
      </div>
    </div>
  </div>

  <!-- Main Organisation Policy Card -->
  <div class="card policy-card shadow-sm border-0 rounded-4 overflow-hidden">
    <div class="card-header bg-white py-3 px-4 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
      <div>
        <h5 class="fw-bold text-slate-900 mb-0"><i class="fa fa-cog me-2 text-primary"></i>Policy Settings</h5>
        <span class="text-muted small">Core operational &amp; compliance parameters</span>
      </div>
      <div class="d-flex align-items-center gap-2">
        <button type="button" id="cancelEditBtn" class="btn btn-sm btn-outline-secondary rounded-pill px-3 fw-semibold d-none">
          <i class="fa fa-times me-1"></i> Cancel
        </button>
        <button type="button" id="editPolicyBtn" class="btn btn-sm btn-outline-dark rounded-pill px-3 fw-semibold d-none">
          <i class="fa fa-edit me-1"></i> Edit Policy
        </button>
      </div>
    </div>

    <div class="card-body p-4 p-md-5">
      <form id="organisationPolicyForm">
        <input type="hidden" id="policyId">

        <!-- ═══════ Financial Year Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-calendar-alt me-2"></i>Financial Year</h6>
            <p class="text-muted small mb-0">Set the start date for your organisation's financial year</p>
          </div>
          <div class="row g-4">
            <div class="col-md-6">
              <label for="financialYearStartMonth" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar me-1 text-secondary"></i>Start Month
              </label>
              <select id="financialYearStartMonth" class="form-select" required disabled>
                <option value="" disabled selected>Select Month...</option>
                <option value="1">1 - January</option>
                <option value="2">2 - February</option>
                <option value="3">3 - March</option>
                <option value="4">4 - April</option>
                <option value="5">5 - May</option>
                <option value="6">6 - June</option>
                <option value="7">7 - July</option>
                <option value="8">8 - August</option>
                <option value="9">9 - September</option>
                <option value="10">10 - October</option>
                <option value="11">11 - November</option>
                <option value="12">12 - December</option>
              </select>
            </div>
            <div class="col-md-6">
              <label for="financialYearStartDay" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar-day me-1 text-secondary"></i>Start Day
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="financialYearStartDay" class="form-control" min="1" max="31" required disabled>
                <span class="input-group-text text-muted small">Day</span>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Leave Year Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-calendar-check me-2"></i>Leave Year</h6>
            <p class="text-muted small mb-0">Define when the leave cycle begins for balance calculations</p>
          </div>
          <div class="row g-4">
            <div class="col-md-6">
              <label for="leaveYearStartMonth" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar me-1 text-secondary"></i>Start Month
              </label>
              <select id="leaveYearStartMonth" class="form-select" required disabled>
                <option value="" disabled selected>Select Month...</option>
                <option value="1">1 - January</option>
                <option value="2">2 - February</option>
                <option value="3">3 - March</option>
                <option value="4">4 - April</option>
                <option value="5">5 - May</option>
                <option value="6">6 - June</option>
                <option value="7">7 - July</option>
                <option value="8">8 - August</option>
                <option value="9">9 - September</option>
                <option value="10">10 - October</option>
                <option value="11">11 - November</option>
                <option value="12">12 - December</option>
              </select>
            </div>
            <div class="col-md-6">
              <label for="leaveYearStartDay" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar-day me-1 text-secondary"></i>Start Day
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="leaveYearStartDay" class="form-control" min="1" max="31" required disabled>
                <span class="input-group-text text-muted small">Day</span>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Work Hours Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-business-time me-2"></i>Work Hours &amp; Office Timing</h6>
            <p class="text-muted small mb-0">Standard working hours and office schedule configuration</p>
          </div>
          <div class="row g-4">
            <div class="col-md-6 col-lg-3">
              <label class="form-label small fw-bold text-slate-700" for="officeStartTime">
                <i class="fa fa-clock me-1 text-secondary"></i>Office Timing
              </label>
              <div class="d-flex align-items-center gap-2">
                <input type="time" name="officeStartTime" id="officeStartTime" class="form-control custom-time" required disabled>
                <span class="text-muted small fw-semibold">to</span>
                <input type="time" name="officeClosedTime" id="officeClosedTime" class="form-control custom-time" required disabled>
              </div>
            </div>
            <div class="col-md-6 col-lg-3">
              <label for="standardDailyHours" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-hourglass-half me-1 text-secondary"></i>Standard Daily Hours
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="standardDailyHours" class="form-control" step="0.1" min="0" required disabled>
                <span class="input-group-text text-muted small">Hrs</span>
              </div>
            </div>
            <div class="col-md-6 col-lg-3">
              <label for="weeklyHours" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar-week me-1 text-secondary"></i>Weekly Hours
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="weeklyHours" class="form-control" step="0.1" min="0" required disabled>
                <span class="input-group-text text-muted small">Hrs</span>
              </div>
            </div>
            <div class="col-md-6 col-lg-3">
              <label for="minMonthlyHours" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar-alt me-1 text-secondary"></i>Min. Monthly Hours
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="minMonthlyHours" class="form-control" step="0.1" min="0" required disabled>
                <span class="input-group-text text-muted small">Hrs</span>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Week Off Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-calendar-day me-2"></i>Week Off</h6>
            <p class="text-muted small mb-0">Select weekly off days</p>
          </div>
          <div class="d-flex flex-wrap gap-2">
            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-sun" value="SUNDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-sun">Sun</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-mon" value="MONDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-mon">Mon</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-tue" value="TUESDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-tue">Tue</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-wed" value="WEDNESDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-wed">Wed</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-thu" value="THURSDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-thu">Thu</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-fri" value="FRIDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-fri">Fri</label>

            <input type="checkbox" class="btn-check week-off-checkbox" id="wo-sat" value="SATURDAY" autocomplete="off" disabled>
            <label class="btn btn-sm btn-outline-primary rounded-pill px-3 fw-semibold" for="wo-sat">Sat</label>
          </div>
        </div>

        <!-- ═══════ Time & Grace Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-hourglass-half me-2"></i>Time &amp; Grace Periods</h6>
            <p class="text-muted small mb-0">Auto punch-out and grace minutes for late check-in / early check-out</p>
          </div>
          <div class="row g-4">
            <div class="col-md-4">
              <label for="autoPunchOutTime" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-user-clock me-1 text-secondary"></i>Auto Punch Out Time
              </label>
              <input type="time" id="autoPunchOutTime" class="form-control custom-time" required disabled>
            </div>
            <div class="col-md-4">
              <label for="lateGraceMinutes" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-running me-1 text-secondary"></i>Late Grace Limit
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="lateGraceMinutes" class="form-control" min="0" required disabled>
                <span class="input-group-text text-muted small">Mins</span>
              </div>
            </div>
            <div class="col-md-4">
              <label for="earlyOutGraceMinutes" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-door-open me-1 text-secondary"></i>Early Out Grace
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="earlyOutGraceMinutes" class="form-control" min="0" required disabled>
                <span class="input-group-text text-muted small">Mins</span>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Policy Toggles Section (Attendance & Leave) ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-sliders-h me-2"></i>Attendance &amp; Leave Toggles</h6>
            <p class="text-muted small mb-0">Enable or disable overtime, leave carry-forward, and leave encashment rules</p>
          </div>
          <div class="row g-4">
            <div class="col-md-6 col-lg-4">
              <div class="p-3 bg-light border rounded-3 d-flex align-items-center h-100">
                <div class="form-check form-switch m-0 d-flex align-items-center gap-2 w-100">
                  <input class="form-check-input m-0" type="checkbox" role="switch" id="overtimeAllowed" disabled>
                  <label class="form-check-label fw-semibold small text-slate-800 mb-0" for="overtimeAllowed">
                    <i class="fa fa-user-plus me-1 text-secondary"></i>Overtime Allowed
                  </label>
                </div>
              </div>
            </div>

            <div class="col-md-6 col-lg-4">
              <div class="p-3 bg-light border rounded-3 d-flex align-items-center h-100">
                <div class="d-flex w-100 justify-content-between align-items-center gap-2">
                  <label class="form-label fw-semibold small text-slate-800 mb-0" for="overtimeMultiplier">
                    <i class="fa fa-times-circle me-1 text-secondary"></i>Overtime Multiplier
                  </label>
                  <div class="input-group input-group-sm flex-nowrap" style="width: 100px;">
                    <span class="input-group-text">x</span>
                    <input type="number" id="overtimeMultiplier" class="form-control text-center px-1" step="0.1" min="0" disabled>
                  </div>
                </div>
              </div>
            </div>

            <div class="col-md-6 col-lg-4">
              <div class="p-3 bg-light border rounded-3 d-flex align-items-center h-100">
                <div class="form-check form-switch m-0 d-flex align-items-center gap-2 w-100">
                  <input class="form-check-input m-0" type="checkbox" role="switch" id="carryForwardEnabled" disabled>
                  <label class="form-check-label fw-semibold small text-slate-800 mb-0" for="carryForwardEnabled">
                    <i class="fa fa-share me-1 text-secondary"></i>Carry Forward Enabled
                  </label>
                </div>
              </div>
            </div>

            <div class="col-md-6 col-lg-4">
              <div class="p-3 bg-light border rounded-3 d-flex align-items-center h-100">
                <div class="form-check form-switch m-0 d-flex align-items-center gap-2 w-100">
                  <input class="form-check-input m-0" type="checkbox" role="switch" id="encashmentEnabled" disabled>
                  <label class="form-check-label fw-semibold small text-slate-800 mb-0" for="encashmentEnabled">
                    <i class="fa fa-money-bill-wave me-1 text-secondary"></i>Encashment Enabled
                  </label>
                </div>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Payroll & Salary Cycle Section ═══════ -->
        <div class="policy-section mb-5">
          <div class="border-bottom pb-2 mb-4">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-money-check-alt me-2"></i>Payroll &amp; Salary Cycle</h6>
            <p class="text-muted small mb-0">Configure the default salary processing timeline</p>
          </div>
          <div class="row g-4">
            <div class="col-md-6">
              <label for="salaryCycleStartDay" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-calendar-check me-1 text-secondary"></i>Cycle Start Day
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="salaryCycleStartDay" class="form-control" min="1" max="31" required disabled>
                <span class="input-group-text text-muted small">of month</span>
              </div>
            </div>
            <div class="col-md-6">
              <label for="payslipGenerationOffsetDays" class="form-label small fw-bold text-slate-700">
                <i class="fa fa-file-invoice-dollar me-1 text-secondary"></i>Payslip Offset
              </label>
              <div class="input-group flex-nowrap">
                <input type="number" id="payslipGenerationOffsetDays" class="form-control" min="0" required disabled>
                <span class="input-group-text text-muted small">Days</span>
              </div>
            </div>
          </div>
        </div>

        <!-- ═══════ Additional Notes Section ═══════ -->
        <div class="policy-section mb-4">
          <div class="border-bottom pb-2 mb-3">
            <h6 class="fw-bold text-primary mb-1"><i class="fa fa-sticky-note me-2"></i>Additional Notes</h6>
            <p class="text-muted small mb-0">Any extra policy details or reminders</p>
          </div>
          <textarea id="additionalNotes" class="form-control" rows="3" disabled></textarea>
        </div>

        <!-- Action Bar -->
        <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mt-5 pt-4 border-top">
          <div class="text-muted small" id="lastUpdatedInfo" style="display: none;">
            <i class="fa fa-clock me-1"></i> Last updated:
            <span id="lastUpdatedTime" class="fw-semibold"></span>
          </div>

          <div class="ms-auto">
            <button type="submit" id="savePolicyBtn" class="btn btn-dark rounded-pill px-4 py-2 fw-semibold d-none">
              <i class="fa fa-save me-1"></i> Save Policy
            </button>
          </div>
        </div>

      </form>
    </div>
  </div>
</div>