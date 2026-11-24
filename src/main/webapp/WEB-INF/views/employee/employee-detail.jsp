<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>

<input type="hidden" id="employeeId" value="${sessionScope.EMP_ID}">

<div class="container-fluid px-0">
    <%-- Page Header & Actions --%>
    <div class="row mb-4 align-items-center">
        <div class="col">
            <h2 class="fw-bold text-slate-900 mb-1">Employee Profile</h2>
            <p class="text-muted small mb-0">View and manage comprehensive employee records and documentation.</p>
        </div>
        <div class="col-auto">
            <div class="btn-group gap-2">
                <button type="button" id="btnBack" class="btn btn-outline-secondary rounded-pill px-3 fw-semibold">
                    <i class="fas fa-arrow-left me-2"></i>Back
                </button>
                <sec:authorize access="hasAnyAuthority('EMPLOYEE_EDIT', 'ORG_ADMIN')">
                    <c:if test="${not empty employeeId}">
                        <a href="/org/employee/edit/${employeeId}" class="btn btn-dark rounded-pill px-3 fw-semibold">
                            <i class="fas fa-edit me-2"></i>Edit Profile
                        </a>
                    </c:if>
                </sec:authorize>
            </div>
        </div>
    </div>

    <%-- Loading State --%>
    <div id="loadingState" class="text-center py-5">
        <div class="spinner-border text-primary" role="status">
            <span class="visually-hidden">Loading...</span>
        </div>
        <p class="mt-2 text-muted fw-semibold">Loading employee details...</p>
    </div>

    <%-- Employee Details Content --%>
    <div id="employeeContent" style="display:none;">

        <%-- Profile Overview Hero Card --%>
        <div class="card border-0 shadow-sm rounded-4 mb-4 overflow-hidden">
            <div class="card-body p-4 p-lg-4">
                <div class="row align-items-center g-4">
                    <div class="col-lg-3 text-center text-lg-start">
                        <div class="d-inline-flex position-relative">
                            <img id="employeePhoto" src="${sessionScope.USER_PHOTO_URL != null ? sessionScope.USER_PHOTO_URL : '/static/images/default-avatar.png'}"
                                class="rounded-circle shadow-sm border border-3 border-white"
                                style="width: 130px; height: 130px; object-fit: cover;" alt="Employee Photo">
                            <label for="photoFile" class="position-absolute bottom-0 end-0 bg-dark text-white rounded-circle p-2 shadow-sm" style="cursor: pointer; width: 36px; height: 36px; display: flex; align-items: center; justify-content: center;" title="Change photo">
                                <i class="fas fa-camera fa-xs"></i>
                            </label>
                            <input type="file" id="photoFile" class="d-none" accept="image/jpeg,image/png">
                        </div>
                    </div>
                    <div class="col-lg-6 border-start-lg ps-lg-4">
                        <div class="d-flex align-items-center gap-3 mb-2">
                            <h3 id="employeeName" class="fw-bold text-slate-900 mb-0">--</h3>
                            <span id="statusBadge" class="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25 px-3 py-1 rounded-pill">Active</span>
                        </div>
                        <p class="text-muted small mb-2">
                            <i class="fas fa-id-badge me-2 text-primary"></i><span id="employeeCode" class="fw-semibold">--</span>
                        </p>
                        <div class="d-flex flex-wrap gap-3 text-muted small">
                            <span><i class="fas fa-envelope me-1.5 text-primary"></i> <span id="workEmail">--</span></span>
                            <span><i class="fas fa-phone me-1.5 text-primary"></i> <span id="phone">--</span></span>
                        </div>
                    </div>
                    <div class="col-lg-3 text-lg-end border-start-lg ps-lg-4">
                        <div class="p-3 bg-slate-50 rounded-3 border border-slate-100 text-start">
                            <div class="mb-2">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block">Department</span>
                                <span id="department" class="fw-bold text-slate-800">--</span>
                            </div>
                            <div class="mb-2">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block">Designation</span>
                                <span id="designation" class="fw-bold text-slate-800">--</span>
                            </div>
                            <div>
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block">Employment Type</span>
                                <span id="employmentType" class="fw-bold text-slate-800">--</span>
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </div>

        <%-- Navigation Tabs --%>
        <ul class="nav nav-pills gap-2 mb-4" id="employeeTabs" role="tablist">
            <li class="nav-item" role="presentation">
                <button class="nav-link active rounded-pill px-4 fw-semibold" id="personal-tab" data-bs-toggle="tab"
                    data-bs-target="#personal" type="button" role="tab">
                    <i class="fas fa-user me-2"></i>Personal Info
                </button>
            </li>
            <li class="nav-item" role="presentation">
                <button class="nav-link rounded-pill px-4 fw-semibold" id="address-tab" data-bs-toggle="tab" data-bs-target="#address"
                    type="button" role="tab">
                    <i class="fas fa-map-marker-alt me-2"></i>Address
                </button>
            </li>
            <li class="nav-item" role="presentation">
                <button class="nav-link rounded-pill px-4 fw-semibold" id="company-tab" data-bs-toggle="tab" data-bs-target="#company"
                    type="button" role="tab">
                    <i class="fas fa-building me-2"></i>Company Info
                </button>
            </li>
            <li class="nav-item" role="presentation">
                <button class="nav-link rounded-pill px-4 fw-semibold" id="documents-tab" data-bs-toggle="tab" data-bs-target="#documents"
                    type="button" role="tab">
                    <i class="fas fa-file-alt me-2"></i>Documents
                </button>
            </li>
            <li class="nav-item" role="presentation">
                <button class="nav-link rounded-pill px-4 fw-semibold" id="bank-tab" data-bs-toggle="tab" data-bs-target="#bank" type="button"
                    role="tab">
                    <i class="fas fa-university me-2"></i>Bank Details
                </button>
            </li>
        </ul>

        <%-- Tab Content --%>
        <div class="tab-content" id="employeeTabContent">

            <!-- Personal Info Tab -->
            <div class="tab-pane fade show active" id="personal" role="tabpanel">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-body p-4">
                        <h5 class="fw-bold text-slate-900 mb-4 pb-2 border-bottom">Personal Details & Identifiers</h5>
                        <div class="row g-4">
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">First Name</span>
                                <p id="firstName" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Last Name</span>
                                <p id="lastName" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Date of Birth</span>
                                <p id="dob" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Gender</span>
                                <p id="gender" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Personal Email</span>
                                <p id="personalEmail" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Alternate Phone</span>
                                <p id="alternatePhone" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Father's Name</span>
                                <p id="fatherName" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Nationality</span>
                                <p id="nationality" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Marital Status</span>
                                <p id="maritalStatus" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Reference Name</span>
                                <p id="referenceName" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Reference Phone</span>
                                <p id="referencePhone" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Aadhaar Number</span>
                                <p id="aadharNumber" class="fw-semibold text-slate-800 mb-0 font-monospace">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">PAN Number</span>
                                <p id="panNumber" class="fw-semibold text-slate-800 mb-0 font-monospace">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">UAN Number</span>
                                <p id="uanNumber" class="fw-semibold text-slate-800 mb-0 font-monospace">--</p>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Address Tab -->
            <div class="tab-pane fade" id="address" role="tabpanel">
                <div class="row g-4">
                    <div class="col-md-6">
                        <div class="card border-0 shadow-sm rounded-4 h-100">
                            <div class="card-header bg-white py-3 px-4 border-bottom">
                                <h6 class="fw-bold text-slate-900 mb-0"><i class="fas fa-map-marker-alt text-primary me-2"></i>Local Address</h6>
                            </div>
                            <div class="card-body p-4" id="localAddressContent">
                                <p class="text-muted">No address available</p>
                            </div>
                        </div>
                    </div>
                    <div class="col-md-6">
                        <div class="card border-0 shadow-sm rounded-4 h-100">
                            <div class="card-header bg-white py-3 px-4 border-bottom">
                                <h6 class="fw-bold text-slate-900 mb-0"><i class="fas fa-home text-primary me-2"></i>Permanent Address</h6>
                            </div>
                            <div class="card-body p-4" id="permanentAddressContent">
                                <p class="text-muted">No address available</p>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Company Info Tab -->
            <div class="tab-pane fade" id="company" role="tabpanel">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-body p-4">
                        <h5 class="fw-bold text-slate-900 mb-4 pb-2 border-bottom">Employment & Organization Details</h5>
                        <div class="row g-4">
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Employee Code</span>
                                <p id="empCode" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Date of Joining</span>
                                <p id="dateOfJoining" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Date of Exit</span>
                                <p id="dateOfExit" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Employment Type</span>
                                <p id="empType" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Status</span>
                                <p id="empStatus" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Organisation</span>
                                <p id="organisation" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Department</span>
                                <p id="dept" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Designation</span>
                                <p id="desg" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Reporting To</span>
                                <p id="reportingTo" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                            <div class="col-md-4">
                                <span class="text-uppercase fs-xxs fw-bold text-muted d-block mb-1">Shift</span>
                                <p id="shift" class="fw-semibold text-slate-800 mb-0">--</p>
                            </div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Documents Tab -->
            <div class="tab-pane fade" id="documents" role="tabpanel">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                        <h6 class="fw-bold text-slate-900 mb-0">Document Management</h6>
                        <sec:authorize access="hasAnyAuthority('EMPLOYEE_CREATE', 'ORG_ADMIN')">
                            <button class="btn btn-sm btn-dark rounded-pill px-3 fw-semibold" data-bs-toggle="modal"
                                data-bs-target="#uploadDocModal">
                                <i class="fas fa-upload me-1"></i>Upload Document
                            </button>
                        </sec:authorize>
                    </div>
                    <div class="card-body p-4">
                        <div id="documentsList">
                            <p class="text-center text-muted py-4">Loading documents...</p>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Bank Details Tab -->
            <div class="tab-pane fade" id="bank" role="tabpanel">
                <div class="card border-0 shadow-sm rounded-4">
                    <div class="card-header bg-white py-3 px-4 border-bottom d-flex justify-content-between align-items-center">
                        <h6 class="fw-bold text-slate-900 mb-0">Bank Account Details</h6>
                        <sec:authorize access="hasAnyAuthority('EMPLOYEE_CREATE', 'ORG_ADMIN')">
                            <button class="btn btn-sm btn-dark rounded-pill px-3 fw-semibold" data-bs-toggle="modal"
                                data-bs-target="#addBankModal">
                                <i class="fas fa-plus me-1"></i>Add Bank Account
                            </button>
                        </sec:authorize>
                    </div>
                    <div class="card-body p-4">
                        <div id="bankDetailsList">
                            <p class="text-center text-muted py-4">Loading bank details...</p>
                        </div>
                    </div>
                </div>
            </div>

        </div>
    </div>

    <!-- Upload Document Modal -->
    <div class="modal fade" id="uploadDocModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow rounded-4">
                <form id="uploadDocForm">
                    <div class="modal-header border-bottom">
                        <h5 class="modal-title fw-bold">Upload Document</h5>
                        <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                    </div>
                    <div class="modal-body p-4">
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">Document Type</label>
                            <select class="form-select" name="documentType" required>
                                <option value="">Select Type</option>
                                <option value="AADHAR">Aadhar Card</option>
                                <option value="PAN">PAN Card</option>
                                <option value="PASSPORT">Passport</option>
                                <option value="DRIVING_LICENSE">Driving License</option>
                                <option value="RESUME">Resume</option>
                                <option value="OFFER_LETTER">Offer Letter</option>
                                <option value="CERTIFICATE">Certificate</option>
                                <option value="OTHER">Other</option>
                            </select>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">Choose File or Provide Link</label>
                            <input type="file" class="form-control mb-2" id="docFile">
                            <input type="url" class="form-control" id="docUrl"
                                placeholder="Or paste external URL">
                        </div>
                    </div>
                    <div class="modal-footer border-top px-4 py-3">
                        <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                        <button type="submit" class="btn btn-dark rounded-pill px-4">Upload</button>
                    </div>
                </form>
            </div>
        </div>
    </div>

    <!-- Add Bank Modal -->
    <div class="modal fade" id="addBankModal" tabindex="-1">
        <div class="modal-dialog modal-dialog-centered">
            <div class="modal-content border-0 shadow rounded-4">
                <form id="addBankForm">
                    <div class="modal-header border-bottom">
                        <h5 class="modal-title fw-bold">Add Bank Account</h5>
                        <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
                    </div>
                    <div class="modal-body p-4">
                        <input type="hidden" name="employeeId" id="bankEmployeeId">
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">Bank Name</label>
                            <input type="text" class="form-control" name="bankName" required>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">Account Number</label>
                            <input type="text" class="form-control" name="accountNumber" required>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">IFSC Code</label>
                            <input type="text" class="form-control" name="ifscCode" required>
                        </div>
                        <div class="mb-3">
                            <label class="form-label small fw-bold text-muted">Branch</label>
                            <input type="text" class="form-control" name="branch">
                        </div>
                        <div class="mb-0 form-check">
                            <input type="checkbox" class="form-check-input" name="isPrimaryAccount"
                                id="isPrimary">
                            <label class="form-check-label small fw-semibold" for="isPrimary">
                                Set as Primary Account
                            </label>
                        </div>
                    </div>
                    <div class="modal-footer border-top px-4 py-3">
                        <button type="button" class="btn btn-outline-secondary rounded-pill px-4" data-bs-dismiss="modal">Cancel</button>
                        <button type="submit" class="btn btn-dark rounded-pill px-4">Save</button>
                    </div>
                </form>
            </div>
        </div>
    </div>
</div>