<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%@ taglib uri="http://www.springframework.org/tags" prefix="spring" %>
<%@ page contentType="text/html;charset=UTF-8" language="java" %>

<div class="container-fluid py-4 project-details-page">

    <!-- Store Project ID in global JS -->
    <script>
        window.projectId = "${projectId}";
    </script>

    <!-- Back Navigation -->
    <div class="mb-3">
        <a href="${pageContext.request.contextPath}/work/projects"
           class="btn btn-sm btn-light rounded-pill px-3 fw-semibold text-slate-700 border">
            <i class="fas fa-arrow-left me-1"></i> Back to Projects
        </a>
    </div>

    <!-- PROJECT HEADER CARD -->
    <div class="card border-0 shadow-sm rounded-4 mb-4 overflow-hidden">
        <div class="card-header bg-white py-3 px-4 border-bottom d-flex flex-wrap justify-content-between align-items-center gap-2">
            <div class="d-flex align-items-center gap-2">
                <div class="work-stat-icon bg-primary bg-opacity-10 text-primary" style="width: 40px; height: 40px; font-size: 1.05rem;">
                    <i class="fas fa-project-diagram"></i>
                </div>
                <div>
                    <h4 class="fw-bold text-slate-900 mb-0" id="projectName">Loading project...</h4>
                    <span class="text-muted small">Project Overview &amp; Execution</span>
                </div>
            </div>
            <div id="projectStatusBadge"></div>
        </div>

        <div class="card-body p-4">
            <p id="projectDescription" class="text-slate-700 mb-4"></p>

            <div class="row g-3">
                <!-- Metadata Pills -->
                <div class="col-12 col-lg-6">
                    <div class="p-3 rounded-3 bg-slate-50 border h-100">
                        <span class="text-muted text-uppercase fw-bold d-block mb-3" style="font-size: 0.7rem; letter-spacing: 0.05em;">
                            Classification &amp; Delivery
                        </span>
                        <div class="row g-3">
                            <div class="col-4">
                                <small class="text-muted d-block">Methodology</small>
                                <span class="fw-semibold text-slate-900 small" id="projectMethodology">-</span>
                            </div>
                            <div class="col-4">
                                <small class="text-muted d-block">Type</small>
                                <span class="fw-semibold text-slate-900 small" id="projectType">-</span>
                            </div>
                            <div class="col-4">
                                <small class="text-muted d-block">Priority</small>
                                <span class="fw-semibold text-slate-900 small" id="projectPriority">-</span>
                            </div>
                        </div>
                    </div>
                </div>

                <!-- Timeline & Leadership -->
                <div class="col-12 col-lg-6">
                    <div class="p-3 rounded-3 bg-slate-50 border h-100">
                        <span class="text-muted text-uppercase fw-bold d-block mb-3" style="font-size: 0.7rem; letter-spacing: 0.05em;">
                            Timeline &amp; Ownership
                        </span>
                        <div class="row g-3">
                            <div class="col-6 col-sm-3">
                                <small class="text-muted d-block">Start Date</small>
                                <span class="fw-semibold text-slate-900 small tabular-nums" id="projectStartDate">-</span>
                            </div>
                            <div class="col-6 col-sm-3">
                                <small class="text-muted d-block">End Date</small>
                                <span class="fw-semibold text-slate-900 small tabular-nums" id="projectEndDate">-</span>
                            </div>
                            <div class="col-6 col-sm-3">
                                <small class="text-muted d-block">Manager</small>
                                <span class="fw-semibold text-slate-900 small" id="projectManager">-</span>
                            </div>
                            <div class="col-6 col-sm-3">
                                <small class="text-muted d-block">Team Lead</small>
                                <span class="fw-semibold text-slate-900 small" id="projectTeamLead">-</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- ATTACHMENTS & MEMBERS ROW -->
    <div class="row g-4 mb-4">
        <!-- Project Attachments -->
        <div class="col-12 col-lg-6">
            <div class="card border-0 shadow-sm rounded-4 h-100 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <h6 class="fw-bold text-slate-900 mb-0">
                        <i class="fas fa-paperclip text-primary me-2"></i>Attachments &amp; Resources
                    </h6>
                    <button type="button" class="btn btn-sm btn-outline-dark rounded-pill px-3 fw-semibold"
                            data-bs-toggle="modal" data-bs-target="#attachmentModal">
                        <i class="fas fa-plus me-1"></i> Add Attachment
                    </button>
                </div>
                <div class="card-body p-3">
                    <div id="attachmentList" class="list-group list-group-flush"></div>
                </div>
            </div>
        </div>

        <!-- Project Members -->
        <div class="col-12 col-lg-6">
            <div class="card border-0 shadow-sm rounded-4 h-100 overflow-hidden">
                <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                    <h6 class="fw-bold text-slate-900 mb-0">
                        <i class="fas fa-users text-info me-2"></i>Project Members
                    </h6>
                    <button type="button" class="btn btn-sm btn-outline-dark rounded-pill px-3 fw-semibold"
                            id="addMemberBtn" style="display:none;">
                        <i class="fas fa-user-plus me-1"></i> Add Member
                    </button>
                </div>
                <div class="card-body p-0">
                    <div class="table-responsive">
                        <table class="table table-hover align-middle mb-0" id="membersTable">
                            <thead class="bg-slate-50 border-bottom">
                                <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                                    <th class="ps-4">Name</th>
                                    <th>Department</th>
                                    <th class="pe-4 text-end">Actions</th>
                                </tr>
                            </thead>
                            <tbody></tbody>
                        </table>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- PROJECT TICKETS -->
    <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
        <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
            <div>
                <h6 class="fw-bold text-slate-900 mb-0">
                    <i class="fas fa-ticket-alt text-success me-2"></i>Project Tickets
                </h6>
                <span class="text-muted small">Track tasks, assignments, and progress across this project</span>
            </div>
            <button type="button" class="btn btn-sm btn-dark rounded-pill px-3 fw-semibold"
                    id="createTicketBtn" style="display:none;">
                <i class="fas fa-plus me-1"></i> Create Ticket
            </button>
        </div>
        <div class="card-body p-0">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="ticketsTable">
                    <thead class="bg-slate-50 border-bottom">
                        <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                            <th class="ps-4">Title</th>
                            <th>Status</th>
                            <th>Assignees</th>
                            <th>Start</th>
                            <th>End</th>
                            <th class="pe-4 text-end">Actions</th>
                        </tr>
                    </thead>
                    <tbody></tbody>
                </table>
            </div>
        </div>
    </div>

