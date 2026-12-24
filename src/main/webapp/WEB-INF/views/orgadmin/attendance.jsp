
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>

<c:set var="pageTitle" value="Today's Attendance" scope="request" />
<c:set var="pageScript" value="orgadmin/attendance" scope="request" />
<c:set var="pageStyle" value="orgadmin/attendance" scope="request" />

<div class="attendance-page">

    <!-- =====================================================
         PAGE HEADER
    ====================================================== -->
    <section class="attendance-header">

        <div class="attendance-heading">
            <div class="attendance-eyebrow">
                <span class="attendance-eyebrow-dot"></span>
                PEOPLE OPERATIONS
            </div>

            <h2 id="attendancePageTitle">Today's Attendance</h2>

            <p id="currentDate" class="attendance-date">
                <i class="far fa-calendar-alt" aria-hidden="true"></i>
                Loading date...
            </p>
        </div>

        <div class="attendance-header-actions">

    <div class="attendance-action-group">
        <div class="attendance-date-picker">
            <label for="attendanceDate" class="visually-hidden">
                Select attendance date
            </label>
            <i class="far fa-calendar-alt" aria-hidden="true"></i>
            <input
                type="date"
                id="attendanceDate"
                class="form-control"
                title="Select attendance date">
        </div>
    </div>

    <div class="attendance-action-group">
        <sec:authorize access="hasAnyAuthority('EMPLOYEE_VIEW_ALL', 'ORG_ADMIN', 'SUPER_ADMIN')">
            <button
                type="button"
                class="btn btn-attendance-secondary"
                onclick="location.href='${pageContext.request.contextPath}/org/attendance/reports'">
                <i class="fas fa-chart-line" aria-hidden="true"></i>
                <span>Analytics</span>
            </button>
        </sec:authorize>

        <button
            type="button"
            class="btn btn-attendance-primary"
            id="btnRefresh">
            <i class="fas fa-sync-alt" aria-hidden="true"></i>
            <span>Refresh</span>
        </button>
    </div>

</div>
        
    </section>


    <!-- =====================================================
         ATTENDANCE SUMMARY
    ====================================================== -->
    <section class="attendance-summary" aria-label="Attendance summary">

        <div class="attendance-stat-card stat-present">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">Present</div>
                <div class="attendance-stat-value" id="countPresent">0</div>
                <div class="attendance-stat-description">
                    Employees present
                </div>
            </div>

            <div class="attendance-stat-icon" aria-hidden="true">
                <i class="fas fa-user-check"></i>
            </div>
        </div>

        <div class="attendance-stat-card stat-absent">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">Absent</div>
                <div class="attendance-stat-value" id="countAbsent">0</div>
                <div class="attendance-stat-description">
                    Employees absent
                </div>
            </div>

            <div class="attendance-stat-icon" aria-hidden="true">
                <i class="fas fa-user-times"></i>
            </div>
        </div>

        <div class="attendance-stat-card stat-leave">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">On Leave</div>
                <div class="attendance-stat-value" id="countOnLeave">0</div>
                <div class="attendance-stat-description">
                    Employees on leave
                </div>
            </div>

            <div class="attendance-stat-icon" aria-hidden="true">
                <i class="fas fa-calendar-minus"></i>
            </div>
        </div>

    </section>


    <!-- =====================================================
         ATTENDANCE FILTERS
    ====================================================== -->
    <section class="attendance-filter-card" aria-label="Attendance filters">

        <div class="attendance-filter-heading">
            <div>
                <h3>Attendance Records</h3>
                <p>Search, filter and manage employee attendance.</p>
            </div>           
        </div>


        <div class="attendance-filter-controls">

    <div class="attendance-filter-fields">
        <!-- Employee Search -->
        <div class="attendance-search-field">
            <i class="fas fa-search" aria-hidden="true"></i>
            <label for="searchEmployee" class="visually-hidden">
                Search employees
            </label>
            <input
                type="search"
                id="searchEmployee"
                class="form-control"
                placeholder="Search by employee name or code..."
                autocomplete="off">
        </div>

        <!-- Status Filter -->
        <div class="attendance-filter-field">
            <label for="filterStatus">Status</label>
            <select id="filterStatus" class="form-select">
                <option value="">All statuses</option>
                <option value="PRESENT">Present</option>
                <option value="ABSENT">Absent</option>
                <option value="ON_LEAVE">On Leave</option>
                <option value="HALF_DAY">Half Day</option>
                <option value="SHORT_DAY">Short Day</option>
                <option value="HOLIDAY">Holiday</option>
                <option value="WEEK_OFF">Week Off</option>
                <option value="HOLIDAY_WORKED">Holiday Worked</option>
                <option value="WEEK_OFF_WORKED">Week Off Worked</option>
                <option value="WFH">Work From Home</option>
                <option value="WFO">Work From Office</option>
            </select>
        </div>

        <!-- Department Filter -->
        <div class="attendance-filter-field">
            <label for="filterDepartment">Department</label>
            <select id="filterDepartment" class="form-select">
                <option value="">All departments</option>
            </select>
        </div>
    </div>

    <div class="attendance-filter-actions">
        <button
            type="button"
            id="btnFilter"
            class="btn btn-attendance-primary">
            <i class="fas fa-filter" aria-hidden="true"></i>
            <span>Apply</span>
        </button>

        <button
            type="button"
            id="btnClearFilters"
            class="btn btn-attendance-ghost"
            title="Clear filters"
            aria-label="Clear filters">
            <i class="fas fa-undo" aria-hidden="true"></i>
        </button>
    </div>

