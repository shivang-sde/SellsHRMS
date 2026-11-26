const EMPLOYEE_ID = $("#globalEmployeeId").val() || window.APP.EMPLOYEE_ID;

let creditedSlipsCache = [];

$(document).ready(function () {
  loadEmployeeSalarySlips();
});

function loadEmployeeSalarySlips() {
  $.ajax({
    url: `/api/payroll/salary-slips/employee/${EMPLOYEE_ID}`,
    type: "GET",
    success: function (response) {
      $("#slipTableLoader").hide();
      $("#slipTableContainer").show();

      if (response.success && response.data && response.data.length > 0) {
        creditedSlipsCache = response.data;
        renderSlipTable(response.data);
      } else {
        $("#salarySlipBody").html(`
          <tr>
            <td colspan="5" class="text-center text-muted py-4">
              <i class="bi bi-inbox" style="font-size: 2rem; display:block; margin-bottom:10px; color: #94a3b8;"></i>
              No salary slips found
            </td>
          </tr>
        `);
      }
    },
    error: function () {
      $("#slipTableLoader").hide();
      $("#salarySlipBody").html(`
        <tr>
          <td colspan="5" class="text-center text-danger py-4">
            Failed to load salary slips. Please try again.
          </td>
        </tr>
      `);
      showAlert("danger", "Failed to load salary slips");
    },
  });
}

function renderSlipTable(data) {
  const tbody = $("#salarySlipBody");
  tbody.empty();

  // Filter only credited salary slips
  const creditedSlips = (data || []).filter(slip => slip.isCredited === true);

  if (creditedSlips.length === 0) {
    tbody.append(`
      <tr>
        <td colspan="5" class="text-center text-muted py-4">
          <i class="bi bi-inbox" style="font-size: 2rem; display:block; margin-bottom:10px; color: #94a3b8;"></i>
          No credited salary slips found
        </td>
      </tr>
    `);
    return;
  }

  creditedSlips.forEach((s) => {
    // Statutory deductions summary
    let statutoryList = "";
    let totalStatutory = 0;

    if (s.components && s.components.length > 0) {
      s.components.forEach(comp => {
        if (comp.isStatutory) {
          statutoryList += `
            <div class="d-flex justify-content-between small border-bottom mb-1">
              <span class="text-muted">${comp.componentAbbreviation || comp.componentName}:</span>
              <span class="fw-bold text-danger">₹${comp.amount.toFixed(2)}</span>
            </div>`;
          totalStatutory += comp.amount;
        }
      });
    }

    const otherDeductions = (s.totalDeductions || 0) - totalStatutory;
    const statusBadge = `<span class="badge-status success">Credited</span>`;
    const netPayFormatted = s.netPay ? `₹${s.netPay.toLocaleString()}` : "₹0.00";

    // Download & preview buttons
    const downloadBtn = s.pdfUrl
      ? `<a href="${window.APP.BASE_URL}/${s.pdfUrl}" class="btn-salary-outline success ms-1" target="_blank">
          <i class="bi bi-file-earmark-arrow-down"></i> <span class="d-none d-sm-inline">Download</span>
        </a>`
      : ``;

    const previewBtn = `<button class="btn-salary-outline" onclick="previewSlip(${s.id})">
                          <i class="bi bi-eye"></i> <span class="d-none d-sm-inline">Preview</span>
                        </button>`;

    // Table row (clean and readable)
    tbody.append(`
      <tr>
        <td>
          <div class="fw-bold text-primary mb-1">${s.payMonth} ${s.payYear}</div>
          <small class="text-muted">${s.departmentName || "-"}</small>
        </td>
        <td>
          <div><strong>Gross:</strong> ₹${s.actualGross || 0}</div>
          <div class="text-danger"><strong>Deductions:</strong> ₹${s.totalDeductions || 0}</div>
        </td>
        <td><div class="fw-bold fs-6 text-success">${netPayFormatted}</div></td>
        <td>${statusBadge}</td>
        <td class="text-end">
          ${previewBtn} ${downloadBtn}
        </td>
      </tr>
    `);
  });
}

function previewSlip(id) {
  const slip = creditedSlipsCache.find(s => s.id === id);
  if (!slip) {
    showAlert("warning", "Slip data not found in cache");
    return;
  }

  $("#slipPreviewModal").modal("show");
  renderSlipPreview(slip);
}