</div>

<!-- CREATE / EDIT TICKET MODAL -->
<div class="modal fade" id="ticketModal" tabindex="-1" aria-labelledby="ticketModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <form id="ticketForm" class="modal-content border-0 shadow-lg rounded-4" enctype="multipart/form-data">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900" id="ticketModalTitle">Create Ticket</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body p-4 bg-slate-50">
                <input type="hidden" name="projectId" id="ticketProjectId">

                <div class="row g-3">
                    <div class="col-md-6">
                        <label class="form-label">Title <span class="text-danger">*</span></label>
                        <input type="text" class="form-control" name="title" required>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label">Status <span class="text-danger">*</span></label>
                        <select class="form-select" name="status" required>
                            <option value="OPEN">Open</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="ON_HOLD">On Hold</option>
                            <option value="COMPLETED">Completed</option>
                        </select>
                    </div>

                    <div class="col-12">
                        <label class="form-label">Description</label>
                        <textarea class="form-control" name="description" rows="3"></textarea>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label">Start Date <span class="text-danger">*</span></label>
                        <input type="date" class="form-control" name="startDate" required>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label">End Date</label>
                        <input type="date" class="form-control" name="endDate">
                    </div>

                    <div class="col-md-6">
                        <label class="form-label">Assignees</label>
                        <select class="form-select" id="ticketAssigneesSelect" multiple size="4"></select>
                        <small class="text-muted">Hold Ctrl / Cmd to select multiple project members.</small>
                    </div>

                    <div class="col-md-6">
                        <label class="form-label">Attachments</label>
                        <input type="file" class="form-control" id="ticketAttachments" name="attachments" multiple>
                        <small class="text-muted">Optional supporting files for this ticket.</small>
                    </div>
                </div>
            </div>

            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveTicket()">Save Ticket</button>
            </div>
        </form>
    </div>
</div>

<!-- UPDATE TICKET STATUS MODAL -->
<div class="modal fade" id="ticketStatusModal" tabindex="-1" aria-labelledby="ticketStatusModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900" id="ticketStatusModalTitle">Update Ticket Status</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body p-4 bg-slate-50">
                <form id="ticketStatusForm">
                    <label for="ticketStatusSelect" class="form-label">Status</label>
                    <select class="form-select" id="ticketStatusSelect" required>
                        <option value="OPEN">Open</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="ON_HOLD">On Hold</option>
                        <option value="COMPLETED">Completed</option>
                    </select>
                </form>
            </div>
            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveTicketStatus()">Update Status</button>
            </div>
        </div>
    </div>
</div>

<!-- ADD MEMBER MODAL -->
<div class="modal fade" id="addMemberModal" tabindex="-1" aria-labelledby="addMemberModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900" id="addMemberModalLabel">Add Project Members</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body p-4 bg-slate-50">
                <label for="addMemberSelect" class="form-label">Select Employees</label>
                <select class="form-select" id="addMemberSelect" multiple size="6"></select>
                <small class="text-muted d-block mt-2">Hold Ctrl / Cmd to select multiple members.</small>
            </div>
            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveMembers()">Add Selected</button>
            </div>
        </div>
    </div>
</div>

<!-- ADD ATTACHMENT MODAL -->
<div class="modal fade" id="attachmentModal" tabindex="-1" aria-labelledby="attachmentModalLabel" aria-hidden="true">
    <div class="modal-dialog modal-dialog-centered">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900" id="attachmentModalLabel">Add Project Attachment</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body p-4 bg-slate-50">
                <div class="mb-3">
                    <label for="attachmentTitle" class="form-label">Title <span class="text-danger">*</span></label>
                    <input type="text" class="form-control" id="attachmentTitle" placeholder="e.g., Architecture Spec">
                </div>
                <div class="mb-3">
                    <label for="attachmentType" class="form-label">Attachment Type</label>
                    <select class="form-select" id="attachmentType">
                        <option value="FILE">File Upload</option>
                        <option value="LINK">External Link</option>
                    </select>
                </div>
                <div class="mb-3" id="fileInputContainer">
                    <label for="attachmentFiles" class="form-label">Select File(s) <span class="text-danger">*</span></label>
                    <input type="file" class="form-control" id="attachmentFiles" multiple>
                </div>
                <div class="mb-3" id="linkInputContainer" style="display:none;">
                    <label for="attachmentUrl" class="form-label">URL <span class="text-danger">*</span></label>
                    <input type="url" class="form-control" id="attachmentUrl" placeholder="https://...">
                </div>
                <div class="mb-0">
                    <label for="attachmentDescription" class="form-label">Description</label>
                    <textarea class="form-control" id="attachmentDescription" rows="2" placeholder="Optional notes"></textarea>
                </div>
            </div>
            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-primary rounded-pill px-4 fw-semibold" id="saveAttachmentBtn" onclick="saveAttachment()">Save</button>
            </div>
        </div>
    </div>
</div>