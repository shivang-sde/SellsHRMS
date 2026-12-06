<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
  <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

    <div class="leave-balances-management">
      <!-- Header -->
      <div class="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h2 class="mb-1">Employee Leave Balances</h2>
          <p class="text-muted mb-0">Review, correct and audit employee leave balances across the organisation</p>
        </div>
        <div class="d-flex flex-wrap gap-2">
          <button class="btn btn-primary" type="button" data-bs-toggle="modal" data-bs-target="#prepareLeaveYearModal">
            <i class="fa fa-calendar-plus me-2"></i>Prepare leave year
          </button>
          <button class="btn btn-outline-primary" type="button" data-bs-toggle="modal" data-bs-target="#adjustmentHistoryModal">
            <i class="fa fa-clock-rotate-left me-2"></i>Adjustment history
          </button>
          <button class="btn btn-success" onclick="exportToExcel()">
            <i class="fa fa-file-excel me-2"></i>Export to Excel
          </button>
        </div>
      </div>

      <!-- Filter Section -->
      <div class="card border-0 shadow-sm mb-4">
        <div class="card-body">
          <div class="row g-3">
            <div class="col-12 col-md-6 col-xl-3">
              <label class="form-label small">Search Employee</label>
              <input type="search" class="form-control" id="employeeSearch" placeholder="Name or Code...">
            </div>
            <div class="col-6 col-md-3 col-xl-2">
              <label class="form-label small">Department</label>
              <select class="form-select" id="departmentFilter">
                <option value="">All Departments</option>
              </select>
            </div>
            <div class="col-6 col-md-3 col-xl-2">
              <label class="form-label small">Leave Type</label>
              <select class="form-select" id="leaveTypeFilter">
                <option value="">All Leave Types</option>
              </select>
            </div>
            <div class="col-6 col-md-3 col-xl-2">
              <label class="form-label small">Leave Year</label>
              <select class="form-select" id="financialYearFilter">
                <option value="">All Leave Years</option>
              </select>
            </div>
            <div class="col-6 col-md-3 col-xl-3">
              <label class="form-label small">Balance</label>
              <select class="form-select" id="balanceStatusFilter">
                <option value="">All Balances</option>
                <option value="negative">Negative</option>
                <option value="zero">Zero</option>
                <option value="positive">Positive</option>
              </select>
            </div>
          </div>
        </div>
      </div>

      <!-- Summary Cards -->
      <div class="row g-3 mb-4" id="summaryCards">
        <div class="col-6 col-xl-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <small class="text-muted">Total Employees</small>
              <h3 class="mb-0 mt-1" id="totalEmployees">0</h3>
            </div>
          </div>
        </div>
        <div class="col-6 col-xl-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <small class="text-muted">Total Allocated</small>
              <h3 class="mb-0 mt-1 text-primary" id="totalAllocated">0</h3>
            </div>
          </div>
        </div>
        <div class="col-6 col-xl-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <small class="text-muted">Total Availed</small>
              <h3 class="mb-0 mt-1 text-danger" id="totalAvailed">0</h3>
            </div>
          </div>
        </div>
        <div class="col-6 col-xl-3">
          <div class="card border-0 shadow-sm h-100">
            <div class="card-body">
              <small class="text-muted">Total Balance Remaining</small>
              <h3 class="mb-0 mt-1" id="totalRemaining">0</h3>
            </div>
          </div>
        </div>
      </div>

      <!-- Leave Balances Table -->
      <div class="card border-0 shadow-sm">
        <div class="card-header bg-white border-bottom">
          <div class="d-flex justify-content-between align-items-center">
            <h5 class="mb-0">Leave Balance Details</h5>
            <span class="text-muted small" id="recordCount">0 records</span>
          </div>
        </div>
        <div class="card-body p-0">
          <div class="table-responsive">
            <table class="table table-hover mb-0 align-middle" id="balancesTable">
              <thead class="bg-light">
                <tr>
                  <th>Employee</th>
                  <th>Code</th>
                  <th>Department</th>
                  <th>Leave Type</th>
                  <th class="text-end">Opening</th>
                  <th class="text-end">Accrued</th>
                  <th class="text-end">C/F</th>
                  <th class="text-end">Encashed</th>
                  <th class="text-end">Availed</th>
                  <th class="text-end">Adjustments</th>
                  <th class="text-end">Available</th>
                  <th>Leave Year</th>
                  <th class="text-end">Actions</th>
                </tr>
              </thead>
              <tbody id="balancesTableBody">
                <tr>
                  <td colspan="13" class="text-center py-5">
                    <div class="spinner-border text-primary" role="status">
                      <span class="visually-hidden">Loading...</span>
                    </div>
                    <p class="text-muted small mt-2 mb-0">Loading leave balances...</p>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>

    <!-- Balance Details Modal -->
    <div class="modal fade" id="balanceDetailsModal" tabindex="-1">
      <div class="modal-dialog modal-lg modal-dialog-centered">
        <div class="modal-content">
          <div class="modal-header">
            <h5 class="modal-title">Leave Balance Details</h5>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="row g-3 mb-3">
              <div class="col-md-6">
                <label class="text-muted small">Employee</label>
                <p class="fw-semibold mb-0" id="detailEmployeeName"></p>
                <small class="text-muted" id="detailEmployeeMeta"></small>
              </div>
              <div class="col-md-6">
                <label class="text-muted small">Leave Type</label>
                <p class="mb-0" id="detailLeaveType"></p>
                <small class="text-muted" id="detailFY"></small>
              </div>
            </div>
            <hr>
            <div class="row g-2 g-md-3">
              <div class="col-6 col-md-3">
                <div class="text-center p-3 bg-light rounded">
                  <small class="text-muted d-block">Opening</small>
                  <h4 class="mb-0 mt-2" id="detailOpening">0</h4>
                </div>
              </div>
              <div class="col-6 col-md-3">
                <div class="text-center p-3 bg-info bg-opacity-10 rounded">
                  <small class="text-muted d-block">Accrued</small>
                  <h4 class="mb-0 mt-2 text-info" id="detailAccrued">0</h4>
                </div>
              </div>
              <div class="col-6 col-md-3">
                <div class="text-center p-3 bg-danger bg-opacity-10 rounded">
                  <small class="text-muted d-block">Availed</small>
                  <h4 class="mb-0 mt-2 text-danger" id="detailAvailed">0</h4>
                </div>
              </div>
              <div class="col-6 col-md-3">
                <div class="text-center p-3 bg-primary bg-opacity-10 rounded">
                  <small class="text-muted d-block">Adjustments</small>
                  <h4 class="mb-0 mt-2 text-primary" id="detailAdjusted">0</h4>
                </div>
              </div>
            </div>
            <div class="row g-2 g-md-3 mt-1">
              <div class="col-6 col-md-4">
                <div class="text-center p-3 bg-light rounded">
                  <small class="text-muted d-block">Carried Forward</small>
                  <h5 class="mb-0 mt-1" id="detailCarriedForward">0</h5>
                </div>
              </div>
              <div class="col-6 col-md-4">
                <div class="text-center p-3 bg-light rounded">
                  <small class="text-muted d-block">Encashed</small>
                  <h5 class="mb-0 mt-1" id="detailEncashed">0</h5>
                </div>
              </div>
              <div class="col-12 col-md-4">
                <div class="text-center p-3 bg-success bg-opacity-10 rounded">
                  <small class="text-muted d-block">Available</small>
                  <h5 class="mb-0 mt-1" id="detailBalance">0</h5>
                </div>
              </div>
            </div>
          </div>
          <div class="modal-footer justify-content-between">
            <button type="button" class="btn btn-outline-primary" id="btnDetailHistory">
              <i class="fa fa-clock-rotate-left me-2"></i>History
            </button>
            <div class="d-flex gap-2">
              <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Close</button>
              <button type="button" class="btn btn-primary" id="btnDetailAdjust">Adjust balance</button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <!-- Adjust Balance Modal -->
    <div class="modal fade" id="adjustBalanceModal" tabindex="-1">
      <div class="modal-dialog modal-lg modal-dialog-centered modal-dialog-scrollable">
        <div class="modal-content">
          <div class="modal-header">
            <div>
              <h5 class="modal-title mb-0">Adjust leave balance</h5>
              <small class="text-muted" id="adjustContext"></small>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="adjust-balance-summary mb-3">
              <div>
                <span class="text-muted small d-block">Current available</span>
                <strong id="adjustCurrentBalance">0</strong>
              </div>
              <div class="text-md-end">
                <span class="text-muted small d-block">Leave year</span>
                <strong id="adjustLeaveYear">&mdash;</strong>
              </div>
            </div>

            <form id="adjustBalanceForm" novalidate>
              <label class="form-label small fw-semibold">Operation</label>
              <div class="btn-group w-100 mb-3" role="group" aria-label="Adjustment operation">
                <input type="radio" class="btn-check" name="adjustOperation" id="opCredit" value="CREDIT" checked>
                <label class="btn btn-outline-success" for="opCredit">Credit</label>
                <input type="radio" class="btn-check" name="adjustOperation" id="opDebit" value="DEBIT">
                <label class="btn btn-outline-danger" for="opDebit">Debit</label>
                <input type="radio" class="btn-check" name="adjustOperation" id="opSet" value="SET_BALANCE">
                <label class="btn btn-outline-primary" for="opSet">Set balance</label>
              </div>

              <div class="row g-3">
                <div class="col-md-5">
                  <label class="form-label small fw-semibold" for="adjustAmount" id="adjustAmountLabel">Days to add</label>
                  <input type="number" class="form-control" id="adjustAmount" step="0.5" min="0" inputmode="decimal"
                    placeholder="0.0" autocomplete="off">
                  <div class="form-text" id="adjustAmountHelp">Positive days added to the balance.</div>
                </div>
                <div class="col-md-7">
                  <label class="form-label small fw-semibold" for="adjustReason">Reason <span
                      class="text-danger">*</span></label>
                  <textarea class="form-control" id="adjustReason" rows="2" maxlength="500"
                    placeholder="Why is this correction needed?"></textarea>
                  <div class="form-text"><span id="adjustReasonCount">0</span>/500 characters</div>
                </div>
              </div>

              <div class="adjust-preview mt-3" id="adjustPreview">
                <div class="adjust-preview-empty" id="adjustPreviewEmpty">
                  <i class="fa fa-calculator me-2"></i>Enter days to preview the projected balance.
                </div>
                <div class="adjust-preview-grid d-none" id="adjustPreviewGrid">
                  <div>
                    <span class="small text-muted d-block">Previous</span>
                    <strong id="previewPrevious">0</strong>
                  </div>
                  <div>
                    <span class="small text-muted d-block">Change</span>
                    <strong id="previewDelta">0</strong>
                  </div>
                  <div>
                    <span class="small text-muted d-block">Projected</span>
                    <strong id="previewProjected">0</strong>
                  </div>
                </div>
              </div>

              <div class="alert alert-danger d-none mt-3 mb-0" id="adjustError" role="alert"></div>
            </form>
          </div>
          <div class="modal-footer">
            <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
            <button type="button" class="btn btn-primary" id="btnApplyAdjustment" disabled>
              <span class="spinner-border spinner-border-sm me-2 d-none" id="adjustSpinner"></span>
              <span id="btnApplyAdjustmentText">Confirm adjustment</span>
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Adjustment History Modal -->
    <div class="modal fade" id="adjustmentHistoryModal" tabindex="-1">
      <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
        <div class="modal-content">
          <div class="modal-header">
            <div>
              <h5 class="modal-title mb-0">Adjustment history</h5>
              <small class="text-muted">Append-only audit trail &mdash; corrections are made with a new compensating
                adjustment</small>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="row g-2 mb-3">
              <div class="col-12 col-md-4">
                <input type="search" class="form-control form-control-sm" id="historyEmployeeSearch"
                  placeholder="Filter by employee or code">
              </div>
              <div class="col-6 col-md-4">
                <select class="form-select form-select-sm" id="historyLeaveTypeFilter">
                  <option value="">All Leave Types</option>
                </select>
              </div>
              <div class="col-6 col-md-4">
                <select class="form-select form-select-sm" id="historyYearFilter">
                  <option value="">All Leave Years</option>
                </select>
              </div>
            </div>
            <div class="table-responsive">
              <table class="table table-sm table-hover align-middle mb-0">
                <thead class="table-light">
                  <tr>
                    <th>Date</th>
                    <th>Employee</th>
                    <th>Leave Type</th>
                    <th>Year</th>
                    <th>Operation</th>
                    <th class="text-end">Change</th>
                    <th class="text-end">Previous</th>
                    <th class="text-end">New</th>
                    <th>Reason</th>
                    <th>Performed by</th>
                  </tr>
                </thead>
                <tbody id="adjustmentHistoryBody">
                  <tr>
                    <td colspan="10" class="text-center py-4">
                      <div class="spinner-border spinner-border-sm text-primary"></div>
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
          <div class="modal-footer">
            <span class="text-muted small me-auto" id="historyCount"></span>
            <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Close</button>
          </div>
        </div>
      </div>
    </div>

    <!-- Prepare Leave Year Modal -->
    <div class="modal fade" id="prepareLeaveYearModal" tabindex="-1">
      <div class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
        <div class="modal-content">
          <div class="modal-header">
            <div>
              <h5 class="modal-title mb-0">Prepare leave year</h5>
              <small class="text-muted">Creates only the missing balances. Existing rows, adjustments and
                consumption are never changed.</small>
            </div>
            <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
          </div>
          <div class="modal-body">
            <div class="row g-2 align-items-end mb-3">
              <div class="col-12 col-md-4">
                <label class="form-label small" for="prepareYear">Leave year</label>
                <select class="form-select" id="prepareYear"></select>
              </div>
              <div class="col-12 col-md-8 d-flex flex-wrap gap-2 align-items-center">
                <button class="btn btn-outline-primary" id="btnLoadPreview" type="button">
                  <i class="fa fa-eye me-2"></i>Load preview
                </button>
                <span class="text-muted small" id="prepareYearRange"></span>
              </div>
            </div>

            <div class="alert alert-danger d-none" id="prepareError" role="alert"></div>
            <div class="alert alert-success d-none" id="prepareSuccess" role="alert"></div>

            <div class="prepare-summary mb-3" id="prepareSummary">
              <div class="prepare-stat">
                <small class="text-muted d-block">Eligible rows</small>
                <strong id="prepareEligible">0</strong>
              </div>
              <div class="prepare-stat">
                <small class="text-muted d-block">Already prepared</small>
                <strong id="prepareExisting">0</strong>
              </div>
              <div class="prepare-stat">
                <small class="text-muted d-block">Employees skipped</small>
                <strong id="prepareSkippedEmployees">0</strong>
              </div>
              <div class="prepare-stat">
                <small class="text-muted d-block">Leave types skipped</small>
                <strong id="prepareSkippedTypes">0</strong>
              </div>
              <div class="prepare-stat">
                <small class="text-muted d-block">Needs configuration</small>
                <strong id="prepareNeedsConfig">0</strong>
              </div>
              <div class="prepare-stat">
                <small class="text-muted d-block">Total carry-forward</small>
                <strong id="prepareCarryForward">0</strong>
              </div>
            </div>

            <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-2">
              <select class="form-select form-select-sm w-auto" id="prepareStatusFilter">
                <option value="">All rows</option>
                <option value="READY">Ready to create</option>
                <option value="ALREADY_INITIALIZED">Already prepared</option>
                <option value="SKIPPED">Skipped</option>
                <option value="NEEDS_CONFIGURATION">Needs configuration</option>
              </select>
              <span class="text-muted small" id="prepareRowCount"></span>
            </div>

            <div class="table-responsive prepare-table-wrap">
              <table class="table table-sm table-hover align-middle mb-0" id="prepareTable">
                <thead class="table-light">
                  <tr>
                    <th>Employee</th>
                    <th>Employment</th>
                    <th>Leave type</th>
                    <th class="text-end">Entitlement</th>
                    <th class="text-end">Prev. closing</th>
                    <th>C/F allowed</th>
                    <th class="text-end">C/F limit</th>
                    <th class="text-end">C/F amount</th>
                    <th>Carry-forward note</th>
                    <th class="text-end">Opening</th>
                    <th class="text-end">Accrual / year</th>
                    <th class="text-end">Projected</th>
                    <th>Status</th>
                  </tr>
                </thead>
                <tbody id="prepareTableBody">
                  <tr>
                    <td colspan="13" class="text-center py-4 text-muted">Select a leave year and load the preview.</td>
                  </tr>
                </tbody>
              </table>
            </div>

            <div class="prepare-extra d-none" id="prepareSkippedWrap">
              <h6 class="text-muted small text-uppercase mt-4 mb-2">Employees skipped</h6>
              <div class="table-responsive prepare-skipped-wrap">
                <table class="table table-sm mb-0">
                  <thead class="table-light">
                    <tr>
                      <th>Employee</th>
                      <th>Code</th>
                      <th>Employment</th>
                      <th>Reason</th>
                    </tr>
                  </thead>
                  <tbody id="prepareSkippedBody"></tbody>
                </table>
              </div>
            </div>

            <div class="d-none" id="prepareWarningsWrap">
              <h6 class="text-muted small text-uppercase mt-4 mb-2">Leave type warnings</h6>
              <ul class="list-unstyled small mb-0" id="prepareWarnings"></ul>
            </div>
          </div>
          <div class="modal-footer justify-content-between">
            <span class="text-muted small" id="prepareFooterNote">&nbsp;</span>
            <div class="d-flex gap-2">
              <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Close</button>
              <button type="button" class="btn btn-primary" id="btnConfirmPrepare" disabled>
                <span class="spinner-border spinner-border-sm me-2 d-none" id="prepareSpinner"></span>
                <span id="btnConfirmPrepareText">Confirm preparation</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>

    <style>
      .table thead th {
        font-weight: 600;
        text-transform: uppercase;
        font-size: 11px;
        color: #6c757d;
        white-space: nowrap;
      }

      #balancesTable tbody tr[data-id] {
        cursor: pointer;
      }

      #balancesTable tbody tr[data-id]:hover {
        background-color: rgba(0, 123, 255, 0.05);
      }

      .balance-positive {
        color: #198754;
        font-weight: 600;
      }

      .balance-low {
        color: #b58105;
        font-weight: 600;
      }

      .balance-zero {
        color: #6c757d;
        font-weight: 600;
      }

      .balance-negative {
        color: #dc3545;
        font-weight: 600;
      }

      .adjustment-chip {
        display: inline-flex;
        align-items: center;
        gap: 0.25rem;
        font-weight: 600;
        font-size: 0.78rem;
        padding: 0.15rem 0.5rem;
        border-radius: 999px;
        background: #eef2ff;
        color: #3730a3;
        white-space: nowrap;
      }

      .adjust-balance-summary {
        display: flex;
        justify-content: space-between;
        gap: 1rem;
        padding: 0.9rem 1rem;
        border-radius: 0.75rem;
        background: linear-gradient(135deg, #f0f7ff, #f8fafc);
        border: 1px solid #e2e8f0;
      }

      .adjust-balance-summary strong {
        font-size: 1.35rem;
      }

      .adjust-preview {
        border: 1px dashed #cbd5e1;
        border-radius: 0.75rem;
        padding: 0.9rem 1rem;
        background: #fbfdff;
      }

      .adjust-preview-empty {
        color: #64748b;
        font-size: 0.875rem;
      }

      .adjust-preview-grid {
        display: grid;
        grid-template-columns: repeat(3, minmax(0, 1fr));
        gap: 0.75rem;
      }

      .adjust-preview-grid strong {
        font-size: 1.1rem;
      }

      .adjust-preview-grid .delta-credit {
        color: #198754;
      }

      .adjust-preview-grid .delta-debit {
        color: #dc3545;
      }

      .history-op {
        font-size: 0.72rem;
        letter-spacing: 0.04em;
        font-weight: 700;
        padding: 0.2rem 0.5rem;
        border-radius: 999px;
      }

      .history-op-credit {
        background: #d1fae5;
        color: #065f46;
      }

      .history-op-debit {
        background: #fee2e2;
        color: #991b1b;
      }

      .history-op-set {
        background: #dbeafe;
        color: #1e40af;
      }

      .prepare-summary {
        display: grid;
        grid-template-columns: repeat(6, minmax(0, 1fr));
        gap: 0.65rem;
      }

      .prepare-stat {
        background: linear-gradient(135deg, #f0f7ff, #f8fafc);
        border: 1px solid #e2e8f0;
        border-radius: 0.65rem;
        padding: 0.6rem 0.75rem;
      }

      .prepare-stat strong {
        font-size: 1.25rem;
        line-height: 1.1;
      }

      .prepare-table-wrap {
        max-height: 46vh;
        overflow: auto;
        border: 1px solid #e9edf3;
        border-radius: 0.6rem;
      }

      .prepare-table-wrap thead th {
        position: sticky;
        top: 0;
        z-index: 2;
        background: #f8f9fa;
      }

      .prepare-skipped-wrap {
        max-height: 22vh;
        overflow: auto;
        border: 1px solid #e9edf3;
        border-radius: 0.6rem;
      }

      .prepare-status {
        font-size: 0.68rem;
        font-weight: 700;
        letter-spacing: 0.03em;
        text-transform: uppercase;
        padding: 0.18rem 0.45rem;
        border-radius: 999px;
        white-space: nowrap;
      }

      .prepare-status-ready {
        background: #d1fae5;
        color: #065f46;
      }

      .prepare-status-existing {
        background: #e2e8f0;
        color: #334155;
      }

      .prepare-status-skipped {
        background: #fef3c7;
        color: #92400e;
      }

      .prepare-status-config {
        background: #fee2e2;
        color: #991b1b;
      }

      @media (max-width: 1199.98px) {
        .prepare-summary {
          grid-template-columns: repeat(3, minmax(0, 1fr));
        }
      }

      @media (max-width: 575.98px) {
        .adjust-preview-grid {
          grid-template-columns: repeat(2, minmax(0, 1fr));
        }

        .adjust-balance-summary {
          flex-direction: column;
        }

        .prepare-summary {
          grid-template-columns: repeat(2, minmax(0, 1fr));
        }
      }
    </style>
