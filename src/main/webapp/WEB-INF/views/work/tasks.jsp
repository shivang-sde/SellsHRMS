<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 wk-page">
    <!-- Page header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <div class="wk-eyebrow"><span class="wk-eyebrow-dot"></span>Productivity</div>
            <h2 class="wk-title">My Tasks &amp; Reminders</h2>
            <p class="wk-subtitle">Keep personal follow-ups in one list, and check what your team is working on.</p>
        </div>
        <div class="wk-header-actions">
            <button type="button" class="wk-btn wk-btn-primary" onclick="openSelfTaskModal()">
                <i class="fas fa-plus"></i> Add task or reminder
            </button>
        </div>
    </div>

    <!-- Personal tasks -->
    <section class="wk-section" aria-labelledby="personalTasksHeading">
        <div class="wk-section-head">
            <div>
                <h3 class="wk-section-title" id="personalTasksHeading">Personal tasks</h3>
                <p class="wk-section-subtitle">Private to you — nothing here is shared with your team.</p>
            </div>
        </div>

        <div class="wk-table-wrap">
            <table class="wk-table" id="selfTasksTable">
                <thead>
                    <tr>
                        <th scope="col">Task</th>
                        <th scope="col">Status</th>
                        <th scope="col">Reminder</th>
                        <th scope="col">Created</th>
                        <th scope="col" class="is-actions">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <tr>
                        <td colspan="5" class="wk-table-loading">
                            <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                            Loading tasks...
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
    </section>

    <!-- Team tasks -->
    <section class="wk-section" id="subordinateTasksSection" style="display: none;" aria-labelledby="teamTasksHeading">
        <div class="wk-section-head">
            <div>
                <h3 class="wk-section-title" id="teamTasksHeading">Team tasks</h3>
                <p class="wk-section-subtitle">Tasks created by or assigned to people who report to you.</p>
            </div>
        </div>

        <div class="wk-toolbar">
            <div class="wk-date-range">
                <label class="visually-hidden" for="subTaskDateFilter">From date</label>
                <input type="date" class="wk-input" id="subTaskDateFilter" title="From date" onchange="loadSubordinateTasks()">
                <span class="wk-range-sep" aria-hidden="true">→</span>
                <label class="visually-hidden" for="subTaskDateFilterEnd">To date</label>
                <input type="date" class="wk-input" id="subTaskDateFilterEnd" title="To date" onchange="loadSubordinateTasks()">
            </div>
            <div class="wk-toolbar-search">
                <i class="fas fa-magnifying-glass" aria-hidden="true"></i>
                <input type="text" class="wk-input" id="subTaskSearch" placeholder="Search team tasks..." aria-label="Search team tasks" oninput="filterSubordinateTasks()">
            </div>
            <select class="wk-select" id="subTaskStatusFilter" aria-label="Filter team tasks by status" onchange="filterSubordinateTasks()">
                <option value="">All statuses</option>
                <option value="TO_DO">To Do</option>
                <option value="IN_PROGRESS">In Progress</option>
                <option value="COMPLETED">Completed</option>
                <option value="REMINDER">Reminder</option>
                <option value="ON_HOLD">On Hold</option>
            </select>
            <select class="wk-select" id="subTaskEmployeeFilter" aria-label="Filter team tasks by employee" onchange="filterSubordinateTasks()">
                <option value="">All employees</option>
            </select>
        </div>

        <div class="wk-table-wrap">
            <table class="wk-table" id="subordinateTasksTable">
                <thead>
                    <tr>
                        <th scope="col">Task</th>
                        <th scope="col">Employee</th>
                        <th scope="col">Status</th>
                        <th scope="col">Context</th>
                        <th scope="col">Reminder</th>
                        <th scope="col">Created</th>
                        <th scope="col" class="is-actions">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <tr>
                        <td colspan="7" class="wk-table-loading">
                            <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                            Loading team tasks...
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
    </section>
</div>

<!-- Self Task / Reminder Modal -->
<div class="modal fade wk-modal" id="selfTaskModal" tabindex="-1" aria-labelledby="selfTaskModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Personal</div>
                    <h5 class="modal-title" id="selfTaskModalTitle">Add Task / Reminder</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body">
                <form id="selfTaskForm">
                    <div class="wk-form-section">
                        <div class="wk-form-section-title"><i class="fas fa-circle-info" aria-hidden="true"></i> Task</div>
                        <div class="row g-3">
                            <div class="col-12">
                                <label class="form-label" for="selfTaskTitleInput">Title <span class="wk-required">*</span></label>
                                <input type="text" class="form-control" id="selfTaskTitleInput" name="title" required placeholder="e.g. Prepare weekly status note">
                            </div>
                            <div class="col-sm-6">
                                <label for="taskStatusSelect" class="form-label">Status <span class="wk-required">*</span></label>
                                <select class="form-select" id="taskStatusSelect" name="status" required>
                                    <option value="TO_DO">To Do</option>
                                    <option value="IN_PROGRESS">In Progress</option>
                                    <option value="COMPLETED">Completed</option>
                                    <option value="REMINDER">Reminder</option>
                                </select>
                            </div>
                            <div class="col-sm-6" id="reminderGroup" style="display: none;">
                                <label class="form-label" for="selfTaskReminderInput">Remind me at <span class="wk-required">*</span></label>
                                <input type="datetime-local" class="form-control" id="selfTaskReminderInput" name="reminderAt">
                            </div>
                            <div class="col-12">
                                <label class="form-label" for="selfTaskDescriptionInput">Description</label>
                                <textarea class="form-control" id="selfTaskDescriptionInput" name="description" rows="3" placeholder="Any detail you need later (optional)"></textarea>
                            </div>
                        </div>
                    </div>

                    <div class="wk-form-section">
                        <div class="wk-form-section-title"><i class="fas fa-paperclip" aria-hidden="true"></i> Attachments</div>
                        <div class="wk-upload-box">
                            <div id="existingAttachments" class="mb-2"></div>
                            <div id="currentAttachment" class="form-text mb-2"></div>
                            <div id="attachmentRows"></div>
                            <div id="newAttachmentsPreview" class="form-text mt-2"></div>
                            <button type="button" class="wk-btn wk-btn-secondary mt-2" onclick="addAttachmentRow()">
                                <i class="fas fa-plus"></i> Add another file
                            </button>
                        </div>
                    </div>
                </form>
            </div>

            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveSelfTask()">Save task</button>
            </div>
        </div>
    </div>
</div>

<!-- Subordinate task detail modal -->
<div class="modal fade wk-modal" id="subTaskDetailModal" tabindex="-1" aria-labelledby="subTaskDetailTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Team task</div>
                    <h5 class="modal-title" id="subTaskDetailTitle">Task Details</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body" id="subTaskDetailBody">
                <div class="text-center py-5">
                    <div class="spinner-border spinner-border-sm" role="status"></div>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Close</button>
                <a href="#" id="subTaskDetailLink" class="wk-btn wk-btn-primary">
                    <i class="fas fa-arrow-up-right-from-square"></i> Open full page
                </a>
            </div>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
