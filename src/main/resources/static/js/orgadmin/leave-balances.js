$(document).ready(function () {
  let allBalances = [];
  let filteredBalances = [];
  let historyRows = [];
  let historyLoaded = false;
  let pendingHistoryPreset = null;
  let activeBalance = null;
  let lastPreview = null;
  let previewRequestId = 0;
  let previewTimer = null;
  let applying = false;
  let prepareYears = [];
  let preparePlan = null;
  let preparing = false;
  const orgId = window.APP.ORG_ID;

  init();

  function init() {
    loadLeaveBalances();
    loadFilters();
    setupEventListeners();
    setupPrepareYear();
  }

  function setupEventListeners() {
    $('#employeeSearch').on('keyup', applyFilters);
    $('#departmentFilter').on('change', applyFilters);
    $('#leaveTypeFilter').on('change', applyFilters);
    $('#financialYearFilter').on('change', applyFilters);
    $('#balanceStatusFilter').on('change', applyFilters);

    // Row click opens the balance detail; action buttons handle their own clicks.
    $('#balancesTableBody').on('click', 'tr[data-id]', function (event) {
      if ($(event.target).closest('button, a, input, select').length) {
        return;
      }
      showBalanceDetails($(this).data('id'));
    });

    $('#balancesTableBody').on('click', '.js-adjust', function (event) {
      event.stopPropagation();
      openAdjustModal($(this).data('id'));
    });

    $('#balancesTableBody').on('click', '.js-history', function (event) {
      event.stopPropagation();
      const balance = findBalance($(this).data('id'));
      openHistory(balance ? {
        employeeName: balance.employeeName,
        leaveTypeName: balance.leaveTypeName,
        leaveYear: balance.leaveYear
      } : null);
    });

    $('#btnDetailAdjust').on('click', function () {
      if (!activeBalance) return;
      $('#balanceDetailsModal').modal('hide');
      openAdjustModal(activeBalance.id);
    });

    $('#btnDetailHistory').on('click', function () {
      if (!activeBalance) return;
      $('#balanceDetailsModal').modal('hide');
      openHistory({
        employeeName: activeBalance.employeeName,
        leaveTypeName: activeBalance.leaveTypeName,
        leaveYear: activeBalance.leaveYear
      });
    });

    // --- Adjust modal ---
    $('input[name="adjustOperation"]').on('change', function () {
      updateAmountField();
      schedulePreview();
      updateConfirmState();
    });

    $('#adjustAmount').on('input', function () {
      schedulePreview();
      updateConfirmState();
    });

    $('#adjustReason').on('input', function () {
      $('#adjustReasonCount').text(($(this).val() || '').length);
      updateConfirmState();
    });

    $('#btnApplyAdjustment').on('click', applyAdjustment);

    $('#adjustBalanceModal').on('hidden.bs.modal', resetAdjustModal);

    // --- History modal ---
    $('#adjustmentHistoryModal').on('show.bs.modal', function () {
      if (!historyLoaded) {
        loadHistory(applyPendingHistoryPreset);
      } else {
        applyPendingHistoryPreset();
      }
    });

    $('#historyEmployeeSearch').on('keyup', renderHistory);
    $('#historyLeaveTypeFilter').on('change', renderHistory);
    $('#historyYearFilter').on('change', renderHistory);
  }

  // -------------------------------------------------------------------------
  // Balances
  // -------------------------------------------------------------------------

  function loadLeaveBalances() {
    $.ajax({
      url: `/api/leaves/org/${orgId}/balances`,
      method: 'GET',
      success: function (response) {
        if (response.success) {
          allBalances = response.data || [];
          filteredBalances = allBalances;
          displayBalances(filteredBalances);
          updateSummary(filteredBalances);
          populateDepartmentFilter();
          populateLeaveYearFilter();
        }
      },
      error: function () {
        $('#balancesTableBody').html(`
          <tr>
            <td colspan="13" class="text-center text-danger py-4">
              Error loading leave balances. Please try again.
            </td>
          </tr>
        `);
      }
    });
  }

  function displayBalances(balances) {
    const tbody = $('#balancesTableBody');
    tbody.empty();

    if (balances.length === 0) {
      tbody.append(`
        <tr>
          <td colspan="13" class="text-center py-5">
            <i class="fa fa-inbox fa-3x text-muted mb-3"></i>
            <p class="text-muted mb-0">No leave balance records match these filters</p>
          </td>
        </tr>
      `);
      $('#recordCount').text('0 records');
      return;
    }

    balances.forEach(balance => {
      const available = Number(balance.closingBalance || 0);
      const adjusted = Number(balance.adjusted || 0);
      const adjustedCell = adjusted === 0
        ? '<span class="text-muted">&mdash;</span>'
        : `<span class="adjustment-chip">${adjusted > 0 ? '+' : '&minus;'}${fmt(Math.abs(adjusted))}</span>`;

      const row = `
        <tr data-id="${balance.id}"
            data-employee="${escapeAttr((balance.employeeName || '').toLowerCase())}"
            data-code="${escapeAttr((balance.employeeCode || '').toLowerCase())}"
            data-department="${escapeAttr((balance.departmentName || '').toLowerCase())}"
            data-leavetype="${escapeAttr((balance.leaveTypeName || '').toLowerCase())}">
          <td>
            <strong>${escapeHtml(balance.employeeName || 'N/A')}</strong>
            ${balance.designationName && balance.designationName !== '-'
              ? `<div class="text-muted" style="font-size: 0.72rem;">${escapeHtml(balance.designationName)}</div>` : ''}
          </td>
          <td>${escapeHtml(balance.employeeCode || 'N/A')}</td>
          <td>${escapeHtml(balance.departmentName || '-')}</td>
          <td>
            ${escapeHtml(balance.leaveTypeName || 'N/A')}
            <span class="badge ${balance.isPaid ? 'bg-success' : 'bg-secondary'} bg-opacity-75 ms-1" style="font-size: 0.62rem;">
              ${balance.isPaid ? 'Paid' : 'Unpaid'}
            </span>
          </td>
          <td class="text-end">${fmt(balance.openingBalance)}</td>
          <td class="text-end">${fmt(balance.accrued)}</td>
          <td class="text-end">${fmt(balance.carriedForward)}</td>
          <td class="text-end">${fmt(balance.encashed)}</td>
          <td class="text-end text-danger">${fmt(balance.availed)}</td>
          <td class="text-end">${adjustedCell}</td>
          <td class="text-end ${balanceClass(available)}">${fmt(available)}</td>
          <td><small>${escapeHtml(balance.leaveYear || '')}</small></td>
          <td class="text-end text-nowrap">
            <button type="button" class="btn btn-sm btn-outline-primary js-adjust" data-id="${balance.id}">
              <i class="fa fa-pen me-1"></i>Adjust
            </button>
            <button type="button" class="btn btn-sm btn-outline-secondary js-history" data-id="${balance.id}"
              title="Adjustment history" aria-label="Adjustment history">
              <i class="fa fa-clock-rotate-left"></i>
            </button>
          </td>
        </tr>
      `;
      tbody.append(row);
    });

    $('#recordCount').text(`${balances.length} record${balances.length === 1 ? '' : 's'}`);
  }

  function updateSummary(balances) {
    const uniqueEmployees = new Set(balances.map(b => b.employeeId).filter(Boolean)).size;
    const totalAllocated = balances.reduce((sum, b) =>
      sum + Number(b.openingBalance || 0) + Number(b.accrued || 0)
      + Number(b.carriedForward || 0) + Number(b.adjusted || 0), 0);
    const totalAvailed = balances.reduce((sum, b) => sum + Number(b.availed || 0), 0);
    const totalRemaining = balances.reduce((sum, b) => sum + Number(b.closingBalance || 0), 0);

    $('#totalEmployees').text(uniqueEmployees);
    $('#totalAllocated').text(fmt(totalAllocated));
    $('#totalAvailed').text(fmt(totalAvailed));
    $('#totalRemaining')
      .text(fmt(totalRemaining))
      .toggleClass('text-danger', totalRemaining < 0)
      .toggleClass('text-success', totalRemaining >= 0);
  }

  function loadFilters() {
    $.ajax({
      url: `/api/leave-type/org/${orgId}`,
      method: 'GET',
      success: function (response) {
        const select = $('#leaveTypeFilter');
        select.empty();
        select.append('<option value="">All Leave Types</option>');
        (response || []).forEach(type => {
          if (type && type.name) {
            select.append(`<option value="${escapeAttr(type.name)}">${escapeHtml(type.name)}</option>`);
          }
        });
      }
    });
  }

  function populateDepartmentFilter() {
    const selected = $('#departmentFilter').val();
    const departments = [...new Set(allBalances.map(b => b.departmentName).filter(d => d && d !== '-'))].sort();
    const select = $('#departmentFilter');
    select.empty();
    select.append('<option value="">All Departments</option>');
    departments.forEach(dept => {
      select.append(`<option value="${escapeAttr(dept)}">${escapeHtml(dept)}</option>`);
    });
    select.val(selected || '');
  }

  function populateLeaveYearFilter() {
    const selected = $('#financialYearFilter').val();

    let years = [...new Set(allBalances.map(b => b.leaveYear).filter(Boolean))];

    // Add next financial year based on the latest year
    if (years.length) {
        const latestYear = years.sort().slice(-1)[0]; // e.g. "2026-27"

        const [start, end] = latestYear.split('-');
        const nextStart = parseInt(start, 10) + 1;
        const nextEnd = (parseInt(end, 10) + 1).toString().padStart(2, '0');

        const nextYear = `${nextStart}-${nextEnd}`; // "2027-28"

        if (!years.includes(nextYear)) {
            years.push(nextYear);
        }
    }

    years.sort((a, b) => b.localeCompare(a));

    const select = $('#financialYearFilter');
    select.empty();
    select.append('<option value="">All Leave Years</option>');

    years.forEach(year => {
        select.append(
            `<option value="${escapeAttr(year)}">${escapeHtml(year)}</option>`
        );
    });

    select.val(selected || '');
}

  function applyFilters() {
    const searchTerm = ($('#employeeSearch').val() || '').toLowerCase().trim();
    const department = ($('#departmentFilter').val() || '').toLowerCase().trim();
    const leaveType = ($('#leaveTypeFilter').val() || '').toLowerCase().trim();
    const leaveYear = ($('#financialYearFilter').val() || '').toLowerCase().trim();
    const balanceStatus = $('#balanceStatusFilter').val() || '';

    filteredBalances = allBalances.filter(balance => {
      const empName = (balance.employeeName || '').toLowerCase();
      const empCode = (balance.employeeCode || '').toLowerCase();
      const deptName = (balance.departmentName || '').toLowerCase();
      const typeName = (balance.leaveTypeName || '').toLowerCase();
      const year = (balance.leaveYear || '').toLowerCase();
      const available = Number(balance.closingBalance || 0);

      const matchesSearch = searchTerm === '' || empName.includes(searchTerm) || empCode.includes(searchTerm);
      const matchesDepartment = department === '' || deptName === department;
      const matchesLeaveType = leaveType === '' || typeName === leaveType;
      const matchesLeaveYear = leaveYear === '' || year === leaveYear;
      const matchesStatus =
        balanceStatus === '' ||
        (balanceStatus === 'negative' && available < 0) ||
        (balanceStatus === 'zero' && available === 0) ||
        (balanceStatus === 'positive' && available > 0);

      return matchesSearch && matchesDepartment && matchesLeaveType && matchesLeaveYear && matchesStatus;
    });

    displayBalances(filteredBalances);
    updateSummary(filteredBalances);
  }

  function findBalance(balanceId) {
    return allBalances.find(b => String(b.id) === String(balanceId));
  }

  // -------------------------------------------------------------------------
  // Details
  // -------------------------------------------------------------------------

  function showBalanceDetails(balanceId) {
    const balance = findBalance(balanceId);
    if (!balance) return;
    activeBalance = balance;

    $('#detailEmployeeName').text(balance.employeeName || 'N/A');
    const meta = [balance.employeeCode, balance.departmentName, balance.designationName]
      .filter(value => value && value !== '-')
      .join(' · ');
    $('#detailEmployeeMeta').text(meta);
    $('#detailLeaveType').html(`
      ${escapeHtml(balance.leaveTypeName || 'N/A')}
      <span class="badge ${balance.isPaid ? 'bg-success' : 'bg-secondary'} ms-2">
        ${balance.isPaid ? 'Paid' : 'Unpaid'}
      </span>
    `);
    $('#detailFY').text(balance.leaveYear || 'N/A');
    $('#detailOpening').text(fmt(balance.openingBalance));
    $('#detailAccrued').text(fmt(balance.accrued));
    $('#detailAvailed').text(fmt(balance.availed));
    $('#detailAdjusted').text(signed(balance.adjusted));
    $('#detailCarriedForward').text(fmt(balance.carriedForward));
    $('#detailEncashed').text(fmt(balance.encashed));
    $('#detailBalance').text(fmt(balance.closingBalance)).removeClass('text-danger text-success text-dark');
    if (Number(balance.closingBalance || 0) < 0) {
      $('#detailBalance').addClass('text-danger');
    }

    $('#balanceDetailsModal').modal('show');
  }

  // -------------------------------------------------------------------------
  // Adjustment
  // -------------------------------------------------------------------------

  function openAdjustModal(balanceId) {
    const balance = findBalance(balanceId);
    if (!balance) return;

    resetAdjustModal();
    activeBalance = balance;
    $('#adjustContext').text(`${balance.employeeName || 'Employee'} · ${balance.leaveTypeName || 'Leave'}`);
    $('#adjustCurrentBalance').text(fmt(balance.closingBalance));
    $('#adjustLeaveYear').text(balance.leaveYear || '—');
    $('#adjustBalanceModal').modal('show');
  }

  function resetAdjustModal() {
    activeBalance = activeBalance || null;
    lastPreview = null;
    previewRequestId++;
    clearTimeout(previewTimer);
    $('#opCredit').prop('checked', true);
    $('#adjustAmount').val('');
    $('#adjustReason').val('');
    $('#adjustReasonCount').text('0');
    $('#adjustError').addClass('d-none').text('');
    $('#adjustPreviewEmpty').removeClass('d-none');
    $('#adjustPreviewGrid').addClass('d-none');
    $('#adjustPreviewGrid strong').removeClass('delta-credit delta-debit');
    $('#btnApplyAdjustment').prop('disabled', true);
    updateAmountField();
  }

  function currentOperation() {
    return $('input[name="adjustOperation"]:checked').val() || 'CREDIT';
  }

  function updateAmountField() {
    const operation = currentOperation();
    if (operation === 'CREDIT') {
      $('#adjustAmountLabel').text('Days to add');
      $('#adjustAmountHelp').text('Positive days added to the available balance.');
      $('#adjustAmount').attr('min', '0.5');
    } else if (operation === 'DEBIT') {
      $('#adjustAmountLabel').text('Days to deduct');
      $('#adjustAmountHelp').text('Days removed from the available balance. Negative balances are allowed.');
      $('#adjustAmount').attr('min', '0.5');
    } else {
      $('#adjustAmountLabel').text('Target balance');
      $('#adjustAmountHelp').text('The balance will be set to exactly this value; zero or negative targets are allowed.');
      $('#adjustAmount').removeAttr('min');
    }
  }

  function schedulePreview() {
    clearTimeout(previewTimer);
    previewTimer = setTimeout(requestPreview, 250);
  }

  function requestPreview() {
    if (!activeBalance) return;

    const operation = currentOperation();
    const rawAmount = $('#adjustAmount').val();
    const amount = parseFloat(rawAmount);
    if (rawAmount === '' || !isFinite(amount) || (operation !== 'SET_BALANCE' && amount <= 0)) {
      lastPreview = null;
      $('#adjustPreviewEmpty').removeClass('d-none');
      $('#adjustPreviewGrid').addClass('d-none');
      $('#adjustError').addClass('d-none').text('');
      updateConfirmState();
      return;
    }

    const requestId = ++previewRequestId;
    $.ajax({
      url: `/api/admin/leave/balances/${activeBalance.id}/adjustments/preview`,
      method: 'POST',
      contentType: 'application/json',
      data: JSON.stringify({ operation: operation, amount: amount })
    }).done(function (response) {
      if (requestId !== previewRequestId || !response.success) return;
      lastPreview = response.data;
      renderPreview(response.data);
      $('#adjustError').addClass('d-none').text('');
      updateConfirmState();
    }).fail(function (xhr) {
      if (requestId !== previewRequestId) return;
      lastPreview = null;
      $('#adjustPreviewEmpty').removeClass('d-none');
      $('#adjustPreviewGrid').addClass('d-none');
      showAdjustError(apiError(xhr));
      updateConfirmState();
    });
  }

  function renderPreview(preview) {
    const delta = Number(preview.effectiveDelta || 0);
    $('#previewPrevious').text(fmt(preview.currentClosingBalance));
    $('#previewDelta')
      .text(`${delta > 0 ? '+' : delta < 0 ? '−' : ''}${fmt(Math.abs(delta))}`)
      .toggleClass('delta-credit', delta > 0)
      .toggleClass('delta-debit', delta < 0);
    $('#previewProjected').text(fmt(preview.projectedClosingBalance));
    $('#adjustPreviewEmpty').addClass('d-none');
    $('#adjustPreviewGrid').removeClass('d-none');
  }

  function updateConfirmState() {
    const hasReason = ($('#adjustReason').val() || '').trim().length > 0;
    const ready = !!lastPreview && hasReason && !applying;
    $('#btnApplyAdjustment').prop('disabled', !ready);
  }

  function applyAdjustment() {
    if (!activeBalance || !lastPreview || applying) return;

    const reason = ($('#adjustReason').val() || '').trim();
    if (!reason) {
      showAdjustError('A reason is required for every leave balance adjustment.');
      return;
    }

    applying = true;
    $('#btnApplyAdjustment').prop('disabled', true);
    $('#adjustSpinner').removeClass('d-none');
    $('#btnApplyAdjustmentText').text('Applying...');
    $('#adjustError').addClass('d-none').text('');

    $.ajax({
      url: `/api/admin/leave/balances/${activeBalance.id}/adjustments`,
      method: 'POST',
      contentType: 'application/json',
      data: JSON.stringify({
        operation: lastPreview.operation,
        amount: lastPreview.requestedAmount,
        reason: reason,
        expectedClosingBalance: lastPreview.currentClosingBalance
      })
    }).done(function (response) {
      if (response.success) {
        const result = response.data || {};
        const balance = result.balance || {};
        showToast('success', `Balance adjusted. Available is now ${fmt(balance.closingBalance)} days.`);
        historyLoaded = false;
        $('#adjustBalanceModal').modal('hide');
        loadLeaveBalances();
        if ($('#adjustmentHistoryModal').hasClass('show')) {
          loadHistory();
        }
      }
    }).fail(function (xhr) {
      showAdjustError(apiError(xhr));
      // A stale preview or a changed balance invalidates the projection.
      lastPreview = null;
      $('#adjustPreviewGrid').addClass('d-none');
      $('#adjustPreviewEmpty').removeClass('d-none');
    }).always(function () {
      applying = false;
      $('#adjustSpinner').addClass('d-none');
      $('#btnApplyAdjustmentText').text('Confirm adjustment');
      updateConfirmState();
    });
  }

  function showAdjustError(message) {
    $('#adjustError').removeClass('d-none').text(message);
  }

  // -------------------------------------------------------------------------
  // Adjustment history
  // -------------------------------------------------------------------------

  function openHistory(preset) {
    $('#historyEmployeeSearch').val('');
    $('#historyLeaveTypeFilter').val('');
    $('#historyYearFilter').val('');
    pendingHistoryPreset = preset || null;
    $('#adjustmentHistoryModal').modal('show');
  }

  function applyPendingHistoryPreset() {
    if (!pendingHistoryPreset) return;
    $('#historyEmployeeSearch').val(pendingHistoryPreset.employeeName || '');
    $('#historyLeaveTypeFilter').val(pendingHistoryPreset.leaveTypeName || '');
    $('#historyYearFilter').val(pendingHistoryPreset.leaveYear || '');
    pendingHistoryPreset = null;
    renderHistory();
  }

  function loadHistory(callback) {
    $('#adjustmentHistoryBody').html(`
      <tr>
        <td colspan="10" class="text-center py-4">
          <div class="spinner-border spinner-border-sm text-primary"></div>
        </td>
      </tr>
    `);

    $.ajax({
      url: '/api/admin/leave/balances/adjustments',
      method: 'GET'
    }).done(function (response) {
      historyRows = (response && response.data) || [];
      historyLoaded = true;
      populateHistoryFilters();
      renderHistory();
      if (typeof callback === 'function') callback();
    }).fail(function (xhr) {
      $('#adjustmentHistoryBody').html(`
        <tr><td colspan="10" class="text-center text-danger py-4">${escapeHtml(apiError(xhr))}</td></tr>
      `);
    });
  }

  function populateHistoryFilters() {
    const typeSelect = $('#historyLeaveTypeFilter');
    const currentType = typeSelect.val();
    const types = [...new Set(historyRows.map(row => row.leaveTypeName).filter(Boolean))].sort();
    typeSelect.empty().append('<option value="">All Leave Types</option>');
    types.forEach(name => typeSelect.append(`<option value="${escapeAttr(name)}">${escapeHtml(name)}</option>`));
    typeSelect.val(currentType || '');

    const yearSelect = $('#historyYearFilter');
    const currentYear = yearSelect.val();
    const years = [...new Set(historyRows.map(row => row.leaveYear).filter(Boolean))].sort((a, b) => b.localeCompare(a));
    yearSelect.empty().append('<option value="">All Leave Years</option>');
    years.forEach(year => yearSelect.append(`<option value="${escapeAttr(year)}">${escapeHtml(year)}</option>`));
    yearSelect.val(currentYear || '');
  }

  function renderHistory() {
    const search = ($('#historyEmployeeSearch').val() || '').toLowerCase().trim();
    const leaveType = $('#historyLeaveTypeFilter').val() || '';
    const year = $('#historyYearFilter').val() || '';

    const rows = historyRows.filter(row => {
      const matchesSearch = search === '' ||
        (row.employeeName || '').toLowerCase().includes(search) ||
        (row.employeeCode || '').toLowerCase().includes(search);
      const matchesType = leaveType === '' || row.leaveTypeName === leaveType;
      const matchesYear = year === '' || row.leaveYear === year;
      return matchesSearch && matchesType && matchesYear;
    });

    const tbody = $('#adjustmentHistoryBody');
    tbody.empty();

    if (rows.length === 0) {
      tbody.append(`
        <tr>
          <td colspan="10" class="text-center py-5">
            <i class="fa fa-clock-rotate-left fa-2x text-muted mb-2"></i>
            <p class="text-muted mb-0">No adjustments recorded for these filters</p>
          </td>
        </tr>
      `);
      $('#historyCount').text('0 adjustments');
      return;
    }

    rows.forEach(row => {
      const delta = Number(row.effectiveDelta || 0);
      const operationClass = row.operation === 'CREDIT' ? 'credit' : row.operation === 'DEBIT' ? 'debit' : 'set';
      const operationLabel = row.operation === 'SET_BALANCE' ? 'SET BALANCE' : row.operation;
      tbody.append(`
        <tr>
          <td class="text-nowrap"><small>${formatDateTime(row.performedAt)}</small></td>
          <td>
            <strong>${escapeHtml(row.employeeName || 'N/A')}</strong>
            ${row.employeeCode ? `<div class="text-muted" style="font-size: 0.72rem;">${escapeHtml(row.employeeCode)}</div>` : ''}
          </td>
          <td>${escapeHtml(row.leaveTypeName || 'N/A')}</td>
          <td><small>${escapeHtml(row.leaveYear || '')}</small></td>
          <td><span class="history-op history-op-${operationClass}">${operationLabel}</span></td>
          <td class="text-end fw-semibold ${delta >= 0 ? 'text-success' : 'text-danger'}">
            ${delta > 0 ? '+' : delta < 0 ? '−' : ''}${fmt(Math.abs(delta))}
          </td>
          <td class="text-end">${fmt(row.previousClosingBalance)}</td>
          <td class="text-end">${fmt(row.newClosingBalance)}</td>
          <td><small>${escapeHtml(row.reason || '')}</small></td>
          <td><small>${escapeHtml(row.performedByName || 'Organisation admin')}</small></td>
        </tr>
      `);
    });

    $('#historyCount').text(`${rows.length} adjustment${rows.length === 1 ? '' : 's'}`);
  }

  // -------------------------------------------------------------------------
  // Prepare leave year
  // -------------------------------------------------------------------------

  function setupPrepareYear() {
    $('#prepareLeaveYearModal').on('shown.bs.modal', function () {
      resetPrepareMessages();
      if (prepareYears.length === 0) {
        loadPrepareYears();
      } else {
        renderPrepareYearOptions();
      }
    });

    $('#prepareYear').on('change', function () {
      updatePrepareYearRange();
      resetPrepareMessages();
      loadPreparePreview();
    });

    $('#btnLoadPreview').on('click', function () {
      resetPrepareMessages();
      loadPreparePreview();
    });

    $('#prepareStatusFilter').on('change', renderPrepareRows);
    $('#btnConfirmPrepare').on('click', confirmPrepare);

    $('#prepareLeaveYearModal').on('hidden.bs.modal', function () {
      preparePlan = null;
      prepareRows = [];
      resetPrepareMessages();
      $('#prepareTableBody').html(
        '<tr><td colspan="13" class="text-center py-4 text-muted">Select a leave year and load the preview.</td></tr>'
      );
      $('#btnConfirmPrepare').prop('disabled', true);
    });
  }

  function loadPrepareYears() {
    $('#prepareYear').prop('disabled', true);
    $.ajax({
      url: '/api/admin/leave/rollover/years',
      method: 'GET',
      success: function (response) {
        prepareYears = (response && response.data) || [];
        renderPrepareYearOptions();
      },
      error: function (xhr) {
        showPrepareError(apiError(xhr));
      },
      complete: function () {
        $('#prepareYear').prop('disabled', false);
      }
    });
  }

  function renderPrepareYearOptions() {
    const select = $('#prepareYear');
    select.empty();
    prepareYears.forEach(function (year) {
      select.append(`<option value="${escapeAttr(year.leaveYear)}">${escapeHtml(year.leaveYear)}</option>`);
    });

    if (prepareYears.length === 0) {
      showPrepareError('No leave year is configured for this organisation.');
      $('#btnConfirmPrepare').prop('disabled', true);
      return;
    }

    // Default to the first year that still needs rows, otherwise the upcoming one.
    const pending = prepareYears.find(year => Number(year.initializedRows || 0) === 0);
    const target = pending || prepareYears[prepareYears.length - 1];
    select.val(target.leaveYear);
    updatePrepareYearRange();
    loadPreparePreview();
  }

  function updatePrepareYearRange() {
    const year = prepareYears.find(item => item.leaveYear === $('#prepareYear').val());
    if (!year) {
      $('#prepareYearRange').text('');
      return;
    }
    const start = formatDate(year.leaveYearStart);
    const end = formatDate(year.leaveYearEnd);
    const existing = Number(year.initializedRows || 0);
    $('#prepareYearRange').text(`${start} \u2013 ${end} \u00b7 ${existing} balance row${existing === 1 ? '' : 's'} already prepared`);
  }

  function loadPreparePreview() {
    const leaveYear = $('#prepareYear').val();
    if (!leaveYear) return;

    preparePlan = null;
    $('#btnConfirmPrepare').prop('disabled', true);
    $('#prepareFooterNote').text('Calculating preview...');
    $('#prepareTableBody').html(`
      <tr>
        <td colspan="13" class="text-center py-4">
          <div class="spinner-border spinner-border-sm text-primary" role="status"></div>
          <span class="text-muted small ms-2">Building preview...</span>
        </td>
      </tr>
    `);

    $.ajax({
      url: '/api/admin/leave/rollover/preview',
      method: 'GET',
      data: { leaveYear: leaveYear },
      success: function (response) {
        if (!response || !response.data) return;
        preparePlan = response.data;
        renderPreparePlan(preparePlan);
      },
      error: function (xhr) {
        $('#prepareTableBody').html(`
          <tr><td colspan="13" class="text-center py-4 text-muted">Preview could not be loaded.</td></tr>
        `);
        $('#prepareFooterNote').text('');
        showPrepareError(apiError(xhr));
      }
    });
  }

  function renderPreparePlan(plan) {
    const summary = plan.summary || {};
    prepareRows = plan.rows || [];

    $('#prepareEligible').text(summary.eligibleRows || 0);
    $('#prepareExisting').text(summary.alreadyInitializedRows || 0);
    $('#prepareSkippedEmployees').text(summary.skippedEmployees || 0);
    $('#prepareSkippedTypes').text(summary.skippedLeaveTypes || 0);
    $('#prepareNeedsConfig').text(summary.needsConfigurationRows || 0);
    $('#prepareCarryForward').text(fmt(summary.totalCarryForward));

    renderPrepareRows();
    renderPrepareSkippedEmployees(plan.skippedEmployees || []);
    renderPrepareWarnings(plan.leaveTypeWarnings || []);
    updatePrepareYearRange();

    const ready = Number(summary.eligibleRows || 0);
    const config = Number(summary.needsConfigurationRows || 0);
    if (ready === 0) {
      $('#prepareFooterNote').text(config > 0
        ? 'No rows can be created until the flagged leave types are configured.'
        : 'Nothing to prepare for this leave year.');
    } else {
      $('#prepareFooterNote').text(`${ready} balance row${ready === 1 ? '' : 's'} will be created for ${plan.leaveYear}.`);
    }
    $('#btnConfirmPrepare').prop('disabled', ready === 0);
  }

  function renderPrepareRows() {
    const filter = $('#prepareStatusFilter').val() || '';
    const rows = prepareRows.filter(row => filter === '' || row.status === filter);
    const tbody = $('#prepareTableBody');
    tbody.empty();

    if (rows.length === 0) {
      tbody.append(`
        <tr><td colspan="13" class="text-center py-4 text-muted">No rows match this filter.</td></tr>
      `);
      $('#prepareRowCount').text('0 rows');
      return;
    }

    rows.forEach(row => {
      const status = prepareStatusChip(row.status);
      const carry = Number(row.carryForwardAmount || 0);
      tbody.append(`
        <tr>
          <td>
            <strong>${escapeHtml(row.employeeName || 'N/A')}</strong>
            <div class="text-muted" style="font-size: 0.72rem;">${escapeHtml(row.employeeCode || '')}</div>
          </td>
          <td><small>${escapeHtml(row.employmentType || '\u2014')}</small></td>
          <td>
            ${escapeHtml(row.leaveTypeName || 'N/A')}
            <div class="text-muted" style="font-size: 0.72rem;">${escapeHtml(row.accrualMethod || '')}</div>
          </td>
          <td class="text-end">${row.annualEntitlement == null ? '\u2014' : fmt(row.annualEntitlement)}</td>
          <td class="text-end">${row.previousClosingBalance == null ? '\u2014' : fmt(row.previousClosingBalance)}</td>
          <td><small>${row.carryForwardAllowed ? 'Yes' : 'No'}</small></td>
          <td class="text-end">${row.carryForwardLimit == null ? '\u2014' : fmt(row.carryForwardLimit)}</td>
          <td class="text-end fw-semibold ${carry > 0 ? 'text-success' : 'text-muted'}">${fmt(carry)}</td>
          <td><small class="text-muted">${escapeHtml(row.carryForwardReason || '')}</small></td>
          <td class="text-end">${row.openingBalance == null ? '\u2014' : fmt(row.openingBalance)}</td>
          <td class="text-end">${row.expectedAccrual == null ? '\u2014' : fmt(row.expectedAccrual)}</td>
          <td class="text-end fw-semibold ${balanceClass(Number(row.projectedClosingBalance || 0))}">${fmt(row.projectedClosingBalance)}</td>
          <td>${status}<div class="text-muted" style="font-size: 0.7rem;">${escapeHtml(row.reason || '')}</div></td>
        </tr>
      `);
    });

    $('#prepareRowCount').text(`${rows.length} row${rows.length === 1 ? '' : 's'}`);
  }

  function renderPrepareSkippedEmployees(skipped) {
    const wrap = $('#prepareSkippedWrap');
    const tbody = $('#prepareSkippedBody');
    tbody.empty();

    if (skipped.length === 0) {
      wrap.addClass('d-none');
      return;
    }

    skipped.forEach(employee => {
      tbody.append(`
        <tr>
          <td>${escapeHtml(employee.employeeName || 'N/A')}</td>
          <td><small>${escapeHtml(employee.employeeCode || '\u2014')}</small></td>
          <td><small>${escapeHtml(employee.employmentType || '\u2014')}</small></td>
          <td><small class="text-muted">${escapeHtml(employee.reason || '')}</small></td>
        </tr>
      `);
    });
    wrap.removeClass('d-none');
  }

  function renderPrepareWarnings(warnings) {
    const wrap = $('#prepareWarningsWrap');
    const list = $('#prepareWarnings');
    list.empty();

    if (warnings.length === 0) {
      wrap.addClass('d-none');
      return;
    }

    warnings.forEach(warning => {
      list.append(`<li class="text-warning-emphasis"><i class="fa fa-triangle-exclamation me-2"></i>${escapeHtml(warning)}</li>`);
    });
    wrap.removeClass('d-none');
  }

  function prepareStatusChip(status) {
    switch (status) {
      case 'READY':
        return '<span class="prepare-status prepare-status-ready">Ready</span>';
      case 'ALREADY_INITIALIZED':
        return '<span class="prepare-status prepare-status-existing">Prepared</span>';
      case 'NEEDS_CONFIGURATION':
        return '<span class="prepare-status prepare-status-config">Config</span>';
      default:
        return '<span class="prepare-status prepare-status-skipped">Skipped</span>';
    }
  }

  function confirmPrepare() {
    if (preparing || !preparePlan) return;
    const leaveYear = preparePlan.leaveYear;

    preparing = true;
    $('#btnConfirmPrepare').prop('disabled', true);
    $('#prepareSpinner').removeClass('d-none');
    $('#btnConfirmPrepareText').text('Preparing...');
    resetPrepareMessages();

    $.ajax({
      url: '/api/admin/leave/rollover/prepare',
      method: 'POST',
      contentType: 'application/json',
      data: JSON.stringify({ leaveYear: leaveYear }),
      success: function (response) {
        const result = (response && response.data) || {};
        showPrepareSuccess(response && response.message ? response.message : `Leave year ${leaveYear} prepared.`);
        $('#prepareFooterNote').text(
          `${result.createdRows || 0} created \u00b7 ${result.alreadyInitializedRows || 0} already prepared \u00b7 ` +
          `${result.skippedRows || 0} skipped \u00b7 ${result.totalCarryForward || 0} days carried forward`
        );
        showToast('success', `${result.createdRows || 0} leave balance row(s) created for ${leaveYear}`);
        loadLeaveBalances();
        if (typeof loadFilters === 'function') loadFilters();
        loadPrepareYears();
      },
      error: function (xhr) {
        showPrepareError(apiError(xhr));
        $('#btnConfirmPrepare').prop('disabled', false);
      },
      complete: function () {
        preparing = false;
        $('#prepareSpinner').addClass('d-none');
        $('#btnConfirmPrepareText').text('Confirm preparation');
      }
    });
  }

  function showPrepareError(message) {
    $('#prepareError').text(message).removeClass('d-none');
  }

  function showPrepareSuccess(message) {
    $('#prepareSuccess').text(message).removeClass('d-none');
  }

  function resetPrepareMessages() {
    $('#prepareError').addClass('d-none').text('');
    $('#prepareSuccess').addClass('d-none').text('');
  }

  function formatDate(value) {
    if (!value) return '\u2014';
    const date = new Date(value);
    if (isNaN(date.getTime())) return escapeHtml(String(value));
    return date.toLocaleDateString(undefined, { day: '2-digit', month: 'short', year: 'numeric' });
  }

  // -------------------------------------------------------------------------
  // Export
  // -------------------------------------------------------------------------

  window.exportToExcel = function () {
    if (filteredBalances.length === 0) {
      showToast('error', 'No data to export');
      return;
    }

    let csv = 'Employee Name,Employee Code,Department,Designation,Leave Type,Paid,Opening,Accrued,Carried Forward,Encashed,Availed,Adjustments,Available,Leave Year\n';
    filteredBalances.forEach(balance => {
      csv += `"${balance.employeeName || ''}","${balance.employeeCode || ''}","${balance.departmentName || ''}",`;
      csv += `"${balance.designationName || ''}","${balance.leaveTypeName || ''}","${balance.isPaid ? 'Paid' : 'Unpaid'}",`;
      csv += `${balance.openingBalance || 0},${balance.accrued || 0},${balance.carriedForward || 0},`;
      csv += `${balance.encashed || 0},${balance.availed || 0},${balance.adjusted || 0},${balance.closingBalance || 0},`;
      csv += `"${balance.leaveYear || ''}"\n`;
    });

    const blob = new Blob([csv], { type: 'text/csv' });
    const url = window.URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = `leave_balances_${new Date().toISOString().split('T')[0]}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    window.URL.revokeObjectURL(url);

    showToast('success', 'Leave balances exported successfully');
  };

  // -------------------------------------------------------------------------
  // Helpers
  // -------------------------------------------------------------------------

  function balanceClass(value) {
    if (value < 0) return 'balance-negative';
    if (value === 0) return 'balance-zero';
    return value > 5 ? 'balance-positive' : 'balance-low';
  }

  function fmt(value) {
    return Number(value || 0).toFixed(1);
  }

  function signed(value) {
    const number = Number(value || 0);
    if (number === 0) return '0.0';
    return `${number > 0 ? '+' : '−'}${fmt(Math.abs(number))}`;
  }

  function formatDateTime(value) {
    if (!value) return '—';
    const date = new Date(value);
    if (isNaN(date.getTime())) return escapeHtml(String(value));
    return date.toLocaleString(undefined, { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  }

  function apiError(xhr) {
    if (xhr && xhr.responseJSON && xhr.responseJSON.message) {
      return xhr.responseJSON.message;
    }
    if (xhr && xhr.responseJSON && xhr.responseJSON.error) {
      return xhr.responseJSON.error;
    }
    return 'Something went wrong. Please try again.';
  }

  function escapeHtml(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

  function escapeAttr(value) {
    return escapeHtml(value);
  }
});