</div>

        
    </section>


    <!-- =====================================================
         ATTENDANCE TABLE
    ====================================================== -->
    <section class="attendance-table-card" aria-label="Attendance records">

        <div class="attendance-table-wrapper">

            <table class="table attendance-table align-middle">

                <thead>
                    <tr>
                        <th scope="col">Employee Code</th>
                        <th scope="col">Employee</th>
                        <th scope="col">Department</th>
                        <th scope="col">Punch In</th>
                        <th scope="col">Punch Out</th>
                        <th scope="col">Work Hours</th>
                        <th scope="col">Status</th>
                        <th scope="col">Alerts</th>
                        <th scope="col">Remarks</th>
                        <th scope="col" class="attendance-action-column">
                            Actions
                        </th>
                    </tr>
                </thead>

                <tbody id="attendanceTableBody">
                    <tr>
                        <td colspan="10" class="attendance-table-state">
                            <div class="attendance-loading">
                                <span
                                    class="spinner-border"
                                    role="status"
                                    aria-hidden="true">
                                </span>

                                <span>Loading attendance records...</span>
                            </div>
                        </td>
                    </tr>
                </tbody>

            </table>

        </div>

        <div class="attendance-table-footer">
            <span id="attendanceTableFooterText">
                Showing 0 records
            </span>
        </div>

    </section>


    <!-- =====================================================
     EDIT ATTENDANCE MODAL
