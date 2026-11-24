<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8"%>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<div class="container-fluid py-4 projects-page">
    <!-- Page Header -->
    <div class="d-flex flex-wrap justify-content-between align-items-end gap-3 mb-4">
        <div>
            <h2 class="fw-bold text-slate-900 mb-1">
                <i class="fas fa-project-diagram text-primary me-2"></i>Projects
            </h2>
            <p class="text-muted small mb-0">Manage and track all organization projects.</p>
        </div>
        <button type="button" class="btn btn-dark rounded-pill px-4 py-2 fw-semibold shadow-sm" onclick="openProjectModal()">
            <i class="fas fa-plus me-2"></i>New Project
        </button>
    </div>

    <!-- Filters Card -->
    <div class="card border-0 shadow-sm rounded-4 mb-4">
        <div class="card-body p-3 p-md-4">
            <div class="row g-3 align-items-center">
                <div class="col-12 col-md-5">
                    <div class="input-group">
                        <span class="input-group-text bg-slate-50 border-end-0 text-muted">
                            <i class="fa fa-search"></i>
                        </span>
                        <input type="text" class="form-control border-start-0 bg-slate-50" id="searchInput"
                               placeholder="Search projects by name...">
                    </div>
                </div>
                <div class="col-12 col-sm-6 col-md-4">
                    <select class="form-select bg-slate-50" id="statusFilter" aria-label="Filter by status">
                        <option value="">All Statuses</option>
                        <option value="PLANNING">Planning</option>
                        <option value="ACTIVE">Active</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="ON_HOLD">On Hold</option>
                        <option value="COMPLETED">Completed</option>
                        <option value="CANCELLED">Cancelled</option>
                    </select>
                </div>
                <div class="col-12 col-sm-6 col-md-3">
                    <button type="button" class="btn btn-outline-secondary rounded-pill w-100 fw-semibold" onclick="resetFilters()">
                        <i class="fas fa-redo me-1"></i> Reset Filters
                    </button>
                </div>
            </div>
        </div>
    </div>

    <!-- Projects Table Card -->
    <div class="card border-0 shadow-sm rounded-4 overflow-hidden">
        <div class="card-body p-0">
            <div class="table-responsive">
                <table class="table table-hover align-middle mb-0" id="projectsTable">
                    <thead class="bg-slate-50 border-bottom">
                        <tr class="text-muted small fw-bold text-uppercase" style="font-size: 0.72rem; letter-spacing: 0.04em;">
                            <th class="ps-4">Project Name</th>
                            <th>Type</th>
                            <th>Status</th>
                            <th>Priority</th>
                            <th>Start Date</th>
                            <th>End Date</th>
                            <th>Created By</th>
                            <th class="text-end pe-4">Actions</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr>
                            <td colspan="8" class="text-center py-5">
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

<!-- Project Modal -->
<div class="modal fade" id="projectModal" tabindex="-1" aria-labelledby="modalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content border-0 shadow-lg rounded-4">
            <div class="modal-header px-4 py-3 bg-white">
                <h5 class="modal-title fw-bold text-slate-900">
                    <i class="fas fa-project-diagram text-primary me-2"></i>
                    <span id="modalTitle">Add New Project</span>
                </h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>

            <div class="modal-body p-4 bg-slate-50">
                <form id="projectForm">
                    <div class="row g-3">
                        <!-- Project Name -->
                        <div class="col-md-6">
                            <label class="form-label">Project Name <span class="text-danger">*</span></label>
                            <input type="text" class="form-control" name="name" required>
                        </div>

                        <!-- Type -->
                        <div class="col-md-6">
                            <label class="form-label">Project Type <span class="text-danger">*</span></label>
                            <select class="form-select" name="projectType" required>
                                <option value="">Select Type</option>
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

                        <!-- Methodology -->
                        <div class="col-md-6">
                            <label class="form-label">Methodology <span class="text-danger">*</span></label>
                            <select class="form-select" name="methodology" required>
                                <option value="">Select Methodology</option>
                                <option value="AGILE">Agile</option>
                                <option value="SCRUM">Scrum</option>
                                <option value="KANBAN">Kanban</option>
                                <option value="WATERFALL">Waterfall</option>
                                <option value="LEAN">Lean</option>
                                <option value="OTHER">Other</option>
                            </select>
                        </div>

                        <!-- Priority -->
                        <div class="col-md-6">
                            <label class="form-label">Priority <span class="text-danger">*</span></label>
                            <select class="form-select" name="priority" required>
                                <option value="">Select Priority</option>
                                <option value="LOW">Low</option>
                                <option value="MEDIUM">Medium</option>
                                <option value="HIGH">High</option>
                                <option value="CRITICAL">Critical</option>
                            </select>
                        </div>

                        <!-- Status -->
                        <div class="col-md-6">
                            <label class="form-label">Status <span class="text-danger">*</span></label>
                            <select class="form-select" name="status" required>
                                <option value="PLANNING">Planning</option>
                                <option value="IN_PROGRESS">In Progress</option>
                                <option value="ON_HOLD">On Hold</option>
                                <option value="COMPLETED">Completed</option>
                                <option value="CANCELLED">Cancelled</option>
                            </select>
                        </div>

                        <!-- Start Date -->
                        <div class="col-md-6">
                            <label class="form-label">Start Date <span class="text-danger">*</span></label>
                            <input type="date" class="form-control" name="startDate" required>
                        </div>

                        <!-- End Date -->
                        <div class="col-md-6">
                            <label class="form-label">End Date</label>
                            <input type="date" class="form-control" name="endDate">
                        </div>

                        <!-- Project Manager -->
                        <div class="col-md-6">
                            <label class="form-label">Project Manager</label>
                            <select class="form-select" id="projectManagerSelect" name="projectManagerId">
                                <option value="">-- Default: You --</option>
                            </select>
                            <small class="text-muted">If left blank, you will be assigned as Project Manager.</small>
                        </div>

                        <!-- Project Team Lead -->
                        <div class="col-md-6">
                            <label class="form-label">Project Team Lead</label>
                            <select class="form-select" id="projectTeamLeadSelect" name="projectTeamLeadId">
                                <option value="">Select Team Lead</option>
                            </select>
                        </div>

                        <!-- Description -->
                        <div class="col-12">
                            <label class="form-label">Description</label>
                            <textarea class="form-control" name="description" rows="3"></textarea>
                        </div>
                    </div>
                </form>
            </div>

            <div class="modal-footer px-4 py-3 bg-white">
                <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                <button type="button" class="btn btn-dark rounded-pill px-4 fw-semibold" onclick="saveProject()">Save Project</button>
            </div>
        </div>
    </div>
</div>