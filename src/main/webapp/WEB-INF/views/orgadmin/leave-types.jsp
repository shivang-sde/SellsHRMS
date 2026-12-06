<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
  <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
    <%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>

      <div class="leave-types-management">
        <!-- Header -->
        <div class="d-flex justify-content-between align-items-center mb-4">
          <div>
            <h2 class="mb-1">Leave Types</h2>
            <p class="text-muted mb-0">Configure and manage leave type policies</p>
          </div>
          <div class="d-flex gap-2">
            <!-- <button class="btn btn-outline-secondary" onclick="window.location.href='${pageContext.request.contextPath}/org/leaves'">
        <i class="fa fa-arrow-left me-2"></i>Back to Leaves
      </button> -->
            <sec:authorize access="hasAuthority('ORG_ADMIN')">
              <button class="btn btn-primary" data-bs-toggle="modal" data-bs-target="#createLeaveTypeModal">
                <i class="fa fa-plus me-2"></i>Create Leave Type
              </button>
            </sec:authorize>
          </div>
        </div>

        <!-- Leave Type Help / FAQ -->
<div class="accordion mb-4" id="leaveTypeFaq">

    <!-- Accrual Method -->
    <div class="accordion-item border-0 shadow-sm mb-2">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqAccrualMethod">
                <i class="fa fa-calendar-alt me-2 text-primary"></i>
                What is Accrual Method?
            </button>
        </h2>
        <div id="faqAccrualMethod"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Defines <strong>when leave credits are granted</strong> to employees.
                <ul class="mt-2 mb-0">
                    <li><strong>Monthly</strong> - Leave is earned every month (e.g. 2/month = 24/year).</li>
                    <li><strong>Annual</strong> - Entire leave quota is credited at the start of the leave year.</li>
                    <li><strong>Pro-Rata</strong> - Leave is calculated based on joining date or service period.</li>
                    <li><strong>None</strong> - Used for Comp-Off, Unpaid Leave, or custom leave types.</li>
                </ul>
            </div>
        </div>
    </div>

    <!-- Accrual Rate -->
    <div class="accordion-item border-0 shadow-sm mb-2">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqAccrualRate">
                <i class="fa fa-chart-line me-2 text-success"></i>
                What is Accrual Rate?
            </button>
        </h2>
        <div id="faqAccrualRate"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Accrual Rate specifies how many leave days an employee earns per accrual cycle.
                <br><br>
                <strong>Example:</strong> If the rate is <strong>2 days/month</strong>, employees earn
                <strong>24 days per year</strong>.
            </div>
        </div>
    </div>

    <!-- Carry Forward -->
    <div class="accordion-item border-0 shadow-sm mb-2">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqCarryForward">
                <i class="fa fa-repeat me-2 text-warning"></i>
                How does Carry Forward work?
            </button>
        </h2>
        <div id="faqCarryForward"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Carry Forward allows unused leave balance to move into the next leave year.
                <ul class="mt-2 mb-0">
                    <li>Available only for <strong>Monthly Accrual</strong> leave types.</li>
                    <li>Carry Forward Limit should generally not exceed the monthly accrual rate.</li>
                    <li>Unused leave beyond the configured limit will expire.</li>
                </ul>
            </div>
        </div>
    </div>

    <!-- Annual Limit -->
    <div class="accordion-item border-0 shadow-sm mb-2">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqAnnualLimit">
                <i class="fa fa-calendar-check me-2 text-info"></i>
                What is Annual Limit?
            </button>
        </h2>
        <div id="faqAnnualLimit"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Annual Limit is the maximum number of leave days an employee can use within a year.
                <br><br>
                <strong>Example:</strong> For an accrual rate of <strong>2 days/month</strong>,
                the annual limit is usually <strong>24 days</strong>.
            </div>
        </div>
    </div>

    <!-- Max Consecutive Days -->
    <div class="accordion-item border-0 shadow-sm mb-2">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqMaxConsecutive">
                <i class="fa fa-hourglass-half me-2 text-danger"></i>
                What is Max Consecutive Days?
            </button>
        </h2>
        <div id="faqMaxConsecutive"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Restricts the maximum number of continuous leave days that can be taken in a single request.
                <br><br>
                <strong>Example:</strong> If set to <strong>5</strong>, employees cannot apply for more than
                5 continuous days even when they have sufficient leave balance.
            </div>
        </div>
    </div>

    <!-- Validity Days -->
    <div class="accordion-item border-0 shadow-sm">
        <h2 class="accordion-header">
            <button class="accordion-button collapsed fw-semibold"
                    type="button"
                    data-bs-toggle="collapse"
                    data-bs-target="#faqValidityDays">
                <i class="fa fa-clock me-2 text-secondary"></i>
                What are Validity Days?
            </button>
        </h2>
        <div id="faqValidityDays"
             class="accordion-collapse collapse"
             data-bs-parent="#leaveTypeFaq">
            <div class="accordion-body">
                Validity Days are used only for special leave types such as <strong>Comp-Off</strong>.
                The leave expires automatically after the specified number of days.
                <br><br>
                <strong>Example:</strong> If validity is set to <strong>90</strong>, unused Comp-Off leave
                expires 90 days after it is granted.
            </div>
        </div>
    </div>

