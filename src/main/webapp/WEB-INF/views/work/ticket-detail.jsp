<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring" %>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 wk-ticket-detail wk-page">

    <!-- Header -->
    <div class="row mb-4 align-items-end">
        <div class="col-md-8">
            <nav aria-label="breadcrumb" class="mb-2">
                <ol class="wk-breadcrumb small text-uppercase fw-bold">
                    <li class="wk-breadcrumb-item"><a href="${pageContext.request.contextPath}/work/projects" class="text-decoration-none">Projects</a></li>
                    <li class="wk-breadcrumb-item" aria-current="page" id="ticketProject">Loading…</li>
                </ol>
            </nav>
            <h1 id="ticketTitle" class="wk-detail-title">---</h1>
        </div>
        <div class="col-md-4 text-md-end mt-3 mt-md-0">
            <div class="wk-ticket-head">
                <span id="ticketStatusBadge" class="wk-chip wk-chip--muted">—</span>
                <div class="wk-ticket-actions">
                    <button type="button" class="wk-btn wk-btn-primary" onclick="openTaskModal()">
                        <i class="fas fa-plus-circle me-2"></i>Add work update
                    </button>
                </div>
            </div>
        </div>
    </div>

    <div class="row g-4">
        <!-- Description -->
        <div class="col-lg-8">
            <div class="wk-panel">
                <div class="wk-panel-head">
                    <div class="wk-description-box">
                        <span class="wk-description-icon"><i class="fas fa-file-alt" aria-hidden="true"></i></span>
                        <div class="wk-description-body">
                            <div class="wk-panel-title" style="font-size: 13px; margin-bottom: 6px;">Ticket description</div>
                            <div id="ticketDescription" style="overflow-wrap: anywhere; white-space: pre-wrap;">Loading description…</div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Tasks / work updates -->
            <div class="wk-panel wk-section" style="margin-top: 16px;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Work updates &amp; tasks</h3>
                </div>
                <div class="wk-panel-body is-flush">
                    <div class="table-responsive">
                        <table class="wk-table" id="tasksTable">
                            <thead>
                                <tr>
                                    <th scope="col">Title</th>
                                    <th scope="col">Description</th>
                                    <th scope="col">Author</th>
                                    <th scope="col" style="width: 150px;">Date</th>
                                    <th scope="col" style="width: 110px;">Files</th>
                                    <th scope="col" class="is-actions" style="width: 110px;">Actions</th>
                                </tr>
                            </thead>
                            <tbody></tbody>
                        </table>
                    </div>
                </div>
            </div>
        </div>

        <!-- Sidebar -->
        <div class="col-lg-4">
            <!-- Timeline & assignees -->
            <div class="wk-panel wk-section" style="margin-top: 0;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Timeline &amp; assignees</h3>
                </div>
                <div class="wk-panel-body">
                    <div class="wk-kv">
                        <div class="wk-kv-item">
                            <dt>Start date</dt>
                            <dd id="ticketStartDate" class="wk-mono">—</dd>
                        </div>
                        <div class="wk-kv-item">
                            <dt>End date</dt>
                            <dd id="ticketEndDate" class="wk-mono">—</dd>
                        </div>
                        <div class="wk-kv-item">
                            <dt>Created by</dt>
                            <dd>
                                <div class="wk-creator">
                                    <span class="wk-creator-initials" id="creatorInitials">?</span>
                                    <span id="ticketCreatedBy" class="wk-person-name">—</span>
                                </div>
                            </dd>
                        </div>
                        <div class="wk-kv-item">
                            <dt>Assignees</dt>
                            <dd id="ticketAssignees" class="wk-person-chips"></dd>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Attachments -->
            <div class="wk-panel wk-section" style="margin-top: 16px;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Attachments</h3>
                </div>
                <div class="wk-panel-body" id="ticketAttachmentsList">
                    <div class="text-center py-3">
                        <span class="spinner-border spinner-border-sm me-1" role="status" aria-hidden="true"></span>
                        Loading attachments…
                    </div>
                </div>
            </div>

            <!-- Activity log -->
            <div class="wk-panel wk-section" style="margin-top: 16px;">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Activity log</h3>
                </div>
                <div class="wk-panel-body">
                    <ul class="wk-timeline" id="ticketActivityList">
                    </ul>
                </div>
            </div>
        </div>
    </div>
</div>

<!-- Task Modal -->
<div class="modal fade wk-modal" id="taskModal" tabindex="-1" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <form id="taskForm" class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Work update</div>
                    <h5 class="modal-title" id="taskModalTitle">Add task</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <c:if test="${not empty ticketId}">
                    <input type="hidden" name="ticketId" id="taskTicketId" value="${ticketId}">
                </c:if>

                <div class="wk-form-section">
                    <div class="wk-form-section-title"><i class="fas fa-circle-info" aria-hidden="true"></i> Update</div>
                    <label class="form-label" for="taskUpdateTitle">Update title <span class="wk-required">*</span></label>
                    <input type="text" class="form-control" id="taskUpdateTitle" name="title" placeholder="What did you do?" required>

                    <label class="form-label" for="taskUpdateDescription">Detailed description <span class="wk-required">*</span></label>
                    <textarea class="form-control" id="taskUpdateDescription" name="description" rows="4" placeholder="Describe your progress…" required></textarea>
                </div>

                <div id="attachmentRows" class="wk-upload-box">
                    <div class="d-flex justify-content-between align-items-center mb-2">
                        <label class="form-label">Attachments</label>
                        <button type="button" class="wk-btn wk-btn-secondary" onclick="addAttachmentRow()">
                            <i class="fas fa-plus-circle me-1"></i>Add file
                        </button>
                    </div>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Close</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveTicketWorkUpdate()">Save progress</button>
            </div>
        </form>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
