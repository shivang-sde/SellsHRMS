<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<div class="container-fluid py-4 tasks-page">
    <!-- Page Header -->
    <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
        <div>
            <h2 class="fw-bold text-slate-900 mb-1">
                <i class="fas fa-tasks text-warning me-2"></i>My Tasks &amp; Reminders
            </h2>
            <p class="text-muted small mb-0">Organize personal tasks, set reminders, and monitor team tasks.</p>
        </div>
        <button type="button" class="btn btn-dark rounded-pill px-4 py-2 fw-semibold shadow-sm"
                onclick="openSelfTaskModal()">
            <i class="fas fa-plus me-2"></i>Add Task / Reminder
        </button>
    </div>

    <!-- Self Tasks Table Card -->
    <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
        <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
            <h6 class="fw-bold text-slate-900 mb-0">
                <i class="fas fa-check-square text-primary me-2"></i>Personal Tasks
            </h6>
            <span class="badge bg-light text-muted border rounded-pill fw-semibold">Self</span>
        </div>
        <div class="card-body p-0">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="selfTasksTable">
                    <thead class="bg-slate-50 border-bottom">
                        <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                            <th class="ps-4">Title</th>
                            <th>Status</th>
                            <th>Reminder</th>
                            <th>Created</th>
                            <th class="pe-4 text-end">Actions</th>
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

    <!-- ============================================ -->
    <!-- SUBORDINATE TASKS SECTION (shown if manager) -->
    <!-- ============================================ -->
    <div id="subordinateTasksSection" class="mt-5" style="display: none;">
        <div class="d-flex flex-wrap justify-content-between align-items-end gap-2 mb-3">
            <div>
                <h3 class="fw-bold text-slate-900 mb-1">
                    <i class="fas fa-users-cog text-warning me-2"></i>Team Tasks
                </h3>
                <p class="text-muted small mb-0">Tasks created by or assigned to your subordinates.</p>
            </div>
        </div>

        <div class="card border-0 shadow-sm rounded-4 mb-3">
            <div class="card-body p-3">
                <div class="row g-2 align-items-center">
                    <div class="col-6 col-md-auto">
                        <input type="date" class="form-control form-control-sm bg-slate-50" id="subTaskDateFilter"
                               title="From date" onchange="loadSubordinateTasks()">
                    </div>
                    <div class="col-auto text-muted small d-none d-md-block">to</div>
                    <div class="col-6 col-md-auto">
                        <input type="date" class="form-control form-control-sm bg-slate-50" id="subTaskDateFilterEnd"
                               title="To date" onchange="loadSubordinateTasks()">
                    </div>
                    <div class="col-12 col-sm-6 col-md-3">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text bg-slate-50 border-end-0 text-muted">
                                <i class="fas fa-search"></i>
                            </span>
                            <input type="text" class="form-control border-start-0 bg-slate-50" id="subTaskSearch"
                                   placeholder="Search team tasks..." oninput="filterSubordinateTasks()">
                        </div>
                    </div>
                    <div class="col-6 col-sm-3 col-md-2">
                        <select class="form-select form-select-sm bg-slate-50" id="subTaskStatusFilter"
                                aria-label="Filter team tasks by status" onchange="filterSubordinateTasks()">
                            <option value="">All Statuses</option>
                            <option value="TO_DO">To Do</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="COMPLETED">Completed</option>
                            <option value="REMINDER">Reminder</option>
                            <option value="ON_HOLD">On Hold</option>
                        </select>
                    </div>
                    <div class="col-6 col-sm-3 col-md-2">
                        <select class="form-select form-select-sm bg-slate-50" id="subTaskEmployeeFilter"
                                aria-label="Filter team tasks by employee" onchange="filterSubordinateTasks()">
                            <option value="">All Employees</option>
                        </select>
                    </div>
                </div>
            </div>
        </div>

        <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
            <div class="card-body p-0">
                <div class="table-responsive">
                    <table class="table table-hover align-middle mb-0" id="subordinateTasksTable">
                        <thead class="bg-slate-50 border-bottom">
                            <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                                <th class="ps-4">Title</th>
                                <th>Employee</th>
                                <th>Status</th>
                                <th>Type</th>
                                <th>Reminder</th>
                                <th>Created</th>
                                <th class="pe-4 text-end">Actions</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td colspan="7" class="text-center py-5">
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

<!-- Self Task / Reminder Modal -->
<div class="modal fade" id="selfTaskModal" tabindex="-1" aria-labelledby="selfTaskModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900">
                    <i class="fas fa-tasks text-warning me-2"></i>
                    <span id="selfTaskModalTitle">Add Task / Reminder</span>
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body p-4 bg-slate-50">
                <form id="selfTaskForm">
                    <div class="row g-3">
                        <div class="col-12">
                            <label class="form-label">Title <span class="text-danger">*</span></label>
                            <input type="text" class="form-control bg-white" name="title" required>
                        </div>

                        <div class="col-md-6">
                            <label for="taskStatusSelect" class="form-label">Status <span class="text-danger">*</span></label>
                            <select class="form-select bg-white" id="taskStatusSelect" name="status" required>
                                <option value="TO_DO">To Do</option>
                                <option value="IN_PROGRESS">In Progress</option>
                                <option value="COMPLETED">Completed</option>
                                <option value="REMINDER">Reminder</option>
                            </select>
                        </div>

                        <div class="col-md-6" id="reminderGroup" style="display: none;">
                            <label class="form-label">Reminder At <span class="text-danger">*</span></label>
                            <input type="datetime-local" class="form-control bg-white" name="reminderAt">
                        </div>

                        <div class="col-12">
                            <label class="form-label">Description</label>
                            <textarea class="form-control bg-white" name="description" rows="3"></textarea>
                        </div>

                        <div class="col-12">
                            <label class="form-label">Attachments</label>
                            <div class="p-3 border rounded-3 bg-white">
                                <div id="existingAttachments" class="mb-2"></div>
                                <div id="currentAttachment" class="small text-muted mb-2"></div>
                                <div id="attachmentRows">
                                    <div class="attachment-row d-flex flex-column flex-sm-row align-items-sm-center gap-2 mb-2">
                                        <input type="file" class="form-control" name="attachments">
                                        <input type="text" class="form-control" name="attachmentDescriptions"
                                               placeholder="Add note or description (optional)">
                                    </div>
                                </div>
                                <div id="newAttachmentsPreview" class="small text-muted mt-2"></div>
                                <button type="button" class="btn btn-sm btn-outline-secondary rounded-pill px-3 fw-semibold mt-2"
                                        onclick="addAttachmentRow()">
                                    <i class="fas fa-plus me-1"></i>Add another file
                                </button>
                            </div>
                        </div>
                    </div>
                </form>
            </div>

            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveSelfTask()">Save Task</button>
            </div>
        </div>
    </div>
</div>

<!-- =============================== -->
<!-- SUBORDINATE TASK DETAIL MODAL -->
<!-- =============================== -->
<div class="modal fade" id="subTaskDetailModal" tabindex="-1" aria-labelledby="subTaskDetailTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900">
                    <i class="fas fa-clipboard-list text-warning me-2"></i>
                    <span id="subTaskDetailTitle">Task Details</span>
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body p-4 bg-slate-50" id="subTaskDetailBody">
                <div class="text-center py-5">
                    <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
                </div>
            </div>
            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Close</button>
                <a href="#" id="subTaskDetailLink" class="btn btn-dark rounded-pill px-4 fw-semibold">
                    <i class="fas fa-external-link-alt me-1"></i>Open Full Page
                </a>
            </div>
        </div>
    </div>
</div>