<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<div class="container-fluid py-4 tickets-page">
    <!-- Page Header -->
    <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
        <div>
            <h2 class="fw-bold text-slate-900 mb-1">
                <i class="fas fa-ticket-alt text-info me-2"></i>Tickets
            </h2>
            <p class="text-muted small mb-0">Track, assign, and resolve support and work tickets.</p>
        </div>
        <button type="button" class="btn btn-dark rounded-pill px-4 py-2 fw-semibold shadow-sm" onclick="openTicketModal()">
            <i class="fas fa-plus me-2"></i>New Ticket
        </button>
    </div>

    <!-- Filters Card -->
    <div class="card border-0 shadow-sm rounded-4 mb-4">
        <div class="card-body p-3 p-md-4">
            <div class="row g-3 align-items-center">
                <div class="col-12 col-md-3">
                    <div class="input-group">
                        <span class="input-group-text bg-slate-50 border-end-0 text-muted">
                            <i class="fas fa-search"></i>
                        </span>
                        <input type="text" class="form-control border-start-0 bg-slate-50" id="ticketSearchInput"
                               placeholder="Search tickets...">
                    </div>
                </div>
                <div class="col-6 col-md-2">
                    <select class="form-select bg-slate-50" id="ticketStatusFilter" aria-label="Filter by status">
                        <option value="">All Status</option>
                        <option value="OPEN">Open</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="RESOLVED">Resolved</option>
                        <option value="CLOSED">Closed</option>
                    </select>
                </div>
                <div class="col-6 col-md-2">
                    <select class="form-select bg-slate-50" id="ticketPriorityFilter" aria-label="Filter by priority">
                        <option value="">All Priorities</option>
                        <option value="HIGH">High</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="LOW">Low</option>
                    </select>
                </div>
                <div class="col-6 col-md-2">
                    <select class="form-select bg-slate-50" id="ticketTypeFilter" aria-label="Filter by type">
                        <option value="">All Types</option>
                        <option value="BUG">Bug</option>
                        <option value="FEATURE">Feature</option>
                        <option value="SUPPORT">Support</option>
                        <option value="INQUIRY">Inquiry</option>
                    </select>
                </div>
                <div class="col-6 col-md-3">
                    <div class="d-flex gap-2">
                        <button type="button" class="btn btn-outline-dark rounded-pill px-3 fw-semibold flex-grow-1"
                                onclick="loadMyTickets()">
                            <i class="fas fa-user me-1"></i>My Tickets
                        </button>
                        <button type="button" class="btn btn-light border rounded-pill px-3"
                                onclick="resetTicketFilters()" title="Reset Filters" aria-label="Reset Filters">
                            <i class="fas fa-redo"></i>
                        </button>
                    </div>
                </div>
            </div>
        </div>
    </div>

    <!-- Tickets Table Card -->
    <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
        <div class="card-body p-0">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="ticketsTable">
                    <thead class="bg-slate-50 border-bottom">
                        <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                            <th class="ps-4">Title</th>
                            <th>Status</th>
                            <th>Reporter</th>
                            <th>Start Date</th>
                            <th>Expiry Date</th>
                            <th class="pe-4 text-end">Actions</th>
                        </tr>
                    </thead>
                    <tbody class="table-border-bottom-0">
                        <tr>
                            <td colspan="6" class="text-center py-5">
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
    <!-- SUBORDINATE TICKETS SECTION (shown if manager) -->
    <!-- ============================================ -->
    <div id="subordinateTicketsSection" class="mt-5" style="display: none;">
        <div class="d-flex flex-wrap justify-content-between align-items-end gap-2 mb-3">
            <div>
                <h3 class="fw-bold text-slate-900 mb-1">
                    <i class="fas fa-users-cog text-warning me-2"></i>Team Tickets
                </h3>
                <p class="text-muted small mb-0">Independent tickets created by or assigned to your subordinates.</p>
            </div>
        </div>

        <div class="card border-0 shadow-sm rounded-4 mb-3">
            <div class="card-body p-3">
                <div class="row g-2 align-items-center">
                    <div class="col-6 col-md-auto">
                        <input type="date" class="form-control form-control-sm bg-slate-50" id="subTicketDateFilter"
                               title="From date" onchange="loadSubordinateTickets()">
                    </div>
                    <div class="col-auto text-muted small d-none d-md-block">to</div>
                    <div class="col-6 col-md-auto">
                        <input type="date" class="form-control form-control-sm bg-slate-50" id="subTicketDateFilterEnd"
                               title="To date" onchange="loadSubordinateTickets()">
                    </div>
                    <div class="col-12 col-sm-6 col-md-3">
                        <div class="input-group input-group-sm">
                            <span class="input-group-text bg-slate-50 border-end-0 text-muted">
                                <i class="fas fa-search"></i>
                            </span>
                            <input type="text" class="form-control border-start-0 bg-slate-50" id="subTicketSearch"
                                   placeholder="Search team tickets..." oninput="filterSubordinateTickets()">
                        </div>
                    </div>
                    <div class="col-6 col-sm-3 col-md-2">
                        <select class="form-select form-select-sm bg-slate-50" id="subTicketStatusFilter"
                                aria-label="Filter team tickets by status" onchange="filterSubordinateTickets()">
                            <option value="">All Statuses</option>
                            <option value="OPEN">Open</option>
                            <option value="ASSIGNED">Assigned</option>
                            <option value="IN_PROGRESS">In Progress</option>
                            <option value="ON_HOLD">On Hold</option>
                            <option value="COMPLETED">Completed</option>
                            <option value="CANCELLED">Cancelled</option>
                        </select>
                    </div>
                    <div class="col-6 col-sm-3 col-md-2">
                        <select class="form-select form-select-sm bg-slate-50" id="subTicketEmployeeFilter"
                                aria-label="Filter team tickets by employee" onchange="filterSubordinateTickets()">
                            <option value="">All Employees</option>
                        </select>
                    </div>
                </div>
            </div>
        </div>

        <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
            <div class="card-body p-0">
                <div class="table-responsive">
                    <table class="table table-hover align-middle mb-0" id="subordinateTicketsTable">
                        <thead class="bg-slate-50 border-bottom">
                            <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                                <th class="ps-4">Title</th>
                                <th>Employee</th>
                                <th>Status</th>
                                <th>Assignees</th>
                                <th>Start Date</th>
                                <th>End Date</th>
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

