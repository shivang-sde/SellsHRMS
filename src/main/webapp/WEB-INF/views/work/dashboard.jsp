<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<div class="container-fluid py-4 work-dashboard-page">

    <!-- Page Header -->
    <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
        <div>
            <h2 class="fw-bold text-slate-900 mb-1">
                <i class="fas fa-briefcase text-primary me-2"></i>My Work Dashboard
            </h2>
            <p class="text-muted small mb-0">Overview of your active projects, tasks, tickets, and upcoming deadlines.</p>
        </div>
        <div class="d-flex align-items-center gap-2">
            <button type="button" id="refreshWorkDashBtn" class="btn btn-sm btn-outline-dark rounded-pill px-3 fw-semibold">
                <i class="fas fa-sync-alt me-1" id="refreshWorkDashIcon"></i> Refresh
            </button>
        </div>
    </div>

    <!-- KPI Statistics Cards -->
    <div class="row g-3 mb-4" id="statsCards">
        <div class="col-12 col-sm-6 col-xl-3">
            <div class="card work-stat-card border-0 shadow-sm rounded-4 h-100">
                <div class="card-body p-4 d-flex justify-content-between align-items-center">
                    <div>
                        <span class="text-muted text-uppercase fw-bold d-block mb-1" style="font-size: 0.72rem; letter-spacing: 0.05em;">
                            Active Projects
                        </span>
                        <h3 class="fw-bold text-slate-900 mb-0 tabular-nums" id="activeProjectsCount">0</h3>
                    </div>
                    <div class="work-stat-icon bg-primary bg-opacity-10 text-primary">
                        <i class="fas fa-project-diagram"></i>
                    </div>
                </div>
            </div>
        </div>

        <div class="col-12 col-sm-6 col-xl-3">
            <div class="card work-stat-card border-0 shadow-sm rounded-4 h-100">
                <div class="card-body p-4 d-flex justify-content-between align-items-center">
                    <div>
                        <span class="text-muted text-uppercase fw-bold d-block mb-1" style="font-size: 0.72rem; letter-spacing: 0.05em;">
                            Pending Tasks
                        </span>
                        <h3 class="fw-bold text-slate-900 mb-0 tabular-nums" id="pendingTasksCount">0</h3>
                    </div>
                    <div class="work-stat-icon bg-warning bg-opacity-10 text-warning">
                        <i class="fas fa-tasks"></i>
                    </div>
                </div>
            </div>
        </div>

        <div class="col-12 col-sm-6 col-xl-3">
            <div class="card work-stat-card border-0 shadow-sm rounded-4 h-100">
                <div class="card-body p-4 d-flex justify-content-between align-items-center">
                    <div>
                        <span class="text-muted text-uppercase fw-bold d-block mb-1" style="font-size: 0.72rem; letter-spacing: 0.05em;">
                            Open Tickets
                        </span>
                        <h3 class="fw-bold text-slate-900 mb-0 tabular-nums" id="openTicketsCount">0</h3>
                    </div>
                    <div class="work-stat-icon bg-info bg-opacity-10 text-info">
                        <i class="fas fa-ticket-alt"></i>
                    </div>
                </div>
            </div>
        </div>

        <div class="col-12 col-sm-6 col-xl-3">
            <div class="card work-stat-card border-0 shadow-sm rounded-4 h-100">
                <div class="card-body p-4 d-flex justify-content-between align-items-center">
                    <div>
                        <span class="text-muted text-uppercase fw-bold d-block mb-1" style="font-size: 0.72rem; letter-spacing: 0.05em;">
                            Completed Tasks
                        </span>
                        <h3 class="fw-bold text-slate-900 mb-0 tabular-nums" id="completedTodayCount">0</h3>
                    </div>
                    <div class="work-stat-icon bg-success bg-opacity-10 text-success">
                        <i class="fas fa-check-circle"></i>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- Main Bento Grid -->
    <div class="row g-4">
        <!-- Active Projects -->
        <div class="col-12 col-lg-4">
            <div class="card work-panel-card border-0 shadow-sm rounded-4 h-100 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <h6 class="fw-bold text-slate-900 mb-0">
                        <i class="fas fa-project-diagram text-primary me-2"></i>Active Projects
                    </h6>
                    <a href="${pageContext.request.contextPath}/work/projects"
                       class="btn btn-sm btn-light rounded-pill px-3 fw-semibold text-slate-700">
                        View All <i class="fas fa-arrow-right ms-1"></i>
                    </a>
                </div>
                <div class="card-body p-0">
                    <div id="activeProjectsList" class="list-group list-group-flush">
                        <div class="text-center py-5">
                            <div class="spinner-border spinner-border-sm text-primary" role="status">
                                <span class="visually-hidden">Loading...</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Upcoming Reminders -->
        <div class="col-12 col-lg-4">
            <div class="card work-panel-card border-0 shadow-sm rounded-4 h-100 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <h6 class="fw-bold text-slate-900 mb-0">
                        <i class="fas fa-bell text-danger me-2"></i>Upcoming Work
                    </h6>
                    <span class="badge bg-light text-muted border rounded-pill fw-semibold">Deadlines</span>
                </div>
                <div class="card-body p-0">
                    <div id="upcomingRemindersList" class="list-group list-group-flush">
                        <div class="text-center py-5">
                            <div class="spinner-border spinner-border-sm text-primary" role="status">
                                <span class="visually-hidden">Loading...</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- Assigned Tasks -->
        <div class="col-12 col-lg-4">
            <div class="card work-panel-card border-0 shadow-sm rounded-4 h-100 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <h6 class="fw-bold text-slate-900 mb-0">
                        <i class="fas fa-tasks text-warning me-2"></i>My Tasks
                    </h6>
                    <a href="${pageContext.request.contextPath}/work/tasks"
                       class="btn btn-sm btn-light rounded-pill px-3 fw-semibold text-slate-700">
                        View All <i class="fas fa-arrow-right ms-1"></i>
                    </a>
                </div>
                <div class="card-body p-0">
                    <div id="assignedTasksList" class="list-group list-group-flush">
                        <div class="text-center py-5">
                            <div class="spinner-border spinner-border-sm text-primary" role="status">
                                <span class="visually-hidden">Loading...</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <!-- My Tickets -->
        <div class="col-12">
            <div class="card work-panel-card border-0 shadow-sm rounded-4 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <div>
                        <h6 class="fw-bold text-slate-900 mb-0">
                            <i class="fas fa-ticket-alt text-info me-2"></i>My Tickets
                        </h6>
                        <span class="text-muted small">Recent support and issue tickets assigned to you</span>
                    </div>
                    <a href="${pageContext.request.contextPath}/work/tickets"
                       class="btn btn-sm btn-outline-dark rounded-pill px-3 fw-semibold">
                        View All <i class="fas fa-arrow-right ms-1"></i>
                    </a>
                </div>
                <div class="card-body p-0">
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0" id="ticketsTable">
                            <thead class="bg-slate-50 border-bottom">
                                <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                                    <th class="ps-4" style="width: 90px;">ID</th>
                                    <th>Title</th>
                                    <th style="width: 150px;">Status</th>
                                    <th style="width: 160px;">Created Date</th>
                                    <th class="text-end pe-4" style="width: 110px;">Actions</th>
                                </tr>
                            </thead>
                            <tbody>
                                <tr>
                                    <td colspan="5" class="text-center py-5">
                                        <div class="spinner-border spinner-border-sm text-primary" role="status">
                                            <span class="visually-hidden">Loading...</span>
                                        </div>
                                    </td>
                                </tr>
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        </div>
    </div>
</div>