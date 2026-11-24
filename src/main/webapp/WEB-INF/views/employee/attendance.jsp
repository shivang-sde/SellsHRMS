<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<div class="container-fluid px-0">
    <%-- Page Header --%>
    <div class="row mb-4">
        <div class="col-12">
            <h2 class="fw-bold text-slate-900 mb-1">Attendance</h2>
            <p class="text-muted small mb-0">Track your daily shift logs, punch history, and attendance records.</p>
        </div>
    </div>

    <%-- Punch In/Out Unified Component --%>
    <c:import url="/WEB-INF/views/employee/punch-in-out-section.jsp" />

    <%-- Attendance History Card --%>
    <div class="card history-card border-0 shadow-sm rounded-4 overflow-hidden mb-4">
        
        <%-- Card Header with Responsive Filters --%>
        <div class="card-header bg-white py-3 px-4 border-bottom border-slate-100 d-flex flex-column flex-lg-row justify-content-between align-items-lg-center gap-3">
            <div>
                <h5 class="fw-bold text-slate-900 mb-0">Attendance History</h5>
                <span class="text-muted small">View historical logs for custom date ranges</span>
            </div>
            
            <div class="history-filter-toolbar d-flex flex-wrap align-items-center gap-2">
                <div class="input-group input-group-sm date-input-group">
                    <span class="input-group-text bg-light border-0 text-muted"><i class="far fa-calendar-alt"></i></span>
                    <input type="date" id="startDate" class="form-control bg-light border-0 fw-semibold text-slate-700" aria-label="Start Date" />
                </div>
                <span class="text-muted small px-1">to</span>
                <div class="input-group input-group-sm date-input-group">
                    <span class="input-group-text bg-light border-0 text-muted"><i class="far fa-calendar-alt"></i></span>
                    <input type="date" id="endDate" class="form-control bg-light border-0 fw-semibold text-slate-700" aria-label="End Date" />
                </div>
                <button id="btnFilter" class="btn btn-sm btn-dark px-3 fw-bold rounded-pill">
                    <i class="fas fa-filter me-1"></i> Apply Filter
                </button>
            </div>
        </div>

        <%-- Card Body & Table --%>
        <div class="card-body p-0">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0 custom-attendance-table">
                    <thead class="table-light text-uppercase fs-xxs tracking-wider text-muted">
                        <tr>
                            <th class="py-3 ps-4">Date</th>
                            <th class="py-3">Punch In</th>
                            <th class="py-3">Punch Out</th>
                            <th class="py-3">Work Hours</th>
                            <th class="py-3">Status</th>
                            <th class="py-3 pe-4">Remarks</th>
                        </tr>
                    </thead>
                    <tbody id="attendanceTableBody">
                        <tr>
                            <td colspan="6" class="text-center text-muted py-5">
                                <div class="spinner-border spinner-border-sm text-primary me-2" role="status"></div>
                                Loading attendance logs...
                            </td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </div>
    </div>
</div>