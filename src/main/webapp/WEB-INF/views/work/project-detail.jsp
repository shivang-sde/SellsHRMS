<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring" %>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 wk-page">

    <!-- Store Project ID in global JS -->
    <script>
        window.projectId = "${projectId}";
    </script>

    <!-- Page header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <div class="wk-eyebrow"><span class="wk-eyebrow-dot"></span>Project workspace</div>
            <h2 class="wk-title" id="projectName">Loading project...</h2>
            <p class="wk-subtitle" id="projectDescription">Project overview and execution.</p>
        </div>
        <div class="wk-header-actions">
            <a href="${pageContext.request.contextPath}/work/projects" class="wk-btn wk-btn-quiet">
                <i class="fas fa-arrow-left"></i> Back to projects
            </a>
            <button type="button" class="wk-btn wk-btn-secondary" id="createTicketBtn" style="display: none;" onclick="openTicketModal()">
                <i class="fas fa-ticket-alt me-1"></i>Create ticket
            </button>
            <button type="button" class="wk-btn wk-btn-secondary" id="addMemberBtn" style="display: none;" onclick="openAddMemberModal()">
                <i class="fas fa-user-plus me-1"></i>Add member
            </button>
        </div>
    </div>

    <!-- Status badge strip -->
    <div class="wk-chip-row wk-toolbar" style="margin-bottom: 0; padding: 0; border: 0; background: transparent; box-shadow: none;">
        <span id="projectStatusBadge" class="wk-chip wk-chip--muted">—</span>
        <span id="projectMethodology" class="wk-chip wk-chip--muted">—</span>
        <span id="projectType" class="wk-chip wk-chip--muted">—</span>
        <span id="projectPriority" class="wk-chip wk-chip--muted">—</span>
    </div>

    <!-- Timeline & ownership facts -->
    <div class="wk-section" style="margin-top: 18px;">
        <dl class="wk-facts wk-facts--4">
            <div class="wk-fact">
                <dt>Start date</dt>
                <dd id="projectStartDate" class="wk-mono">—</dd>
            </div>
            <div class="wk-fact">
                <dt>End date</dt>
                <dd id="projectEndDate" class="wk-mono">—</dd>
            </div>
            <div class="wk-fact">
                <dt>Manager</dt>
                <dd id="projectManager">—</dd>
            </div>
            <div class="wk-fact">
                <dt>Team lead</dt>
                <dd id="projectTeamLead">—</dd>
            </div>
        </dl>
    </div>

    <!-- Attachments & members row -->
    <div class="wk-section">
        <div class="wk-card-grid">
            <!-- Project Attachments -->
            <div class="wk-project-card">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Attachments &amp; resources</h3>
                    <button type="button" class="wk-btn wk-btn-secondary" data-bs-toggle="modal" data-bs-target="#attachmentModal">
                        <i class="fas fa-plus me-1"></i> Add attachment
                    </button>
                </div>
                <div class="wk-panel-body is-flush" id="attachmentList">
                    <div class="wk-table-loading">
                        <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                        Loading attachments...
                    </div>
                </div>
            </div>

            <!-- Project Members -->
            <div class="wk-project-card">
                <div class="wk-panel-head">
                    <h3 class="wk-panel-title">Project members</h3>
                    <span id="addMemberBtn" style="display: none;"></span>
                </div>
                <div class="wk-panel-body is-flush">
                    <div class="wk-table-wrap">
                        <table class="wk-table" id="membersTable">
                            <thead>
                                <tr>
                                    <th scope="col">Name</th>
                                    <th scope="col">Department</th>
                                    <th scope="col" class="is-actions">Actions</th>
                                </tr>
                            </thead>
                            <tbody></tbody>
                        </table>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- Project tickets -->
    <section class="wk-section">
        <div class="wk-section-head">
            <h3 class="wk-section-title">Project tickets</h3>
            <p class="wk-section-subtitle">Track tasks, assignments, and progress across this project.</p>
        </div>
        <div class="wk-table-wrap">
            <table class="wk-table" id="ticketsTable">
                <thead>
                    <tr>
                        <th scope="col">Ticket</th>
                        <th scope="col">Status</th>
                        <th scope="col">Assignees</th>
                        <th scope="col" style="width: 130px;">Opened</th>
                        <th scope="col" style="width: 130px;">Due</th>
                        <th scope="col" class="is-actions" style="width: 150px;">Actions</th>
                    </tr>
                </thead>
                <tbody></tbody>
            </table>
        </div>
    </section>
</div>