</div>


        <!-- Leave Types Grid -->
        <div class="row" id="leaveTypesGrid">
          <div class="col-12 text-center py-5">
            <div class="spinner-border text-primary" role="status">
              <span class="visually-hidden">Loading...</span>
            </div>
          </div>
        </div>
      </div>

      <!-- Create Leave Type Modal -->
      <div class="modal fade" id="createLeaveTypeModal" tabindex="-1">
        <div class="modal-dialog modal-lg">
          <div class="modal-content">
            <div class="modal-header">
              <h5 class="modal-title">Create Leave Type</h5>
              <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
            </div>
            <form id="createLeaveTypeForm">
              <div class="modal-body">
                <div class="row">
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Name <span class="text-danger">*</span></label>
                    <input type="text" class="form-control" name="name" required>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Annual Limit (Days) <span class="text-danger">*</span></label>
                    <input type="number" required class="form-control" name="annualLimit" min="0">
                  </div>
                </div>

                <div class="mb-3">
                  <label class="form-label">Description</label>
                  <textarea class="form-control" name="description" rows="2"></textarea>
                </div>

                <div class="row">
                  <div class="col-md-4 mb-3">
                    <label class="form-label">Accrual Method <span class="text-danger">*</span></label>
                    <select class="form-select" required name="accrualMethod">
                      <option value="NONE">None</option>
                      <option value="MONTHLY">Monthly</option>
                      <option value="ANNUAL">Annual</option>
                      <option value="PRO_RATA">Pro Rata</option>
                    </select>
                    <small class="text-muted d-block" id="accrualHint"></small>
                  </div>
                  <div class="col-md-4 mb-3">
                    <label class="form-label">
                      Accrual Rate (per month)
                      <i class="fa fa-info-circle text-muted"
                        title="Number of leave days earned per month. Only applicable for Monthly accrual."></i>
                    </label>

                    <input type="number" step="0.5" class="form-control" name="accrualRate" min="0">
                  </div>
                  <div class="col-md-4 mb-3">
                    <label class="form-label">Applicable Gender <span class="text-danger">*</span></label>
                    <select class="form-select" required name="applicableGender">
                      <option value="ALL">All</option>
                      <option value="MALE">Male</option>
                      <option value="FEMALE">Female</option>
                    </select>
                  </div>
                </div>

                <hr>
                <h6 class="mb-3">Leave Settings</h6>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="isPaid" checked>
                      <label class="form-check-label">Is Paid</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="requiresApproval" checked>
                      <label class="form-check-label">Requires Approval</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="carryForwardAllowed">
                      <label class="form-check-label">Allow Carry Forward</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Carry Forward Limit</label>
                    <input type="number" class="form-control" name="carryForwardLimit" min="0">
                  </div>
                  <small class="text-muted d-block" id="carryForwardHint"></small>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="encashable">
                      <label class="form-check-label">Encashable</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="allowHalfDay">
                      <label class="form-check-label">Allow Half Day</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="availableDuringProbation">
                      <label class="form-check-label">Available During Probation</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="includeHolidaysInLeave">
                      <label class="form-check-label">Include Holidays in Leave</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="visibleToEmployees" checked>
                      <label class="form-check-label">Visible to Employees</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Max Consecutive Days</label>
                    <input type="number" class="form-control" name="maxConsecutiveDays" min="0">
                  </div>
                </div>

                <div class="mb-3">
                  <label class="form-label">
                    Validity Days (for special leaves)
                    <i class="fa fa-info-circle text-muted"
                      title="Used for comp-off or time-sensitive leave. Only applicable when Accrual Method = None."></i>
                  </label>

                  <input type="number" class="form-control" name="validityDays" min="0">
                  <small class="text-muted d-block" id="validityHint"></small>
                </div>
              </div>
              <div class="modal-footer">
                <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Leave Type</button>
              </div>
            </form>
          </div>
        </div>
      </div>

      <!-- Edit Leave Type Modal -->
      <div class="modal fade" id="editLeaveTypeModal" tabindex="-1">
        <div class="modal-dialog modal-lg">
          <div class="modal-content">
            <div class="modal-header">
              <sec:authorize access="hasAuthority('ORG_ADMIN')">
                <h5 class="modal-title">Edit Leave Type</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal"></button>
              </sec:authorize>
            </div>
            <form id="editLeaveTypeForm">
              <input type="hidden" id="editLeaveTypeId">
              <div class="modal-body">
                <!-- Same fields as create form -->
                <div class="row">
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Name <span class="text-danger">*</span></label>
                    <input type="text" class="form-control" name="name" id="editName" required>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Annual Limit (Days) <span class="text-danger">*</span></label>
                    <input type="number" class="form-control" required name="annualLimit" id="editAnnualLimit" min="0">
                  </div>
                </div>

                <div class="mb-3">
                  <label class="form-label">Description</label>
                  <textarea class="form-control" name="description" id="editDescription" rows="2"></textarea>
                </div>

                <div class="row">
                  <div class="col-md-4 mb-3">
                    <label class="form-label">Accrual Method <span class="text-danger">*</span></label>
                    <select class="form-select" name="accrualMethod" required id="editAccrualMethod">
                      <option value="NONE">None</option>
                      <option value="MONTHLY">Monthly</option>
                      <option value="ANNUAL">Annual</option>
                      <option value="PRO_RATA">Pro Rata</option>
                    </select>
                    <small class="text-muted d-block" id="accrualHint"></small>
                  </div>
                  <div class="col-md-4 mb-3">
                    <label class="form-label">Accrual Rate</label>
                    <input type="number" step="0.5" class="form-control" name="accrualRate" id="editAccrualRate"
                      min="0">
                  </div>
                  <div class="col-md-4 mb-3">
                    <label class="form-label">Applicable Gender <span class="text-danger">*</span></label>
                    <select class="form-select" name="applicableGender" required id="editApplicableGender">
                      <option value="ALL">All</option>
                      <option value="MALE">Male</option>
                      <option value="FEMALE">Female</option>
                    </select>
                  </div>
                </div>

                <hr>
                <h6 class="mb-3">Leave Settings</h6>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="isPaid" id="editIsPaid">
                      <label class="form-check-label">Is Paid</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="requiresApproval" id="editRequiresApproval">
                      <label class="form-check-label">Requires Approval</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="carryForwardAllowed"
                        id="editCarryForwardAllowed">
                      <label class="form-check-label">Allow Carry Forward</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Carry Forward Limit</label>
                    <input type="number" class="form-control" name="carryForwardLimit" id="editCarryForwardLimit"
                      min="0">
                  </div>
                  <small class="text-muted d-block" id="carryForwardHint"></small>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="encashable" id="editEncashable">
                      <label class="form-check-label">Encashable</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="allowHalfDay" id="editAllowHalfDay">
                      <label class="form-check-label">Allow Half Day</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="availableDuringProbation"
                        id="editAvailableDuringProbation">
                      <label class="form-check-label">Available During Probation</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="includeHolidaysInLeave"
                        id="editIncludeHolidaysInLeave">
                      <label class="form-check-label">Include Holidays in Leave</label>
                    </div>
                  </div>
                </div>

                <div class="row">
                  <div class="col-md-6 mb-3">
                    <div class="form-check form-switch">
                      <input class="form-check-input" type="checkbox" name="visibleToEmployees"
                        id="editVisibleToEmployees">
                      <label class="form-check-label">Visible to Employees</label>
                    </div>
                  </div>
                  <div class="col-md-6 mb-3">
                    <label class="form-label">Max Consecutive Days</label>
                    <input type="number" class="form-control" name="maxConsecutiveDays" id="editMaxConsecutiveDays"
                      min="0">
                  </div>
                </div>

                <div class="mb-3">
                  <label class="form-label">Validity Days</label>
                  <input type="number" class="form-control" name="validityDays" id="editValidityDays" min="0">
                  <small class="text-muted d-block" id="validityHint"></small>
                </div>
              </div>
              <div class="modal-footer">
                <button type="button" class="btn btn-secondary" data-bs-dismiss="modal">Cancel</button>
                <button type="submit" class="btn btn-primary">Update Leave Type</button>
              </div>
            </form>
          </div>
        </div>
      </div>

      <style>
        .leave-type-card {
          transition: all 0.3s;
          border: 1px solid #e0e0e0;
        }

        .leave-type-card:hover {
          transform: translateY(-4px);
          box-shadow: 0 8px 24px rgba(0, 0, 0, 0.12);
        }

        .leave-type-header {
          background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
          color: white;
          padding: 20px;
          border-radius: 8px 8px 0 0;
        }

        .feature-badge {
          display: inline-block;
          padding: 4px 10px;
          border-radius: 12px;
          font-size: 11px;
          margin: 2px;
          background: rgba(0, 0, 0, 0.1);
        }

        .modal {
          margin-top: 5vh;
          margin-bottom: 5vh;
        }
      </style>