====================================================== -->
<div class="modal fade" id="editAttendanceModal" tabindex="-1" aria-labelledby="editAttendanceModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg" style="border-radius: 14px;">
            
            <!-- Modal Header -->
            <div class="modal-header border-bottom px-4 py-3 bg-white" style="border-radius: 14px 14px 0 0;">
                <div>
                    <div class="text-primary text-uppercase fw-bold mb-1" style="font-size: 0.65rem; letter-spacing: 0.05em;">
                        Attendance Management
                    </div>
                    <h5 class="modal-title fw-bold text-dark mb-1" id="editAttendanceModalTitle">
                        Edit attendance record
                    </h5>
                    <p class="text-muted small mb-0">Update employee attendance details and remarks.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <!-- Modal Body -->
            <div class="modal-body px-4 py-4 bg-light">
                <form id="editAttendanceForm">
                    <input type="hidden" id="editAttendanceId">

                    <!-- Employee Information Section -->
                    <div class="bg-white border rounded-3 p-3 mb-3 shadow-sm">
                        <div class="d-flex align-items-center gap-2 mb-3 border-bottom pb-2">
                            <div class="bg-primary bg-opacity-10 text-primary rounded-2 d-flex align-items-center justify-content-center" style="width: 32px; height: 32px;">
                                <i class="fas fa-user"></i>
                            </div>
                            <div>
                                <h6 class="mb-0 fw-bold text-dark">Employee information</h6>
                                <small class="text-muted">Employee and attendance date</small>
                            </div>
                        </div>

                        <div class="row g-3">
                            <div class="col-12 col-md-6">
                                <label for="editEmployeeName" class="form-label small fw-semibold text-muted">Employee</label>
                                <input type="text" id="editEmployeeName" class="form-control bg-light" readonly>
                            </div>
                            <div class="col-12 col-md-6">
                                <label for="editAttendanceDate" class="form-label small fw-semibold text-muted">Date</label>
                                <input type="date" id="editAttendanceDate" class="form-control bg-light" readonly>
                            </div>
                            <div class="col-12 col-md-6">
                                <label for="editDayType" class="form-label small fw-semibold text-muted">Day Type</label>
                                <input type="text" id="editDayType" class="form-control bg-light" readonly>
                            </div>
                        </div>
                    </div>

                    <!-- Punch Details Section -->
                    <div class="bg-white border rounded-3 p-3 mb-3 shadow-sm">
                        <div class="d-flex align-items-center gap-2 mb-3 border-bottom pb-2">
                            <div class="bg-primary bg-opacity-10 text-primary rounded-2 d-flex align-items-center justify-content-center" style="width: 32px; height: 32px;">
                                <i class="fas fa-clock"></i>
                            </div>
                            <div>
                                <h6 class="mb-0 fw-bold text-dark">Time and attendance</h6>
                                <small class="text-muted">Update punch timings and attendance status</small>
                            </div>
                        </div>

                        <div class="row g-3">
                            <div class="col-12 col-md-6">
                                <label for="editPunchIn" class="form-label small fw-semibold text-muted">Punch In</label>
                                <input type="time" id="editPunchIn" class="form-control">
                            </div>
                            <div class="col-12 col-md-6">
                                <label for="editPunchOut" class="form-label small fw-semibold text-muted">Punch Out</label>
                                <input type="time" id="editPunchOut" class="form-control">
                            </div>
                            <div class="col-12 col-md-6">
                                <label for="editStatus" class="form-label small fw-semibold text-muted">Attendance Status</label>
                                <select id="editStatus" class="form-select">
                                    <option value="PRESENT">Present</option>
                                    <option value="ABSENT">Absent</option>
                                    <option value="ON_LEAVE">On Leave</option>
                                    <option value="HALF_DAY">Half Day</option>
                                    <option value="SHORT_DAY">Short Day</option>
                                    <option value="HOLIDAY">Holiday</option>
                                    <option value="WEEK_OFF">Week Off</option>
                                    <option value="HOLIDAY_WORKED">Holiday Worked</option>
                                    <option value="WEEK_OFF_WORKED">Week Off Worked</option>
                                    <option value="WFH">Work From Home</option>
                                    <option value="WFO">Work From Office</option>
                                </select>
                            </div>
                            <div class="col-12 col-md-6">
                                <label for="editLateEarly" class="form-label small fw-semibold text-muted">Late / Early</label>
                                <input type="text" id="editLateEarly" class="form-control bg-light" readonly>
                            </div>
                        </div>
                    </div>

                    <!-- Leave Settlement Section -->
                    <div class="bg-white border rounded-3 p-3 mb-3 shadow-sm d-none" id="leaveFieldsContainer">
                        <div class="d-flex align-items-center gap-2 mb-3 border-bottom pb-2">
                            <div class="bg-primary bg-opacity-10 text-primary rounded-2 d-flex align-items-center justify-content-center" style="width: 32px; height: 32px;">
                                <i class="fas fa-calendar-check"></i>
                            </div>
                            <div>
                                <h6 class="mb-0 fw-bold text-dark">Leave settlement</h6>
                                <small class="text-muted">Configure leave details for this record</small>
                            </div>
                        </div>

                        <div class="row g-3">
                            <div class="col-12 col-md-6">
                                <label for="editLeaveType" class="form-label small fw-semibold text-muted">
                                    Leave Type <span class="text-danger">*</span>
                                </label>
                                <select id="editLeaveType" class="form-select">
                                    <option value="">Select leave type</option>
                                </select>
                                <small id="leaveBalanceInfo" class="text-primary d-none mt-1 d-block" style="font-size: 0.75rem;"></small>
                            </div>
                            <div class="col-12 col-md-6 d-none" id="halfDayTypeContainer">
                                <label for="editHalfDayType" class="form-label small fw-semibold text-muted">
                                    Half Day Type <span class="text-danger">*</span>
                                </label>
                                <select id="editHalfDayType" class="form-select">
                                    <option value="FIRST_HALF">First Half</option>
                                    <option value="SECOND_HALF">Second Half</option>
                                </select>
                            </div>
                            <div class="col-12">
                                <label for="editLeaveReason" class="form-label small fw-semibold text-muted">Leave Reason</label>
                                <input type="text" id="editLeaveReason" class="form-control" placeholder="Enter an optional leave reason">
                            </div>
                            <div class="col-12">
                                <div class="form-check">
                                    <input class="form-check-input" type="checkbox" id="editAutoApproveLeave" checked>
                                    <label class="form-check-label text-muted small" for="editAutoApproveLeave">
                                        Auto approve leave
                                    </label>
                                </div>
                            </div>
                        </div>
                    </div>

                    <!-- Remarks Section -->
                    <div class="bg-white border rounded-3 p-3 mb-3 shadow-sm">
                        <div class="d-flex align-items-center gap-2 mb-3 border-bottom pb-2">
                            <div class="bg-primary bg-opacity-10 text-primary rounded-2 d-flex align-items-center justify-content-center" style="width: 32px; height: 32px;">
                                <i class="fas fa-comment-alt"></i>
                            </div>
                            <div>
                                <h6 class="mb-0 fw-bold text-dark">Remarks</h6>
                                <small class="text-muted">Add an explanation or internal note</small>
                            </div>
                        </div>
                        <div>
                            <label for="editRemarks" class="form-label small fw-semibold text-muted">Reason <span class="text-danger">*</span></label>
                            <textarea id="editRemarks" class="form-control" rows="3" placeholder="Enter reason for this change (required)" required></textarea>
                        </div>
                    </div>

                    <!-- Audit History Section -->
                    <div class="bg-white border rounded-3 p-3 mb-3 shadow-sm" id="auditHistoryContainer">
                        <div class="d-flex align-items-center gap-2 mb-3 border-bottom pb-2">
                            <div class="bg-primary bg-opacity-10 text-primary rounded-2 d-flex align-items-center justify-content-center" style="width: 32px; height: 32px;">
                                <i class="fas fa-history"></i>
                            </div>
                            <div>
                                <h6 class="mb-0 fw-bold text-dark">Audit history</h6>
                                <small class="text-muted">Previous changes to this attendance record</small>
                            </div>
                        </div>
                        <div id="auditHistoryList" class="small text-muted">
                            No audit history available.
                        </div>
                    </div>

                    <!-- Information Note -->
                    <div class="alert alert-info d-flex align-items-start gap-2 mb-0 py-2 px-3" style="font-size: 0.8rem;">
                        <i class="fas fa-info-circle mt-1"></i>
                        <span>Changes will be saved immediately and reflected in attendance reports.</span>
                    </div>

                </form>
            </div>

            <!-- Modal Footer -->
            <div class="modal-footer border-top px-4 py-3 bg-white" style="border-radius: 0 0 14px 14px;">
                <button type="button" class="btn btn-outline-secondary fw-semibold px-4" data-bs-dismiss="modal">
                    Cancel
                </button>
                <button type="button" class="btn btn-primary fw-semibold px-4 d-flex align-items-center gap-2" id="btnSaveAttendance">
                    <i class="fas fa-save"></i>
                    <span>Save Changes</span>
                </button>
            </div>

        </div>
    </div>
</div>

</div>
