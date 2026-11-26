<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<link rel="stylesheet" href="${pageContext.request.contextPath}/css/work.css">

<div class="container-fluid py-4 wk-page">
    <!-- Page header -->
    <div class="wk-header">
        <div class="wk-header-main">
            <div class="wk-eyebrow"><span class="wk-eyebrow-dot"></span>Productivity</div>
            <h2 class="wk-title">Tickets</h2>
            <p class="wk-subtitle">Track support and delivery work from the first report to the final close.</p>
        </div>
        <div class="wk-header-actions">
            <button type="button" class="wk-btn wk-btn-primary" onclick="openTicketModal()">
                <i class="fas fa-plus"></i> New ticket
            </button>
        </div>
    </div>

    <!-- Filter toolbar -->
    <div class="wk-toolbar" role="search">
        <div class="wk-toolbar-search">
            <i class="fas fa-magnifying-glass" aria-hidden="true"></i>
            <input type="text" class="wk-input" id="ticketSearchInput" placeholder="Search tickets..." aria-label="Search tickets">
        </div>
        <select class="wk-select" id="ticketStatusFilter" aria-label="Filter tickets by status">
            <option value="">All statuses</option>
            <option value="OPEN">Open</option>
            <option value="IN_PROGRESS">In Progress</option>
            <option value="RESOLVED">Resolved</option>
            <option value="CLOSED">Closed</option>
        </select>
        <select class="wk-select" id="ticketPriorityFilter" aria-label="Filter tickets by priority">
            <option value="">All priorities</option>
            <option value="HIGH">High</option>
            <option value="MEDIUM">Medium</option>
            <option value="LOW">Low</option>
        </select>
        <select class="wk-select" id="ticketTypeFilter" aria-label="Filter tickets by type">
            <option value="">All types</option>
            <option value="BUG">Bug</option>
            <option value="FEATURE">Feature</option>
            <option value="SUPPORT">Support</option>
            <option value="INQUIRY">Inquiry</option>
        </select>
        <div class="wk-toolbar-end">
            <button type="button" class="wk-btn wk-btn-secondary" onclick="loadMyTickets()">
                <i class="fas fa-user"></i> My tickets
            </button>
            <button type="button" class="wk-btn wk-btn-quiet" onclick="resetTicketFilters()" title="Reset filters" aria-label="Reset filters">
                <i class="fas fa-arrow-rotate-left"></i>
            </button>
        </div>
    </div>

    <!-- Tickets -->
    <div class="wk-table-wrap">
        <table class="wk-table" id="ticketsTable">
            <thead>
                <tr>
                    <th scope="col">Ticket</th>
                    <th scope="col">Status</th>
                    <th scope="col">Reporter</th>
                    <th scope="col">Opened</th>
                    <th scope="col">Due</th>
                    <th scope="col" class="is-actions">Actions</th>
                </tr>
            </thead>
            <tbody>
                <tr>
                    <td colspan="6" class="wk-table-loading">
                        <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                        Loading tickets...
                    </td>
                </tr>
            </tbody>
        </table>
    </div>

    <!-- Team tickets -->
    <section class="wk-section" id="subordinateTicketsSection" style="display: none;" aria-labelledby="teamTicketsHeading">
        <div class="wk-section-head">
            <div>
                <h3 class="wk-section-title" id="teamTicketsHeading">Team tickets</h3>
                <p class="wk-section-subtitle">Independent tickets created by or assigned to people who report to you.</p>
            </div>
        </div>

        <div class="wk-toolbar">
            <div class="wk-date-range">
                <label class="visually-hidden" for="subTicketDateFilter">From date</label>
                <input type="date" class="wk-input" id="subTicketDateFilter" title="From date" onchange="loadSubordinateTickets()">
                <span class="wk-range-sep" aria-hidden="true">→</span>
                <label class="visually-hidden" for="subTicketDateFilterEnd">To date</label>
                <input type="date" class="wk-input" id="subTicketDateFilterEnd" title="To date" onchange="loadSubordinateTickets()">
            </div>
            <div class="wk-toolbar-search">
                <i class="fas fa-magnifying-glass" aria-hidden="true"></i>
                <input type="text" class="wk-input" id="subTicketSearch" placeholder="Search team tickets..." aria-label="Search team tickets" oninput="filterSubordinateTickets()">
            </div>
            <select class="wk-select" id="subTicketStatusFilter" aria-label="Filter team tickets by status" onchange="filterSubordinateTickets()">
                <option value="">All statuses</option>
                <option value="OPEN">Open</option>
                <option value="ASSIGNED">Assigned</option>
                <option value="IN_PROGRESS">In Progress</option>
                <option value="ON_HOLD">On Hold</option>
                <option value="COMPLETED">Completed</option>
                <option value="CANCELLED">Cancelled</option>
            </select>
            <select class="wk-select" id="subTicketEmployeeFilter" aria-label="Filter team tickets by employee" onchange="filterSubordinateTickets()">
                <option value="">All employees</option>
            </select>
        </div>

        <div class="wk-table-wrap">
            <table class="wk-table" id="subordinateTicketsTable">
                <thead>
                    <tr>
                        <th scope="col">Ticket</th>
                        <th scope="col">Employee</th>
                        <th scope="col">Status</th>
                        <th scope="col">Assignees</th>
                        <th scope="col">Opened</th>
                        <th scope="col">Due</th>
                        <th scope="col" class="is-actions">Actions</th>
                    </tr>
                </thead>
                <tbody>
                    <tr>
                        <td colspan="7" class="wk-table-loading">
                            <span class="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true"></span>
                            Loading team tickets...
                        </td>
                    </tr>
                </tbody>
            </table>
        </div>
    </section>