<!-- CREATE / EDIT TICKET MODAL -->
<div class="modal fade wk-modal" id="ticketModal" tabindex="-1" aria-labelledby="ticketModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <form id="ticketForm" class="modal-content" enctype="multipart/form-data">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Ticket</div>
                    <h5 class="modal-title" id="ticketModalTitle">Create ticket</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body">
                <input type="hidden" name="projectId" id="ticketProjectId">

                <div class="row g-3">
                    <div class="col-md-6">
                        <label class="form-label" for="ticketTitleInput">Title <span class="wk-required">*</span></label>
                        <input type="text" class="form-control" id="ticketTitleInput" name="title" required>
                    </div>
                    <div class="col-md-6">
                        <label class="form-label" for="ticketStatusSelect2">Status <span class="wk-required">*</span></label>
                        <select class="form-select" id="ticketStatusSelect2" name="status" required>
                            <option value="OPEN">Open</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="ON_HOLD">On Hold</option>
                            <option value="COMPLETED">Completed</option>
                        </select>
                    </div>
                    <div class="col-12">
                        <label class="form-label" for="ticketDescriptionInput">Description</label>
                        <textarea class="form-control" id="ticketDescriptionInput" name="description" rows="3"></textarea>
                    </div>
                    <div class="col-md-6">
                        <label class="form-label" for="ticketStartDateInput">Start date <span class="wk-required">*</span></label>
                        <input type="date" class="form-control" id="ticketStartDateInput" name="startDate" required>
                    </div>
                    <div class="col-md-6">
                        <label class="form-label" for="ticketEndDateInput">End date</label>
                        <input type="date" class="form-control" id="ticketEndDateInput" name="endDate">
                    </div>
                    <div class="col-md-6">
                        <label class="form-label" for="ticketAssigneesSelect">Assignees</label>
                        <select class="form-select" id="ticketAssigneesSelect" multiple size="4" name="assigneeIds"></select>
                        <div class="form-text">Hold Ctrl / Cmd to select multiple project members.</div>
                    </div>
                    <div class="col-md-6">
                        <label class="form-label" for="ticketAttachments">Attachments</label>
                        <input type="file" class="form-control" id="ticketAttachments" name="attachments" multiple>
                        <div class="form-text">Optional supporting files for this ticket.</div>
                    </div>
                </div>
            </div>

            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveTicket()">Save ticket</button>
            </div>
        </form>
    </div>
</div>

<!-- UPDATE TICKET STATUS MODAL -->
<div class="modal fade wk-modal" id="ticketStatusModal" tabindex="-1" aria-labelledby="ticketStatusModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Ticket</div>
                    <h5 class="modal-title" id="ticketStatusModalTitle">Update ticket status</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <form id="ticketStatusForm">
                    <label class="form-label" for="ticketStatusSelect">Status <span class="wk-required">*</span></label>
                    <select class="form-select" id="ticketStatusSelect" required>
                        <option value="OPEN">Open</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="ON_HOLD">On Hold</option>
                        <option value="COMPLETED">Completed</option>
                    </select>
                </form>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveTicketStatus()">Update status</button>
            </div>
        </div>
    </div>
</div>

<!-- ADD MEMBER MODAL -->
<div class="modal fade wk-modal" id="addMemberModal" tabindex="-1" aria-labelledby="addMemberModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Project members</div>
                    <h5 class="modal-title" id="addMemberModalLabel">Add project members</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <label class="form-label" for="addMemberSelect">Select employees</label>
                <select class="form-select" id="addMemberSelect" multiple size="6"></select>
                <div class="form-text">Hold Ctrl / Cmd to select multiple members.</div>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveMembers()">Add selected</button>
            </div>
        </div>
    </div>
</div>

<!-- ADD ATTACHMENT MODAL -->
<div class="modal fade wk-modal" id="attachmentModal" tabindex="-1" aria-labelledby="attachmentModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Attachment</div>
                    <h5 class="modal-title" id="attachmentModalLabel">Add project attachment</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div class="wk-form-section">
                    <div class="wk-form-section-title"><i class="fas fa-circle-info" aria-hidden="true"></i> File</div>
                    <label class="form-label" for="attachmentTitle">Title <span class="wk-required">*</span></label>
                    <input type="text" class="form-control" id="attachmentTitle" placeholder="e.g., Architecture spec">

                    <label class="form-label" for="attachmentType">Attachment type</label>
                    <select class="form-select" id="attachmentType">
                        <option value="FILE">File upload</option>
                        <option value="LINK">External link</option>
                    </select>

                    <div id="fileInputContainer" class="mt-3">
                        <label class="form-label" for="attachmentFiles">Select file(s) <span class="wk-required">*</span></label>
                        <input type="file" class="form-control" id="attachmentFiles" multiple>
                    </div>
                    <div id="linkInputContainer" style="display: none;">
                        <label class="form-label" for="attachmentUrl">URL <span class="wk-required">*</span></label>
                        <input type="url" class="form-control" id="attachmentUrl" placeholder="https://...">
                    </div>

                    <label class="form-label" for="attachmentDescription">Description</label>
                    <textarea class="form-control" id="attachmentDescription" rows="2" placeholder="Optional notes"></textarea>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" id="saveAttachmentBtn" onclick="saveAttachment()">Save</button>
            </div>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
