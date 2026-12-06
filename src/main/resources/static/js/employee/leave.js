$(document).ready(function () {
  let leaveTypes = [];
  let allLeaves = [];

  // Initialize page
  init();

  function init() {
    loadLeaveBalances();
    loadLeaveTypes();
    loadMyLeaves();
    loadLeaveStats();
    disableButttons()
    setupEventListeners();
  }

  function disableButttons() {
    $('#applyLeaveBtn').prop('disabled', !window.APP.hasPermission('LEAVE_APPLY'));
    $('#editLeaveBtn').prop('disabled', !window.APP.hasPermission('LEAVE_EDIT'));
  }


  function setupEventListeners() {
    // Apply leave form submission
    $('#applyLeaveForm').on('submit', handleApplyLeave);

    // Edit leave form submission
    $('#editLeaveForm').on('submit', handleEditLeave);

    // Date change listeners for calculating days
    $('#startDate, #endDate, #startDayBreakdown, #endDayBreakdown').on('change', calculateLeaveDays);

    // Status filter
    $('#statusFilter').on('change', filterLeavesByStatus);

    // Leave type selection
    $('#leaveTypeSelect').on('change', showLeaveTypeInfo);

    // Set minimum date to today
    const today = new Date().toISOString().split('T')[0];
    $('#startDate, #endDate, #editStartDate, #editEndDate').attr('min', today);

    // Ledger "Used" button opens the per-type breakdown modal.
    $('#leaveLedgerBody').on('click', '.js-leave-breakdown', function () {
      openLeaveTypeBreakdown($(this).data('leave-type-id'), $(this).data('leave-type-name'));
    });
  }

  // Load leave balances
  function loadLeaveBalances() {
    $.ajax({
      url: '/api/leaves/balances',
      method: 'GET',
      success: function (response) {
        if (response.success) {
          leaveBalancesCache = response.data || [];
          displayLeaveBalances(response.data);
          renderLeaveLedger(response.data);
        }
      },
      error: function (xhr) {
        const err = xhr.responseJSON;
        showToast('error', err.message);
      }
    });
  }

  
  function displayLeaveBalances(balances) {
  const container = $('#leaveBalanceCards');
  container.empty();

  if (!balances || balances.length === 0) {
    container.append(`
      <div class="col-12">
        <div class="alert alert-info">
          No leave balances found. Please contact HR.
        </div>
      </div>
    `);
    return;
  }

  balances.forEach(balance => {
    const available = Number(balance.closingBalance ?? 0);
    const opening = Number(balance.openingBalance ?? 0);
    const accrued = Number(balance.accrued ?? 0);
    const carried = Number(balance.carriedForward ?? 0);
    const encashed = Number(balance.encashed ?? 0);
    const used = Number(balance.availed ?? 0);

    // Reconciliation check: opening + accrued + carried - encashed - used = closing
    const expected = opening + accrued + carried - encashed - used;
    const reconciles = Math.abs(expected - available) < 0.001;

    const availableClass = available < 0 ? 'text-danger' : 'text-primary';
    const reconBadge = reconciles
      ? '<span class="badge bg-success bg-opacity-10 text-success border border-success border-opacity-25" style="font-size: 0.65rem;"><i class="fa fa-check me-1"></i>Reconciled</span>'
      : `<span class="badge bg-danger bg-opacity-10 text-danger border border-danger border-opacity-25" style="font-size: 0.65rem;" title="Expected: ${expected}"><i class="fa fa-exclamation-triangle me-1"></i>Check with HR</span>`;

    const card = $(`
      <div class="col-md-4 col-lg-3 mb-4">
        <div class="card border-0 shadow-sm leave-balance-card h-100 selectable-leave-card" 
             data-leave-type-id="${balance.leaveTypeId}"  
             data-leave-type-name="${balance.leaveTypeName}"
             data-leave-balance-id="${balance.id}"
             style="cursor: pointer;">
          <div class="card-body d-flex flex-column">
            <div class="d-flex justify-content-between align-items-start mb-2">
              <h6 class="mb-0 text-dark">${balance.leaveTypeName}</h6>
              <span class="badge ${balance.isPaid ? 'bg-success bg-opacity-10 text-success border border-success border-opacity-25' : 'bg-secondary bg-opacity-10 text-secondary border border-secondary border-opacity-25'}">
                ${balance.isPaid ? 'Paid' : 'Unpaid'}
              </span>
            </div>

            <div class="mb-3">
              <small class="text-muted d-block">Available</small>
              <h2 class="mb-0 ${availableClass}" style="font-weight: 700;">${available}</h2>
            </div>

            <div class="mt-auto pt-2 border-top">
              <div class="d-flex justify-content-between small text-muted mb-1">
                <span>Opening</span>
                <span class="fw-semibold text-dark">${opening}</span>
              </div>
              ${accrued > 0 ? `<div class="d-flex justify-content-between small text-muted mb-1"><span>+ Accrued</span><span class="fw-semibold text-success">${accrued}</span></div>` : ''}
              ${carried > 0 ? `<div class="d-flex justify-content-between small text-muted mb-1"><span>+ Carried Forward</span><span class="fw-semibold text-success">${carried}</span></div>` : ''}
              ${encashed > 0 ? `<div class="d-flex justify-content-between small text-muted mb-1"><span>− Encashed</span><span class="fw-semibold text-warning">${encashed}</span></div>` : ''}
              <div class="d-flex justify-content-between small text-muted mb-1">
                <span>− Used</span>
                <span class="fw-semibold text-danger">${used}</span>
              </div>
              <div class="d-flex justify-content-between small fw-bold pt-1 border-top mt-1">
                <span>= Available</span>
                <span class="${availableClass}">${available}</span>
              </div>
              <div class="mt-2">${reconBadge}</div>
            </div>

            <div class="mt-2 text-center">
              <small class="text-primary">
                <i class="fa fa-list me-1"></i>View breakdown
              </small>
            </div>
          </div>
        </div>
      </div>
    `);

    card.find('.selectable-leave-card').on('click', function () {
      const leaveTypeId = $(this).data('leave-type-id');
      const leaveTypeName = $(this).data('leave-type-name');
      openLeaveTypeBreakdown(leaveTypeId, leaveTypeName);
    });

    container.append(card);
  });
}


/**
 * Per-type ledger: shows every leave of this type so "Used" can be audited.
 * Only APPROVE rows deduct; the footer repeats the deducted total.
 */
function openLeaveTypeBreakdown(leaveTypeId, leaveTypeName) {
  $('#breakdownLeaveTypeName').text(leaveTypeName);
  const tbody = $('#breakdownBody');
  tbody.html('<tr><td colspan="4" class="text-center py-3 text-muted">Loading...</td></tr>');
  $('#leaveBreakdownModal').modal('show');

  $.ajax({
    url: '/api/leaves/my',
    method: 'GET',
    success: function (response) {
      const leaves = (response.data || [])
        .filter(l => String(l.leaveTypeId) === String(leaveTypeId));

      if (leaves.length === 0) {
        tbody.html('<tr><td colspan="4" class="text-center py-3 text-muted">No leaves of this type yet</td></tr>');
        return;
      }

      const approvedDays = leaves
        .filter(l => l.status === 'APPROVE')
        .reduce((sum, l) => sum + Number(l.leaveDays || 0), 0);

      tbody.empty();
      leaves.forEach(l => {
        const range = l.endDate && l.endDate !== l.startDate
          ? `${formatDate(l.startDate)} – ${formatDate(l.endDate)}`
          : formatDate(l.startDate);
        tbody.append(`
          <tr>
            <td class="ps-3">${range}</td>
            <td class="text-end">${Number(l.leaveDays || 0)}</td>
            <td>${getStatusBadge(l.status)}</td>
            <td class="pe-3">${formatDate(l.appliedOn)}</td>
          </tr>
        `);
      });
      tbody.append(`
        <tr class="table-light fw-bold">
          <td class="ps-3">Approved days (deducted)</td>
          <td class="text-end">${approvedDays}</td>
          <td colspan="2"></td>
        </tr>
      `);
    },
    error: function (xhr) {
      console.error('Error loading leave breakdown:', xhr);
      tbody.html('<tr><td colspan="4" class="text-center py-3 text-danger">Could not load the breakdown</td></tr>');
    }
  });
}

function renderLeaveLedger(balances) {
  const tbody = $('#leaveLedgerBody');
  tbody.empty();

  if (!balances || balances.length === 0) {
    tbody.append(`<tr><td colspan="8" class="text-center py-3 text-muted">No balances to display</td></tr>`);
    return;
  }

  // Totals
  let totals = { opening: 0, accrued: 0, carried: 0, encashed: 0, adjusted: 0, used: 0, available: 0 };

  balances.forEach(b => {
    const opening = Number(b.openingBalance ?? 0);
    const accrued = Number(b.accrued ?? 0);
    const carried = Number(b.carriedForward ?? 0);
    const encashed = Number(b.encashed ?? 0);
    const adjusted = Number(b.adjusted ?? 0);
    const used = Number(b.availed ?? 0);
    const available = Number(b.closingBalance ?? 0);

    totals.opening += opening;
    totals.accrued += accrued;
    totals.carried += carried;
    totals.encashed += encashed;
    totals.adjusted += adjusted;
    totals.used += used;
    totals.available += available;

    tbody.append(`
      <tr>
        <td class="ps-3">
          <strong>${b.leaveTypeName}</strong>
          <span class="badge ${b.isPaid ? 'bg-success bg-opacity-10 text-success' : 'bg-secondary bg-opacity-10 text-secondary'} ms-2" style="font-size: 0.6rem;">
            ${b.isPaid ? 'Paid' : 'Unpaid'}
          </span>
        </td>
        <td class="text-end text-muted">${opening}</td>
        <td class="text-end text-success">${accrued > 0 ? '+' + accrued : '—'}</td>
        <td class="text-end text-success">${carried > 0 ? '+' + carried : '—'}</td>
        <td class="text-end text-warning">${encashed > 0 ? '−' + encashed : '—'}</td>
        <td class="text-end ${adjusted < 0 ? 'text-danger' : adjusted > 0 ? 'text-success' : 'text-muted'}">
          ${adjusted > 0 ? '+' + adjusted : adjusted < 0 ? '−' + Math.abs(adjusted) : '—'}
        </td>
        <td class="text-end text-danger">
          <button type="button" class="btn btn-link btn-sm text-danger p-0 fw-semibold js-leave-breakdown"
                  data-leave-type-id="${b.leaveTypeId}" data-leave-type-name="${b.leaveTypeName}">
            ${used} <i class="fa fa-external-link-alt ms-1" style="font-size: 0.7rem;"></i>
          </button>
        </td>
        <td class="text-end pe-3">
          <strong class="${available < 0 ? 'text-danger' : 'text-dark'}">${available}</strong>
        </td>
      </tr>
    `);
  });

  // Footer with totals
  tbody.append(`
    <tr class="table-light fw-bold">
      <td class="ps-3">Total</td>
      <td class="text-end">${totals.opening}</td>
      <td class="text-end text-success">${totals.accrued > 0 ? '+' + totals.accrued : '—'}</td>
      <td class="text-end text-success">${totals.carried > 0 ? '+' + totals.carried : '—'}</td>
      <td class="text-end text-warning">${totals.encashed > 0 ? '−' + totals.encashed : '—'}</td>
      <td class="text-end ${totals.adjusted < 0 ? 'text-danger' : totals.adjusted > 0 ? 'text-success' : ''}">
        ${totals.adjusted > 0 ? '+' + totals.adjusted : totals.adjusted < 0 ? '−' + Math.abs(totals.adjusted) : '—'}
      </td>
      <td class="text-end text-danger">${totals.used}</td>
      <td class="text-end pe-3 ${totals.available < 0 ? 'text-danger' : 'text-dark'}">${totals.available}</td>
    </tr>
  `);
}


  // Load leave types for dropdown
  function loadLeaveTypes() {
    const orgId = window.APP.ORG_ID;
    $.ajax({
      url: `/api/leave-type/org/${orgId}`,
      method: 'GET',
      success: function (response) {
        leaveTypes = response;
        populateLeaveTypeDropdown();
      },
      error: function (xhr) {
        console.error('Error loading leave types:', xhr);
        showToast("error", xhr.responseJSON.message);
      }
    });
  }

  function populateLeaveTypeDropdown() {
    const select = $('#leaveTypeSelect');
    select.empty().append('<option value="">Select Leave Type</option>');

    leaveTypes.forEach(type => {
      if (type.visibleToEmployees) {
        select.append(`<option value="${type.id}" 
          data-annual-limit="${type.annualLimit}"
          data-allow-half-day="${type.allowHalfDay}"
          data-max-consecutive="${type.maxConsecutiveDays || 'N/A'}">
          ${type.name}
        </option>`);
      }
    });
  }

  function showLeaveTypeInfo() {
    const selected = $('#leaveTypeSelect option:selected');
    const annualLimit = selected.data('annual-limit');
    const maxConsecutive = selected.data('max-consecutive');
    const allowHalfDay = selected.data('allow-half-day');

    if (selected.val()) {
      let info = `Annual Limit: ${annualLimit} days`;
      if (maxConsecutive !== 'N/A') {
        info += ` | Max Consecutive: ${maxConsecutive} days`;
      }
      if (allowHalfDay) {
        info += ` | Half day allowed`;
      }
      $('#leaveTypeInfo').text(info);
    } else {
      $('#leaveTypeInfo').text('');
    }
  }

  // Calculate leave days
  function calculateLeaveDays() {
    const startDate = $('#startDate').val();
    const endDate = $('#endDate').val();
    const startBreakdown = $('#startDayBreakdown').val();
    const endBreakdown = $('#endDayBreakdown').val();

    if (startDate && endDate) {
      const start = new Date(startDate);
      const end = new Date(endDate);

      if (end < start) {
        $('#calculatedDays').val('Invalid date range');
        return;
      }

      let days = Math.floor((end - start) / (1000 * 60 * 60 * 24)) + 1;

      // Adjust for half days
      if (startBreakdown !== 'FULL_DAY') {
        days -= 0.5;
      }
      if (endBreakdown !== 'FULL_DAY' && start.getTime() !== end.getTime()) {
        days -= 0.5;
      }

      $('#calculatedDays').val(days + (days === 1 ? ' day' : ' days'));
    }
  }

  // Load employee's leaves
  function loadMyLeaves() {
    $.ajax({
      url: '/api/leaves/my',
      method: 'GET',
      success: function (response) {
        console.log('My Leaves:', response);
        if (response.success) {
          allLeaves = response.data;
          displayLeaves(allLeaves);
        }
      },
      error: function (xhr) {
        $('#leavesTableBody').html(`
          <tr>
            <td colspan="7" class="text-center text-danger">
              Error loading leaves. Please try again.
            </td>
          </tr>
        `);
      }
    });
  }

  function displayLeaves(leaves) {
    const tbody = $('#leavesTableBody');
    tbody.empty();

    if (leaves.length === 0) {
      tbody.append(`
        <tr>
          <td colspan="7" class="text-center py-4">
            <i class="fa fa-inbox fa-3x text-muted mb-3"></i>
            <p class="text-muted">No leave applications found</p>
          </td>
        </tr>
      `);
      return;
    }

    leaves.forEach(leave => {
      const statusBadge = getStatusBadge(leave.status);
      const actions = getActionButtons(leave);

      const row = `
        <tr>
          <td>
            <strong>${leave.leaveTypeName}</strong>
          </td>
          <td>
            <small class="text-muted">
              ${formatDate(leave.startDate)} 
              ${leave.startDayBreakdown ? `(${formatDayBreakdown(leave.startDayBreakdown)})` : ''}
              <br>to<br>
              ${formatDate(leave.endDate)}
              ${leave.endDayBreakdown ? `(${formatDayBreakdown(leave.endDayBreakdown)})` : ''}
            </small>
          </td>
          <td><strong>${leave.leaveDays}</strong></td>
          <td>${formatDate(leave.appliedOn)}</td>
          <td>${statusBadge}</td>
          <td>
            ${leave.approverName || '-'}
            ${leave.approverRemarks ? `<br><small class="text-muted">${leave.approverRemarks}</small>` : ''}
          </td>
          <td>${actions}</td>
        </tr>
      `;
      tbody.append(row);
    });
  }

  function getStatusBadge(status) {
    const badges = {
      'PENDING': '<span class="badge badge-status bg-warning text-dark">Pending</span>',
      'APPROVE': '<span class="badge badge-status bg-success">Approved</span>',
      'REJECTED': '<span class="badge badge-status bg-danger">Rejected</span>',
      'CANCELED': '<span class="badge badge-status bg-secondary">Cancelled</span>'
    };
    return badges[status] || status;
  }

  function getActionButtons(leave) {
    let buttons = `
      <button class="btn btn-sm btn-outline-primary action-btn" onclick="viewLeaveDetails(${leave.id})">
        <i class="fa fa-eye"></i>
      </button>
    `;

    if (leave.status === 'PENDING' && leave.startDate >= new Date().toISOString().split('T')[0]) {
      buttons += `
        <button class="btn btn-sm btn-outline-info action-btn ms-1" onclick="editLeave(${leave.id})">
          <i class="fa fa-edit"></i>
        </button>
        <button class="btn btn-sm btn-outline-danger action-btn ms-1" onclick="cancelLeave(${leave.id})">
          <i class="fa fa-times"></i>
        </button>
      `;
    }

    return buttons;
  }

  // Apply leave
  function handleApplyLeave(e) {
    e.preventDefault();

    if (!window.APP.hasPermission('LEAVE_APPLY')) {
      showToast('error', 'You do not have permission to apply for leave');
      return;
    }
    const formData = {
      leaveTypeId: parseInt($('#leaveTypeSelect').val()),
      startDate: $('#startDate').val(),
      startDayBreakdown: $('#startDayBreakdown').val(),
      endDate: $('#endDate').val(),
      endDayBreakdown: $('#endDayBreakdown').val(),
      reason: $('textarea[name="reason"]').val()
    };

    if (new Date(formData.endDate) < new Date(formData.startDate)) {
      showToast('error', 'End date must be after start date');
      return;
    }

    $.ajax({
      url: '/api/leaves/apply',
      method: 'POST',
      contentType: 'application/json',
      data: JSON.stringify(formData),
      success: function (response) {
        if (response.success) {
          showToast('success', response.message);
          $('#applyLeaveModal').modal('hide');
          $('#applyLeaveForm')[0].reset();
          loadMyLeaves();
          loadLeaveBalances();
          loadLeaveStats();
        }
      },
      error: function (xhr) {
        const error = xhr.responseJSON?.message || 'Failed to apply leave';
        showToast('error', error);
      }
    });
  }

  // Edit leave
  window.editLeave = function (leaveId) {
    const leave = allLeaves.find(l => l.id === leaveId);
    if (!leave) return;

    $('#editLeaveId').val(leave.id);
    $('#editLeaveType').val(leave.leaveTypeName);
    $('#editStartDate').val(leave.startDate);
    $('#editStartDayBreakdown').val(leave.startDayBreakdown || 'FULL_DAY');
    $('#editEndDate').val(leave.endDate);
    $('#editEndDayBreakdown').val(leave.endDayBreakdown || 'FULL_DAY');
    $('#editReason').val(leave.reason);

    $('#editLeaveModal').modal('show');
  };

  function handleEditLeave(e) {
    e.preventDefault();

    const leaveId = $('#editLeaveId').val();
    const formData = {
      leaveTypeId: allLeaves.find(l => l.id == leaveId).leaveTypeId,
      startDate: $('#editStartDate').val(),
      startDayBreakdown: $('#editStartDayBreakdown').val(),
      endDate: $('#editEndDate').val(),
      endDayBreakdown: $('#editEndDayBreakdown').val(),
      reason: $('#editReason').val()
    };

    if (new Date(formData.endDate) < new Date(formData.startDate)) {
      showToast('error', 'End date must be after start date');
      return;
    }

    $.ajax({
      url: `/api/leaves/${leaveId}/update`,
      method: 'PATCH',
      contentType: 'application/json',
      data: JSON.stringify(formData),
      success: function (response) {
        if (response.success) {
          showToast('success', response.message);
          $('#editLeaveModal').modal('hide');
          loadMyLeaves();
        }
      },
      error: function (xhr) {
        const error = xhr.responseJSON?.message || 'Failed to update leave';
        showToast('error', error);
      }
    });
  }

  // Cancel leave
  window.cancelLeave = function (leaveId) {
    if (!confirm('Are you sure you want to cancel this leave application?')) {
      return;
    }

    $.ajax({
      url: `/api/leaves/${leaveId}/cancel`,
      method: 'DELETE',
      success: function (response) {
        if (response.success) {
          showToast('success', response.message);
          loadMyLeaves();
          loadLeaveStats();
        }
      },
      error: function (xhr) {
        const error = xhr.responseJSON?.message || 'Failed to cancel leave';
        showToast('error', error);
      }
    });
  };

  // View leave details
  window.viewLeaveDetails = function (leaveId) {
    const leave = allLeaves.find(l => l.id === leaveId);
    if (!leave) return;

    $('#viewLeaveType').text(leave.leaveTypeName);
    $('#viewStatus').html(getStatusBadge(leave.status));
    $('#viewStartDate').text(formatDate(leave.startDate) + (leave.startDayBreakdown ? ` (${formatDayBreakdown(leave.startDayBreakdown)})` : ''));
    $('#viewEndDate').text(formatDate(leave.endDate) + (leave.endDayBreakdown ? ` (${formatDayBreakdown(leave.endDayBreakdown)})` : ''));
    $('#viewLeaveDays').text(leave.leaveDays);
    $('#viewAppliedOn').text(formatDate(leave.appliedOn));
    $('#viewReason').text(leave.reason || '-');

    if (leave.approverName) {
      $('#viewApproverName').text(leave.approverName);
      $('#viewApprovedOn').text(leave.approvedOn ? formatDate(leave.approvedOn) : '-');
      $('#viewApproverRemarks').text(leave.approverRemarks || '-');
      $('#approvalSection').show();
    } else {
      $('#approvalSection').hide();
    }

    $('#viewLeaveModal').modal('show');
  };

  // Filter leaves by status
  function filterLeavesByStatus() {
    const status = $('#statusFilter').val();
    if (status === '') {
      displayLeaves(allLeaves);
    } else {
      const filtered = allLeaves.filter(l => l.status === status);
      displayLeaves(filtered);
    }
  }

  // Load leave statistics
  function loadLeaveStats() {
    $.ajax({
      url: '/api/leaves/my/stats',
      method: 'GET',
      success: function (response) {
        console.log('Leave Stats:', response);
        if (response.success) {
          const stats = response.data.statusStats;
          $('#pendingCount').text(stats.PENDING || 0);
          $('#approvedCount').text(stats.APPROVE || 0);
          $('#rejectedCount').text(stats.REJECTED || 0);
          $('#cancelledCount').text(stats.CANCELED || 0);
        }
      },
      error: function (xhr) {
        console.error('Error loading stats:', xhr);
        showToast("error", xhr.responseJSON.message);
      }
    });
  }

  // Helper functions
  function formatDate(dateString) {
    if (!dateString) return '-';
    const date = new Date(dateString);
    return date.toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric'
    });
  }

  function formatDayBreakdown(breakdown) {
    const formats = {
      'FULL_DAY': 'Full Day',
      'FIRST_HALF': 'First Half',
      'SECOND_HALF': 'Second Half'
    };
    return formats[breakdown] || breakdown;
  }
});