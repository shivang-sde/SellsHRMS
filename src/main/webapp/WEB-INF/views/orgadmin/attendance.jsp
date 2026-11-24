<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>

<c:set var="pageTitle" value="Today's Attendance" scope="request" />
<c:set var="pageScript" value="orgadmin/attendance" scope="request" />
<c:set var="pageStyle" value="attendance" scope="request" />

<div class="attendance-page">

    <!-- Page Header -->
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
            <div class="attendance-date-picker">
                <label for="attendanceDate" class="visually-hidden">Select attendance date</label>
                <i class="far fa-calendar-alt" aria-hidden="true"></i>
                <input type="date"
                       id="attendanceDate"
                       class="form-control"
                       title="Select attendance date">
            </div>

            <sec:authorize access="hasAnyAuthority('EMPLOYEE_VIEW_ALL', 'ORG_ADMIN', 'SUPER_ADMIN')">
                <button type="button"
                        class="btn btn-attendance-secondary"
                        onclick="location.href='${pageContext.request.contextPath}/org/attendance/reports'">
                    <i class="fas fa-chart-line" aria-hidden="true"></i>
                    <span>Analytics</span>
                </button>
            </sec:authorize>

            <button type="button"
                    class="btn btn-attendance-primary"
                    id="btnRefresh">
                <i class="fas fa-sync-alt" aria-hidden="true"></i>
                <span>Refresh</span>
            </button>
        </div>
    </section>

    <!-- Summary Statistics -->
    <section class="attendance-summary" aria-label="Attendance summary">

        <div class="attendance-stat-card stat-present">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">Present</div>
                <div class="attendance-stat-value" id="countPresent">0</div>
                <div class="attendance-stat-description">Employees present</div>
            </div>
            <div class="attendance-stat-icon">
                <i class="fas fa-user-check" aria-hidden="true"></i>
            </div>
        </div>

        <div class="attendance-stat-card stat-absent">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">Absent</div>
                <div class="attendance-stat-value" id="countAbsent">0</div>
                <div class="attendance-stat-description">Employees absent</div>
            </div>
            <div class="attendance-stat-icon">
                <i class="fas fa-user-times" aria-hidden="true"></i>
            </div>
        </div>

        <div class="attendance-stat-card stat-leave">
            <div class="attendance-stat-content">
                <div class="attendance-stat-label">On Leave</div>
                <div class="attendance-stat-value" id="countOnLeave">0</div>
                <div class="attendance-stat-description">Employees on leave</div>
            </div>
            <div class="attendance-stat-icon">
                <i class="fas fa-calendar-minus" aria-hidden="true"></i>
            </div>
        </div>

    </section>

    <!-- Attendance Filters -->
    <section class="attendance-filter-card" aria-label="Attendance filters">

        <div class="attendance-filter-heading">
            <div>
                <h3>Attendance Records</h3>
                <p>Search, filter and manage employee attendance.</p>
            </div>

            <div class="attendance-record-count" aria-live="polite">
                <span id="attendanceRecordCount">0</span> records
            </div>
        </div>

        <div class="attendance-filter-controls">

            <div class="attendance-search-field">
                <i class="fas fa-search" aria-hidden="true"></i>
                <label for="searchEmployee" class="visually-hidden">Search employees</label>
                <input type="search"
                       id="searchEmployee"
                       class="form-control"
                       placeholder="Search by employee name or code..."
                       autocomplete="off">
            </div>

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
                    <option value="WFH">Work From Home</option>
                    <option value="WFO">Work From Office</option>
                </select>
            </div>

            <div class="attendance-filter-field">
                <label for="filterDepartment">Department</label>
                <select id="filterDepartment" class="form-select">
                    <option value="">All departments</option>
                </select>
            </div>

            <div class="attendance-filter-actions">
                <button type="button"
                        id="btnFilter"
                        class="btn btn-attendance-primary">
                    <i class="fas fa-filter" aria-hidden="true"></i>
                    Apply
                </button>

                <button type="button"
                        id="btnClearFilters"
                        class="btn btn-attendance-ghost"
                        title="Clear filters">
                    <i class="fas fa-undo" aria-hidden="true"></i>
                    <span class="visually-hidden">Clear filters</span>
                </button>
            </div>

            <sec:authorize access="hasAnyAuthority('EMPLOYEE_VIEW_ALL', 'ORG_ADMIN', 'SUPER_ADMIN')">
                <div class="attendance-export-action">
                    <button type="button"
                            id="btnExport"
                            class="btn btn-attendance-export">
                        <i class="fas fa-file-excel" aria-hidden="true"></i>
                        Export Excel
                    </button>
                </div>
            </sec:authorize>

        </div>
    </section>

    <!-- Attendance Table -->
    <section class="attendance-table-card">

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
                        <th scope="col" class="attendance-action-column">Actions</th>
                    </tr>
                </thead>

                <tbody id="attendanceTableBody">
                    <tr>
                        <td colspan="10" class="attendance-table-state">
                            <div class="attendance-loading">
                                <span class="spinner-border" role="status" aria-hidden="true"></span>
                                <span>Loading attendance records...</span>
                            </div>
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>

        <div class="attendance-table-footer">
            <span id="attendanceTableFooterText">Showing 0 records</span>
        </div>

    </section>

    <!-- Edit Attendance Modal -->
    <div class="modal fade attendance-edit-modal"
         id="editAttendanceModal"
         tabindex="-1"
         aria-labelledby="editAttendanceModalTitle"
         aria-hidden="true">

        <div class="modal-dialog modal-lg modal-dialog-centered">
            <div class="modal-content">

                <div class="modal-header">
                    <div>
                        <div class="attendance-modal-eyebrow">ATTENDANCE MANAGEMENT</div>
                        <h5 class="modal-title" id="editAttendanceModalTitle">
                            Edit attendance record
                        </h5>
                        <p class="attendance-modal-subtitle">
                            Update employee attendance details and remarks.
                        </p>
                    </div>

                    <button type="button"
                            class="btn-close"
                            data-bs-dismiss="modal"
                            aria-label="Close"></button>
                </div>

                <div class="modal-body">

                    <form id="editAttendanceForm">

                        <input type="hidden" id="editAttendanceId">

                        <!-- Employee Information -->
                        <div class="attendance-form-section">
                            <div class="attendance-form-section-heading">
                                <span class="attendance-form-section-icon">
                                    <i class="fas fa-user" aria-hidden="true"></i>
                                </span>
                                <div>
                                    <h6>Employee information</h6>
                                    <p>Employee and attendance date</p>
                                </div>
                            </div>

                            <div class="row g-3">
                                <div class="col-md-6">
                                    <label for="editEmployeeName" class="form-label">Employee</label>
                                    <input type="text"
                                           id="editEmployeeName"
                                           class="form-control"
                                           readonly>
                                </div>

                                <div class="col-md-6">
                                    <label for="editAttendanceDate" class="form-label">Date</label>
                                    <input type="date"
                                           id="editAttendanceDate"
                                           class="form-control"
                                           readonly>
                                </div>
                            </div>
                        </div>

                        <!-- Punch Details -->
                        <div class="attendance-form-section">
                            <div class="attendance-form-section-heading">
                                <span class="attendance-form-section-icon">
                                    <i class="fas fa-clock" aria-hidden="true"></i>
                                </span>
                                <div>
                                    <h6>Time and attendance</h6>
                                    <p>Update punch timings and attendance status</p>
                                </div>
                            </div>

                            <div class="row g-3">
                                <div class="col-md-6">
                                    <label for="editPunchIn" class="form-label">Punch In</label>
                                    <input type="time"
                                           id="editPunchIn"
                                           class="form-control">
                                </div>

                                <div class="col-md-6">
                                    <label for="editPunchOut" class="form-label">Punch Out</label>
                                    <input type="time"
                                           id="editPunchOut"
                                           class="form-control">
                                </div>

                                <div class="col-md-6">
                                    <label for="editStatus" class="form-label">Attendance Status</label>
                                    <select id="editStatus" class="form-select">
                                        <option value="PRESENT">Present</option>
                                        <option value="ABSENT">Absent</option>
                                        <option value="ON_LEAVE">On Leave</option>
                                        <option value="HALF_DAY">Half Day</option>
                                        <option value="SHORT_DAY">Short Day</option>
                                        <option value="HOLIDAY">Holiday</option>
                                        <option value="WEEK_OFF">Week Off</option>
                                        <option value="WFH">Work From Home</option>
                                        <option value="WFO">Work From Office</option>
                                    </select>
                                </div>

                                <div class="col-md-6">
                                    <label for="editLateEarly" class="form-label">Late / Early</label>
                                    <input type="text"
                                           id="editLateEarly"
                                           class="form-control"
                                           readonly>
                                </div>
                            </div>
                        </div>

                        <!-- Leave Settlement -->
                        <div class="attendance-form-section d-none"
                             id="leaveFieldsContainer">

                            <div class="attendance-form-section-heading">
                                <span class="attendance-form-section-icon">
                                    <i class="fas fa-calendar-check" aria-hidden="true"></i>
                                </span>
                                <div>
                                    <h6>Leave settlement</h6>
                                    <p>Configure leave details for this attendance record</p>
                                </div>
                            </div>

                            <div class="row g-3">
                                <div class="col-md-6">
                                    <label for="editLeaveType" class="form-label">
                                        Leave Type <span class="text-danger">*</span>
                                    </label>

                                    <select id="editLeaveType" class="form-select">
                                        <option value="">Select leave type</option>
                                    </select>

                                    <small id="leaveBalanceInfo"
                                           class="attendance-leave-info d-none"></small>
                                </div>

                                <div class="col-md-6 d-none" id="halfDayTypeContainer">
                                    <label for="editHalfDayType" class="form-label">
                                        Half Day Type <span class="text-danger">*</span>
                                    </label>

                                    <select id="editHalfDayType" class="form-select">
                                        <option value="FIRST_HALF">First Half</option>
                                        <option value="SECOND_HALF">Second Half</option>
                                    </select>
                                </div>

                                <div class="col-12">
                                    <label for="editLeaveReason" class="form-label">
                                        Leave Reason
                                    </label>
                                    <input type="text"
                                           id="editLeaveReason"
                                           class="form-control"
                                           placeholder="Enter an optional leave reason">
                                </div>

                                <div class="col-12">
                                    <div class="form-check attendance-auto-approve">
                                        <input class="form-check-input"
                                               type="checkbox"
                                               id="editAutoApproveLeave"
                                               checked>
                                        <label class="form-check-label"
                                               for="editAutoApproveLeave">
                                            Auto approve leave
                                        </label>
                                    </div>
                                </div>
                            </div>
                        </div>

                        <!-- Remarks -->
                        <div class="attendance-form-section">
                            <div class="attendance-form-section-heading">
                                <span class="attendance-form-section-icon">
                                    <i class="fas fa-comment-alt" aria-hidden="true"></i>
                                </span>
                                <div>
                                    <h6>Remarks</h6>
                                    <p>Add an explanation or internal note</p>
                                </div>
                            </div>

                            <div>
                                <label for="editRemarks" class="form-label">Remarks</label>
                                <textarea id="editRemarks"
                                          class="form-control"
                                          rows="3"
                                          placeholder="Enter remarks (optional)"></textarea>
                            </div>
                        </div>

                        <div class="attendance-modal-note">
                            <i class="fas fa-info-circle" aria-hidden="true"></i>
                            <span>
                                Changes will be saved immediately and reflected in attendance reports.
                            </span>
                        </div>

                    </form>

                </div>

                <div class="modal-footer">
                    <button type="button"
                            class="btn btn-attendance-secondary"
                            data-bs-dismiss="modal">
                        Cancel
                    </button>

                    <button type="button"
                            class="btn btn-attendance-primary"
                            id="btnSaveAttendance">
                        <i class="fas fa-save" aria-hidden="true"></i>
                        Save Changes
                    </button>
                </div>

            </div>
        </div>
    </div>

</div>