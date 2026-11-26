<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 wk-page">
    <!-- Page header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <div class="wk-eyebrow"><span class="wk-eyebrow-dot"></span>Productivity</div>
            <h2 class="wk-title">Projects</h2>
            <p class="wk-subtitle">Every initiative you can access, with its owner, status and delivery window.</p>
        </div>
        <div class="wk-header-actions">
            <button type="button" class="wk-btn wk-btn-primary" onclick="openProjectModal()">
                <i class="fas fa-plus"></i> New project
            </button>
        </div>
    </div>

    <!-- Filter toolbar -->
    <div class="wk-toolbar" role="search">
        <div class="wk-toolbar-search">
            <i class="fas fa-magnifying-glass" aria-hidden="true"></i>
            <input type="text" class="wk-input" id="searchInput" placeholder="Search projects by name..." aria-label="Search projects by name">
        </div>
        <select class="wk-select" id="statusFilter" aria-label="Filter projects by status">
            <option value="">All statuses</option>
            <option value="PLANNING">Planning</option>
            <option value="ACTIVE">Active</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="ON_HOLD">On Hold</option>
            <option value="COMPLETED">Completed</option>
            <option value="CANCELLED">Cancelled</option>
        </select>
        <div class="wk-toolbar-end">
            <button type="button" class="wk-btn wk-btn-quiet" onclick="resetFilters()">
                <i class="fas fa-arrow-rotate-left"></i> Reset
            </button>
        </div>
    </div>

    <!-- Projects -->
    <div class="wk-table-wrap">
        <table class="wk-table" id="projectsTable">            <thead>
                <tr>
                    <th scope="col">Project</th>
                    <th scope="col">Type</th>
                    <th scope="col">Status</th>
                    <th scope="col">Priority</th>
                    <th scope="col">Start</th>
                    <th scope="col">Due</th>
                    <th scope="col">Owner</th>
                    <th scope="col" class="is-actions">Actions</th>
                </tr>
            </thead>
            <tbody>
                <tr>
                    <td colspan="8" class="wk-table-loading">
                        <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                        Loading projects...
                    </td>
                </tr>
            </tbody>
        </table>
    </div>
</div>

<!-- Project Modal -->
<div class="modal fade wk-modal" id="projectModal" tabindex="-1" aria-labelledby="modalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Projects</div>
                    <h5 class="modal-title" id="modalTitle">Add New Project</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body">
                <form id="projectForm">
                    <div class="wk-form-section">
                        <div class="wk-form-section-title"><i class="fas fa-circle-info" aria-hidden="true"></i> Details</div>
                        <div class="row g-3">
                            <div class="col-md-6">
                                <label class="form-label" for="projectNameInput">Project name <span class="wk-required">*</span></label>
                                <input type="text" class="form-control" id="projectNameInput" name="name" required>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="projectTypeSelect">Project type <span class="wk-required">*</span></label>
                                <select class="form-select" id="projectTypeSelect" name="projectType" required>
                                    <option value="">Select type</option>
                                    <option value="SOFTWARE_DEVELOPMENT">Software Development</option>
                                    <option value="IT_SUPPORT">IT Support</option>
                                    <option value="DESIGN">Design</option>
                                    <option value="CUSTOMER_SERVICE">Customer Service</option>
                                    <option value="HR">HR</option>
                                    <option value="MARKETING">Marketing</option>
                                    <option value="OPERATIONS">Operations</option>
                                    <option value="SALES">Sales</option>
                                    <option value="FINANCE">Finance</option>
                                    <option value="OTHER_PERSONAL">Other/Personal</option>
                                </select>
                            </div>
                            <div class="col-md-6">
                                <label class="form-label" for="projectMethodologySelect">Methodology <span class="wk-required">*</span></label>
                                <select class="form-select" id="projectMethodologySelect" name="methodology" required>
                                    <option value="">Select methodology</option>
                                    <option value="AGILE">Agile</option>
                                    <option value="SCRUM">Scrum</option>
                                    <option value="KANBAN">Kanban</option>
                                    <option value="WATERFALL">Waterfall</option>
                                    <option value="LEAN">Lean</option>
                                    <option value="OTHER">Other</option>
                                </select>
                            </div>
                            <div class="col-sm-6 col-md-3">
                                <label class="form-label" for="projectPrioritySelect">Priority <span class="wk-required">*</span></label>
                                <select class="form-select" id="projectPrioritySelect" name="priority" required>
                                    <option value="">Select</option>
                                    <option value="LOW">Low</option>
                                    <option value="MEDIUM">Medium</option>
                                    <option value="HIGH">High</option>
                                    <option value="CRITICAL">Critical</option>
                                </select>
                            </div>
                            <div class="col-sm-6 col-md-3">
                                <label class="form-label" for="projectStatusSelect">Status <span class="wk-required">*</span></label>
                                <select class="form-select" id="projectStatusSelect" name="status" required>
                                    <option value="PLANNING">Planning</option>
                                    <option value="IN_PROGRESS">In Progress</option>
                                    <option value="ON_HOLD">On Hold</option>
                                    <option value="COMPLETED">Completed</option>
                                    <option value="CANCELLED">Cancelled</option>
                                </select>
                            </div>
                            <div class="col-12">
                                <label class="form-label" for="projectDescriptionInput">Description</label>
                                <textarea class="form-control" id="projectDescriptionInput" name="description" rows="3" placeholder="What is this project meant to deliver?"></textarea>
                            </div>
                        </div>
                    </div>

                    <div class="wk-form-section">
                        <div class="wk-form-section-title"><i class="fas fa-calendar-day" aria-hidden="true"></i> Schedule &amp; ownership</div>
                        <div class="row g-3">
                            <div class="col-sm-6">
                                <label class="form-label" for="projectStartDateInput">Start date <span class="wk-required">*</span></label>
                                <input type="date" class="form-control" id="projectStartDateInput" name="startDate" required>
                            </div>
                            <div class="col-sm-6">
                                <label class="form-label" for="projectEndDateInput">End date</label>
                                <input type="date" class="form-control" id="projectEndDateInput" name="endDate">
                            </div>
                            <div class="col-sm-6">
                                <label class="form-label" for="projectManagerSelect">Project manager</label>
                                <select class="form-select" id="projectManagerSelect" name="projectManagerId">
                                    <option value="">-- Default: You --</option>
                                </select>
                                <div class="form-text">Leave blank to stay assigned as project manager.</div>
                            </div>
                            <div class="col-sm-6">
                                <label class="form-label" for="projectTeamLeadSelect">Project team lead</label>
                                <select class="form-select" id="projectTeamLeadSelect" name="projectTeamLeadId">
                                    <option value="">Select team lead</option>
                                </select>
                            </div>
                        </div>
                    </div>
                </form>
            </div>

            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveProject()">Save project</button>
            </div>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