function renderSlipPreview(slip) {
  $("#slipPreviewContent").html(`
    <div class="text-center py-5 text-muted">
      <div class="spinner-border text-primary" role="status"></div>
      <p class="mt-2">Loading salary slip...</p>
    </div>
  `);

  setTimeout(() => {
    const earnings = slip.components?.filter(c => c.componentType === "EARNING") || [];
    const deductions = slip.components?.filter(c => c.componentType === "DEDUCTION") || [];

    const earningRows = earnings.map(c => `
        <tr>
          <td>${c.componentName}</td>
          <td class="text-end">₹${c.amount.toFixed(2)}</td>
          <td class="text-muted small">${c.calculationLog || "-"}</td>
        </tr>
      `).join("");

    const deductionRows = deductions.map(c => `
        <tr>
          <td>${c.componentName}</td>
          <td class="text-end text-danger">₹${c.amount.toFixed(2)}</td>
          <td class="text-muted small">${c.calculationLog || "-"}</td>
        </tr>
      `).join("");

    const headerHtml = `
        <div class="text-center mb-4">
          <h4 class="fw-bold text-primary mb-1">${slip.employeeName}</h4>
          <div class="text-muted">${slip.designationName || "-"} | ${slip.departmentName || "-"}</div>
          <div class="small mt-2 text-secondary">
            <span class="badge bg-light text-dark border">${slip.payMonth} ${slip.payYear}</span>
          </div>
        </div>
      `;

    const summaryHtml = `
        <div class="row g-2 text-center mb-4">
          <div class="col-md-3 col-6">
            <div class="summary-box">
              <div class="label">LOP Days</div>
              <div class="value text-danger">${slip.lopDays || 0}</div>
            </div>
          </div>
          <div class="col-md-3 col-6">
            <div class="summary-box">
              <div class="label">Annual CTC</div>
              <div class="value">₹${slip.annualCtc?.toLocaleString() || 0}</div>
            </div>
          </div>
          <div class="col-md-3 col-6">
            <div class="summary-box">
              <div class="label">Monthly CTC</div>
              <div class="value">₹${slip.monthlyGrossTarget?.toLocaleString() || 0}</div>
            </div>
          </div>
          <div class="col-md-3 col-6">
            <div class="summary-box success">
              <div class="label">Actual Gross (after LOP)</div>
              <div class="value">₹${slip.actualGross?.toLocaleString() || 0}</div>
            </div>
          </div>
        </div>
      `;

    const breakdownHtml = `
        <div class="row g-3">
          <div class="col-md-6">
            <h6 class="text-primary mb-2 fw-bold">Earnings</h6>
            <table class="table table-sm table-bordered align-middle">
              <thead>
                <tr>
                  <th>Component</th>
                  <th class="text-end">Amount</th>
                  <th class="text-muted small">Formula</th>
                </tr>
              </thead>
              <tbody>${earningRows || `<tr><td colspan="3" class="text-center text-muted py-3">No earnings</td></tr>`}</tbody>
            </table>
          </div>

          <div class="col-md-6">
            <h6 class="text-danger mb-2 fw-bold">Deductions</h6>
            <table class="table table-sm table-bordered align-middle">
              <thead>
                <tr>
                  <th>Component</th>
                  <th class="text-end">Amount</th>
                  <th class="text-muted small">Formula</th>
                </tr>
              </thead>
              <tbody>${deductionRows || `<tr><td colspan="3" class="text-center text-muted py-3">No deductions</td></tr>`}</tbody>
            </table>
          </div>
        </div>
      `;

    const totalsHtml = `
        <div class="row g-2 text-center mt-4">
          <div class="col-md-4">
            <div class="summary-box">
              <div class="label">Gross Pay</div>
              <div class="value">₹${slip.grossPay?.toLocaleString() || 0}</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="summary-box">
              <div class="label">Total Deductions</div>
              <div class="value text-danger">₹${slip.totalDeductions?.toLocaleString() || 0}</div>
            </div>
          </div>
          <div class="col-md-4">
            <div class="summary-box success">
              <div class="label">Net Pay</div>
              <div class="value">₹${slip.netPay?.toLocaleString() || 0}</div>
            </div>
          </div>
        </div>
      `;

    const footerHtml = slip.pdfUrl
      ? `<div class="text-center mt-4 pt-3 border-top">
            <a href="${window.APP.BASE_URL}/${slip.pdfUrl}" class="btn-salary-primary" target="_blank">
              <i class="bi bi-file-earmark-arrow-down"></i> Download PDF
            </a>
          </div>`
      : `<div class="text-center mt-4 pt-3 border-top text-muted"><small>PDF not available</small></div>`;

    $("#slipPreviewContent").html(`
        ${headerHtml}
        ${summaryHtml}
        ${breakdownHtml}
        ${totalsHtml}
        ${footerHtml}
      `);
  }, 200);
}

function downloadSlipPdf(id) {
  window.location.href = `/api/payroll/salary-slips/${id}/pdf`;
}

function showAlert(type, message) {
  const alertHtml = `
        <div class="alert alert-${type} alert-dismissible fade show position-fixed top-0 start-50 translate-middle-x mt-3"
             role="alert" style="z-index:9999; min-width:400px; box-shadow: 0 4px 12px rgba(0,0,0,0.15);">
            <i class="bi bi-${getAlertIcon(type)}"></i> ${message}
            <button type="button" class="btn-close" data-bs-dismiss="alert" aria-label="Close"></button>
        </div>`;
  $(".alert.position-fixed").remove();
  $("body").append(alertHtml);
  setTimeout(
    () => $(".alert.position-fixed").fadeOut(() => $(this).remove()),
    4000,
  );
}

function getAlertIcon(type) {
  const icons = {
    success: "check-circle-fill",
    danger: "exclamation-triangle-fill",
    warning: "exclamation-circle-fill",
    info: "info-circle-fill",
  };
  return icons[type] || "info-circle-fill";
}