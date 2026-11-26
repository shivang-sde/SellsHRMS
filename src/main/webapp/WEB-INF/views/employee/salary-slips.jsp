<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<!-- <link rel="stylesheet" href="${pageContext.request.contextPath}/css/salary-slips.css"> -->

<div class="salary-page">
  
  <!-- =====================================================
       PAGE HEADER
  ====================================================== -->
  <section class="salary-header">
    <div class="salary-heading">
      <div class="salary-eyebrow">
        <span class="salary-eyebrow-dot"></span>
        PAYROLL
      </div>
      <h2>My Salary Slips</h2>
      <p class="salary-date">
        <i class="far fa-file-invoice-dollar" aria-hidden="true"></i>
        View, download, and manage your monthly payslips
      </p>
    </div>
  </section>

  <!-- =====================================================
       SALARY SLIPS TABLE
  ====================================================== -->
  <section class="salary-table-card">
    
    <div class="salary-table-wrapper">
      <table class="table salary-table align-middle">
        <thead>
          <tr>
            <th scope="col">Month & Dept</th>
            <th scope="col">Pay Summary</th>
            <th scope="col">Net Pay</th>
            <th scope="col">Status</th>
            <th scope="col" class="text-end">Actions</th>
          </tr>
        </thead>
        <tbody id="salarySlipBody">
          <!-- Loader will be injected via JS, but keeping a fallback state here -->
          <tr>
            <td colspan="5" class="salary-table-state">
              <div id="slipTableLoader" class="salary-loading">
                <span class="spinner-border" role="status" aria-hidden="true"></span>
                <span>Loading salary slips...</span>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</div>

<!-- =====================================================
     PREVIEW MODAL
====================================================== -->
<div class="modal fade salary-modal" id="slipPreviewModal" tabindex="-1" aria-hidden="true">
  <div class="modal-dialog modal-lg modal-dialog-centered">
    <div class="modal-content">
      <div class="modal-header">
        <div>
          <h5 class="modal-title">Salary Slip Preview</h5>
          <p class="salary-modal-subtitle">Detailed breakdown of your earnings and deductions</p>
        </div>
        <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
      </div>
      <div class="modal-body" id="slipPreviewContent" style="min-height: 400px; padding: 24px;">
        <div class="text-center py-5 text-muted">
          <div class="spinner-border text-primary" role="status"></div>
          <p class="mt-2">Loading salary slip...</p>
        </div>
      </div>
    </div>
  </div>
</div>