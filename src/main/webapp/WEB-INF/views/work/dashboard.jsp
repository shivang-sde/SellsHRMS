<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 gap-4 wk-page">

    <!-- Page header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <div class="wk-eyebrow"><span class="wk-eyebrow-dot"></span>Productivity</div>
            <h2 class="wk-title">My work</h2>
            <p class="wk-subtitle">A live read on your projects, tasks and tickets — and what needs attention this week.</p>
        </div>
        <div class="wk-header-actions">
            <button type="button" id="refreshWorkDashBtn" class="wk-btn wk-btn-secondary">
                <i class="fas fa-arrows-rotate" id="refreshWorkDashIcon"></i> Refresh
            </button>
        </div>
    </div>

    <!-- Headline numbers -->
    <div class="wk-stat-strip" id="statsCards">
        <div class="wk-stat">
            <span class="wk-stat-label">Active projects</span>
            <span class="wk-stat-value" id="activeProjectsCount">0</span>
        </div>
        <div class="wk-stat">
            <span class="wk-stat-label">Pending tasks</span>
            <span class="wk-stat-value" id="pendingTasksCount">0</span>
        </div>
        <div class="wk-stat">
            <span class="wk-stat-label">Open tickets</span>
            <span class="wk-stat-value" id="openTicketsCount">0</span>
        </div>
        <div class="wk-stat">
            <span class="wk-stat-label">Completed tasks</span>
            <span class="wk-stat-value" id="completedTodayCount">0</span>
        </div>
    </div>

    <!-- Working set -->
    <div class="wk-dash-grid">
        <section class="wk-panel" aria-labelledby="activeProjectsHeading">
            <div class="wk-panel-head">
                <h3 class="wk-panel-title" id="activeProjectsHeading">Active projects</h3>
                <a href="${pageContext.request.contextPath}/work/projects" class="wk-btn wk-btn-quiet">
                    View all <i class="fas fa-arrow-right"></i>
                </a>
            </div>
            <div id="activeProjectsList" class="wk-panel-body is-flush">
                <div class="wk-table-loading">
                    <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                    Loading projects...
                </div>
            </div>
        </section>

        <section class="wk-panel" aria-labelledby="upcomingHeading">
            <div class="wk-panel-head">
                <h3 class="wk-panel-title" id="upcomingHeading">Upcoming deadlines</h3>
                <span class="wk-chip wk-chip--muted">Next 5</span>
            </div>
            <div id="upcomingRemindersList" class="wk-panel-body is-flush">
                <div class="wk-table-loading">
                    <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                    Loading deadlines...
                </div>
            </div>
        </section>

        <section class="wk-panel" aria-labelledby="assignedTasksHeading">
            <div class="wk-panel-head">
                <h3 class="wk-panel-title" id="assignedTasksHeading">My tasks</h3>
                <a href="${pageContext.request.contextPath}/work/tasks" class="wk-btn wk-btn-quiet">
                    View all <i class="fas fa-arrow-right"></i>
                </a>
            </div>
            <div id="assignedTasksList" class="wk-panel-body is-flush">
                <div class="wk-table-loading">
                    <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                    Loading tasks...
                </div>
            </div>
        </section>
    </div>

    <!-- Tickets -->
    <section class="wk-section" aria-labelledby="myTicketsHeading">
        <div class="wk-panel">
            <div class="wk-panel-head">
                <div>
                    <h3 class="wk-panel-title" id="myTicketsHeading">My tickets</h3>
                    <p class="wk-section-subtitle">Support and delivery tickets currently assigned to you.</p>
                </div>
                <a href="${pageContext.request.contextPath}/work/tickets" class="wk-btn wk-btn-secondary">
                    View all <i class="fas fa-arrow-right"></i>
                </a>
            </div>
            <div class="wk-panel-body is-flush">
                <div class="table-responsive">
                    <table class="wk-table" id="ticketsTable">
                        <thead>
                            <tr>
                                <th scope="col" style="width: 84px;">Ref</th>
                                <th scope="col">Ticket</th>
                                <th scope="col" style="width: 140px;">Status</th>
                                <th scope="col" style="width: 150px;">Opened</th>
                                <th scope="col" class="is-actions" style="width: 96px;">Open</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td colspan="5" class="wk-table-loading">
                                    <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                                    Loading tickets...
                                </td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            </div>
        </div>
    </section>

    
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