<!-- Ticket Modal -->
<div class="modal fade" id="ticketModal" tabindex="-1" aria-labelledby="ticketModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900">
                    <i class="fas fa-ticket-alt text-info me-2"></i>
                    <span id="ticketModalTitle">Create / Edit Ticket</span>
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body p-4 bg-slate-50">
                <!-- Nav Tabs -->
                <ul class="nav nav-pills gap-2 mb-4" id="ticketTabs" role="tablist">
                    <li class="nav-item" role="presentation">
                        <button class="nav-link active rounded-pill px-3 fw-semibold" id="ticketDetailsTab"
                                data-bs-toggle="tab" data-bs-target="#ticketDetails" type="button" role="tab">
                            Details
                        </button>
                    </li>
                    <li class="nav-item" role="presentation">
                        <button class="nav-link rounded-pill px-3 fw-semibold" id="ticketAttachmentsTab"
                                data-bs-toggle="tab" data-bs-target="#ticketAttachments" type="button" role="tab">
                            Attachments
                        </button>
                    </li>
                    <li class="nav-item" role="presentation">
                        <button class="nav-link rounded-pill px-3 fw-semibold" id="ticketActivityTab"
                                data-bs-toggle="tab" data-bs-target="#ticketActivity" type="button" role="tab">
                            Activity Log
                        </button>
                    </li>
                </ul>

                <!-- Tab Contents -->
                <div class="tab-content">
                    <!-- DETAILS TAB -->
                    <div class="tab-pane fade show active" id="ticketDetails" role="tabpanel">
                        <form id="ticketForm">
                            <div class="row g-3">
                                <div class="col-12">
                                    <label class="form-label">Title <span class="text-danger">*</span></label>
                                    <input type="text" class="form-control bg-white" name="title" required>
                                </div>

                                <div class="col-md-6">
                                    <label class="form-label">Status <span class="text-danger">*</span></label>
                                    <select class="form-select bg-white" name="status" required>
                                        <option value="OPEN">Open</option>
                                        <option value="IN_PROGRESS">In Progress</option>
                                        <option value="ON_HOLD">On Hold</option>
                                        <option value="COMPLETED">Completed</option>
                                        <option value="CANCELLED">Cancelled</option>
                                    </select>
                                </div>

                                <div class="col-md-6">
                                    <label class="form-label">Project (optional)</label>
                                    <select class="form-select bg-white" name="projectId"></select>
                                </div>

                                <div class="col-12">
                                    <label class="form-label">Description</label>
                                    <textarea class="form-control bg-white" name="description" rows="4"></textarea>
                                </div>

                                <div class="col-md-6">
                                    <label class="form-label">Start Date</label>
                                    <input type="date" class="form-control bg-white" name="startDate">
                                </div>
                                <div class="col-md-6">
                                    <label class="form-label">End Date</label>
                                    <input type="date" class="form-control bg-white" name="endDate">
                                </div>

                                <div class="col-12">
                                    <label class="form-label">Assignees</label>
                                    <select class="form-select bg-white" id="ticketAssigneesSelect" name="assigneeIds" multiple></select>
                                    <small class="text-muted">Only team members can be assigned.</small>
                                </div>
                            </div>
                        </form>
                    </div>

                    <!-- ATTACHMENTS TAB -->
                    <div class="tab-pane fade" id="ticketAttachments" role="tabpanel">
                        <div id="attachmentsUploadArea" class="p-3 border rounded-3 bg-white">
                            <div id="attachmentRows">
                                <div class="attachment-row d-flex flex-column flex-sm-row align-items-sm-center gap-2 mb-2">
                                    <input type="file" class="form-control" name="attachments" required>
                                    <input type="text" class="form-control" name="attachmentDescriptions"
                                           placeholder="Add note or description (optional)">
                                </div>
                            </div>
                            <div class="d-flex flex-wrap gap-2 mt-3">
                                <button type="button" class="btn btn-sm btn-outline-secondary rounded-pill px-3 fw-semibold"
                                        onclick="addAttachmentRow()">
                                    <i class="fas fa-plus me-1"></i>Add another file
                                </button>
                                <button type="button" class="btn btn-sm btn-dark rounded-pill px-3 fw-semibold"
                                        onclick="uploadTicketAttachments(editingTicketId)">
                                    <i class="fas fa-upload me-1"></i>Upload All
                                </button>
                            </div>
                        </div>

                        <hr class="my-4">

                        <h6 class="fw-bold text-slate-900 mb-2">Uploaded Attachments</h6>
                        <div id="ticketAttachmentsList" class="mt-2"></div>
                    </div>

                    <!-- ACTIVITY TAB -->
                    <div class="tab-pane fade" id="ticketActivity" role="tabpanel">
                        <ul id="ticketActivityList" class="list-group list-group-flush rounded-3 border bg-white"></ul>
                    </div>
                </div>
            </div>

            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveTicket()">Save Ticket</button>
            </div>
        </div>
    </div>
</div>

<!-- =============================== -->
<!-- SUBORDINATE TICKET DETAIL MODAL -->
<!-- =============================== -->
<div class="modal fade" id="subTicketDetailModal" tabindex="-1" aria-labelledby="subTicketDetailTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900">
                    <i class="fas fa-ticket-alt text-warning me-2"></i>
                    <span id="subTicketDetailTitle">Ticket Details</span>
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body p-4 bg-slate-50" id="subTicketDetailBody">
                <div class="text-center py-5">
                    <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
                </div>
            </div>
            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Close</button>
                <a href="#" id="subTicketDetailLink" class="btn btn-dark rounded-pill px-4 fw-semibold">
                    <i class="fas fa-external-link-alt me-1"></i>Open Full Page
                </a>
            </div>
        </div>
    </div>
</div>