</div>

<!-- Ticket Modal -->
<div class="modal fade wk-modal" id="ticketModal" tabindex="-1" aria-labelledby="ticketModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Ticket</div>
                    <h5 class="modal-title" id="ticketModalTitle">Create / Edit Ticket</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body">
                <ul class="nav nav-pills" id="ticketTabs" role="tablist">
                    <li class="nav-item" role="presentation">
                        <button class="nav-link active" id="ticketDetailsTab" data-bs-toggle="tab" data-bs-target="#ticketDetails" type="button" role="tab" aria-controls="ticketDetails" aria-selected="true">
                            Details
                        </button>
                    </li>
                    <li class="nav-item" role="presentation">
                        <button class="nav-link" id="ticketAttachmentsTab" data-bs-toggle="tab" data-bs-target="#ticketAttachments" type="button" role="tab" aria-controls="ticketAttachments" aria-selected="false">
                            Attachments
                        </button>
                    </li>
                    <li class="nav-item" role="presentation">
                        <button class="nav-link" id="ticketActivityTab" data-bs-toggle="tab" data-bs-target="#ticketActivity" type="button" role="tab" aria-controls="ticketActivity" aria-selected="false">
                            Activity
                        </button>
                    </li>
                </ul>

                <div class="tab-content">
                    <!-- Details -->
                    <div class="tab-pane fade show active" id="ticketDetails" role="tabpanel" aria-labelledby="ticketDetailsTab">
                        <form id="ticketForm">
                            <div class="row g-3">
                                <div class="col-12">
                                    <label class="form-label" for="ticketTitleInput">Title <span class="wk-required">*</span></label>
                                    <input type="text" class="form-control" id="ticketTitleInput" name="title" required placeholder="Short, specific summary">
                                </div>
                                <div class="col-sm-6">
                                    <label class="form-label" for="ticketStatusSelect">Status <span class="wk-required">*</span></label>
                                    <select class="form-select" id="ticketStatusSelect" name="status" required>
                                        <option value="OPEN">Open</option>
                                        <option value="IN_PROGRESS">In Progress</option>
                                        <option value="ON_HOLD">On Hold</option>
                                        <option value="COMPLETED">Completed</option>
                                        <option value="CANCELLED">Cancelled</option>
                                    </select>
                                </div>
                                <div class="col-sm-6">
                                    <label class="form-label" for="ticketProjectSelect">Project (optional)</label>
                                    <select class="form-select" id="ticketProjectSelect" name="projectId"></select>
                                </div>
                                <div class="col-12">
                                    <label class="form-label" for="ticketDescriptionInput">Description</label>
                                    <textarea class="form-control" id="ticketDescriptionInput" name="description" rows="4" placeholder="What happened, and what does done look like?"></textarea>
                                </div>
                                <div class="col-sm-6">
                                    <label class="form-label" for="ticketStartDateInput">Start date</label>
                                    <input type="date" class="form-control" id="ticketStartDateInput" name="startDate">
                                </div>
                                <div class="col-sm-6">
                                    <label class="form-label" for="ticketEndDateInput">End date</label>
                                    <input type="date" class="form-control" id="ticketEndDateInput" name="endDate">
                                </div>
                                <div class="col-12">
                                    <label class="form-label" for="ticketAssigneesSelect">Assignees</label>
                                    <select class="form-select" id="ticketAssigneesSelect" name="assigneeIds" multiple></select>
                                    <div class="form-text">Only your team members can be assigned.</div>
                                </div>
                            </div>
                        </form>
                    </div>

                    <!-- Attachments -->
                    <div class="tab-pane fade" id="ticketAttachments" role="tabpanel" aria-labelledby="ticketAttachmentsTab">
                        <div id="attachmentsUploadArea" class="wk-upload-box">
                            <div id="attachmentRows">
                                <div class="attachment-row d-flex flex-column flex-sm-row align-items-sm-center gap-2 mb-2">
                                    <input type="file" class="form-control" name="attachments">
                                    <input type="text" class="form-control" name="attachmentDescriptions" placeholder="Add note or description (optional)">
                                </div>
                            </div>
                            <div class="d-flex flex-wrap gap-2 mt-3">
                                <button type="button" class="wk-btn wk-btn-secondary" onclick="addAttachmentRow()">
                                    <i class="fas fa-plus"></i> Add another file
                                </button>
                                <button type="button" class="wk-btn wk-btn-primary" onclick="uploadTicketAttachments(editingTicketId)">
                                    <i class="fas fa-upload"></i> Upload all
                                </button>
                            </div>
                        </div>

                        <div class="wk-form-section">
                            <div class="wk-form-section-title"><i class="fas fa-paperclip" aria-hidden="true"></i> Uploaded attachments</div>
                            <div id="ticketAttachmentsList"></div>
                        </div>
                    </div>

                    <!-- Activity -->
                    <div class="tab-pane fade" id="ticketActivity" role="tabpanel" aria-labelledby="ticketActivityTab">
                        <ul id="ticketActivityList" class="wk-timeline"></ul>
                    </div>
                </div>
            </div>

            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="wk-btn wk-btn-primary" onclick="saveTicket()">Save ticket</button>
            </div>
        </div>
    </div>
</div>

<!-- Subordinate ticket detail modal -->
<div class="modal fade wk-modal" id="subTicketDetailModal" tabindex="-1" aria-labelledby="subTicketDetailTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <div class="modal-eyebrow">Team ticket</div>
                    <h5 class="modal-title" id="subTicketDetailTitle">Ticket Details</h5>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body" id="subTicketDetailBody">
                <div class="text-center py-5">
                    <div class="spinner-border spinner-border-sm" role="status"></div>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="wk-btn wk-btn-secondary" data-bs-dismiss="modal">Close</button>
                <a href="#" id="subTicketDetailLink" class="wk-btn wk-btn-primary">
                    <i class="fas fa-arrow-up-right-from-square"></i> Open full page
                </a>
            </div>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/work/work-ui.js"></script>
