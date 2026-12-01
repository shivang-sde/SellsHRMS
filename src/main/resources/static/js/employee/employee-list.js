$(document).ready(function () {

    $('#deleteModal, #resetPasswordModal').on('hidden.bs.modal', function () {
        // Remove any lingering backdrops
        $('.modal-backdrop').remove();
        $('body').removeClass('modal-open');
        $('body').css('overflow', 'auto');
    });

    // Also ensure dropdowns work when modals are closed
    $('#deleteModal, #resetPasswordModal').on('shown.bs.modal', function () {
        // Temporarily fix dropdown z-index
        $('.dropdown-menu').css('z-index', '1060');
    });


    const orgId = window.APP.ORG_ID || $('#globalOrgId').val();
    let employees = [];
    let deleteEmployeeId = null;
    let resetUserId = null;

    // Check permissions
    const isAdmin = window.APP.ROLE === 'ORG_ADMIN';
    const canEdit = isAdmin || window.APP.hasPermission('EMPLOYEE_EDIT');
    const canDelete = isAdmin || window.APP.hasPermission('EMPLOYEE_DELETE');
    const canResetPass = isAdmin || window.APP.hasPermission('USER_ADMIN');

    // Load employees on page load
    loadEmployees();

    // Search button click
    $('#btnSearch').on('click', function () {
        filterEmployees();
    });

    // Enter key in search box
    $('#searchEmployee').on('keypress', function (e) {
        if (e.which === 13) {
            filterEmployees();
        }
    });

    // Delete confirmation
    $('#confirmDelete').on('click', function () {
        if (deleteEmployeeId) {
            deleteEmployee(deleteEmployeeId);
        }
    });

    $(document).on('click', '.btn-reset', function () {
        resetUserId = $(this).data('id');
        $('#resetUserId').val(resetUserId);

        // Create or get modal instance
        const modalEl = document.getElementById('resetPasswordModal');
        const modal = new bootstrap.Modal(modalEl);
        modal.show();

        console.log("Opening Reset Modal for User:", resetUserId);
    });


    $('#confirmReset').on('click', function () {
        const modal = $('#resetPasswordModal');
        const userId = modal.find('#resetUserId').val();
        const newPassword = modal.find('#newPassword').val().trim();

        if (!newPassword) {
            showToast('warning', 'Please enter a new password');
            return;
        }

        const resetButton = this;
        if (window.hrmsUI) window.hrmsUI.setButtonLoading(resetButton, true);

        $.ajax({
            url: '/api/users/admin-reset-password',
            method: 'POST',
            contentType: 'application/json',
            data: JSON.stringify({ userId, newPassword }),
            success: function () {
                showToast('success', 'Password reset successfully');
                const modalInstance = bootstrap.Modal.getInstance(document.getElementById('resetPasswordModal'));
                if (modalInstance) modalInstance.hide();
            },
            error: function (xhr) {
                showToast('error', xhr.responseJSON?.message || 'Failed to reset password');
            },
            complete: function () {
                if (window.hrmsUI) window.hrmsUI.setButtonLoading(resetButton, false);
            }
        });
    });


    // Load all employees using permission-aware endpoint
    function loadEmployees() {
        const tableBody = $('#employeeTableBody');
        const tableHost = document.querySelector('#employeeTable')?.closest('.table-responsive');

        if (employees.length && window.hrmsUI) {
            window.hrmsUI.setSectionLoading(tableHost, true, {
                label: 'Refreshing employees'
            });
        } else {
            tableBody.attr('aria-busy', 'true');
            tableBody.html(window.hrmsUI
                ? window.hrmsUI.skeletonRows(5, 5)
                : '<tr><td colspan="5" class="text-center py-4">Loading employees...</td></tr>');
        }

        $.ajax({
            url: `/api/employees`,
            method: 'GET',
            success: function (response) {
                if (window.hrmsUI) window.hrmsUI.setSectionLoading(tableHost, false);
                tableBody.removeAttr('aria-busy');
                employees = response.data || [];
                renderEmployees(employees);
            },
            error: function (xhr) {
                if (window.hrmsUI) window.hrmsUI.setSectionLoading(tableHost, false);
                tableBody.removeAttr('aria-busy');
                showToast('error', 'Failed to load employees');
                $('#employeeCount').text('Unable to load employees');
                $('#employeeTableBody').html(`
                    <tr>
                        <td colspan="5">
                            <div class="emp-empty">
                                <i class="fas fa-exclamation-triangle text-danger"></i>
                                <div class="fw-semibold text-danger">Failed to load employees</div>
                                <div class="emp-empty-sub">Please refresh the page and try again.</div>
                            </div>
                        </td>
                    </tr>
                `);
            }
        });
    }

    // Filter employees
    function filterEmployees() {
        const searchTerm = $('#searchEmployee').val().toLowerCase();
        const statusFilter = $('#filterStatus').val();
        const typeFilter = $('#filterEmploymentType').val();

        let filtered = employees.filter(emp => {
            const matchesSearch = !searchTerm ||
                emp.fullName.toLowerCase().includes(searchTerm) ||
                emp.employeeCode.toLowerCase().includes(searchTerm) ||
                (emp.email && emp.email.toLowerCase().includes(searchTerm));

            const matchesStatus = !statusFilter || emp.status === statusFilter;
            const matchesType = !typeFilter || emp.employmentType === typeFilter;

            return matchesSearch && matchesStatus && matchesType;
        });

        renderEmployees(filtered);
    }

    // Render employees table
    function renderEmployees(data) {
        data = data || [];
        updateEmployeeCount(data.length);

        if (data.length === 0) {
            $('#employeeTableBody').html(`
                <tr>
                    <td colspan="5">
                        <div class="emp-empty">
                            <i class="fas fa-inbox"></i>
                            <div class="fw-semibold">No employees found</div>
                            <div class="emp-empty-sub">Try adjusting your search or filters.</div>
                        </div>
                    </td>
                </tr>
            `);
            return;
        }

        let html = '';
        data.forEach(emp => {
            const statusClass = getStatusClass(emp.status);

            html += `
                <tr>
                    <td>
                        <div class="emp-identity">
                            <div class="emp-avatar">
                                <span>${escapeHtml(getInitials(emp.fullName))}</span>
                                ${emp.photoUrl ? `<img src="${escapeHtml(emp.photoUrl)}" alt="${escapeHtml(emp.fullName)}">` : ''}
                            </div>
                            <div class="emp-identity-text">
                                <a href="/org/employee/${emp.id}" class="emp-name">${escapeHtml(emp.fullName)}</a>
                                <span class="emp-code">${escapeHtml(emp.employeeCode || 'N/A')}</span>
                            </div>
                        </div>
                    </td>
                    <td>
                        <div class="emp-stack">
                            ${emp.email ? `
                            <a href="mailto:${escapeHtml(emp.email)}" class="emp-contact" title="${escapeHtml(emp.email)}">
                                <i class="fas fa-envelope"></i><span>${escapeHtml(emp.email)}</span>
                            </a>` : '<span class="emp-meta">No email</span>'}
                            ${emp.phone ? `
                            <a href="tel:${escapeHtml(emp.phone)}" class="emp-meta" title="${escapeHtml(emp.phone)}">
                                <i class="fas fa-phone-alt"></i><span>${escapeHtml(emp.phone)}</span>
                            </a>` : ''}
                        </div>
                    </td>
                    <td>
                        <div class="emp-stack">
                            <span class="emp-role">${escapeHtml(emp.designation || 'No designation')}</span>
                            <span class="emp-meta">
                                <i class="fas fa-building"></i><span>${escapeHtml(emp.department || 'No department')}</span>
                            </span>
                        </div>
                    </td>
                    <td>
                        <div class="emp-employment">
                            <div class="emp-badges">
                                <span class="badge ${statusClass} emp-status">${formatText(emp.status)}</span>
                                <span class="emp-type">${formatText(emp.employmentType)}</span>
                            </div>
                            ${emp.dateOfJoining ? `
                            <span class="emp-meta">
                                <i class="far fa-calendar-alt"></i><span>Joined ${formatDate(emp.dateOfJoining)}</span>
                            </span>` : ''}
                        </div>
                    </td>
                    <td class="text-end">
                        <div class="emp-actions">
                            <a href="/org/employee/${emp.id}" class="emp-action-btn" title="View employee"
                                aria-label="View employee">
                                <i class="fas fa-eye"></i>
                            </a>
                            ${canEdit ? `
                            <a href="/org/employee/edit/${emp.id}" class="emp-action-btn" title="Edit employee"
                                aria-label="Edit employee">
                                <i class="fas fa-pen"></i>
                            </a>` : ''}

                            ${canResetPass ? `
                            <button type="button" class="emp-action-btn btn-reset" data-id="${emp.userId}"
                                title="Reset password" aria-label="Reset password">
                                <i class="fas fa-key"></i>
                            </button>` : ''}

                            ${canEdit && (emp.status === 'ACTIVE' || emp.status === 'INACTIVE') ? `
                            <button type="button" class="emp-action-btn ${emp.status === 'ACTIVE' ? 'is-danger' : 'is-success'} btn-toggle-status"
                                data-id="${emp.id}" data-status="${emp.status}"
                                title="${emp.status === 'ACTIVE' ? 'Deactivate employee' : 'Activate employee'}"
                                aria-label="${emp.status === 'ACTIVE' ? 'Deactivate employee' : 'Activate employee'}">
                                <i class="fas ${emp.status === 'ACTIVE' ? 'fa-user-slash' : 'fa-user-check'}"></i>
                            </button>` : ''}

                            ${canDelete ? `
                            <button type="button" class="emp-action-btn is-danger btn-delete" data-id="${emp.id}"
                                title="Delete employee" aria-label="Delete employee">
                                <i class="fas fa-trash"></i>
                            </button>` : ''}
                        </div>
                    </td>
                </tr>
            `;
        });

        $('#employeeTableBody').html(html);

        // Fall back to initials when a photo fails to load
        $('#employeeTableBody .emp-avatar img').on('error', function () {
            $(this).remove();
        });

        // Attach delete event handlers
        $('.btn-delete').on('click', function () {
            deleteEmployeeId = $(this).data('id');
            const modal = new bootstrap.Modal(document.getElementById('deleteModal'));
            modal.show();
        });

        // Attach status toggle handlers
        $('.btn-toggle-status').on('click', function () {
            toggleEmployeeStatus($(this).data('id'), $(this).data('status'), this);
        });
    }

    // Toggle employee active/inactive
    async function toggleEmployeeStatus(employeeId, currentStatus, triggerButton) {
        const activating = currentStatus === 'INACTIVE';
        const newStatus = activating ? 'ACTIVE' : 'INACTIVE';

        const confirmed = await window.showConfirmation({
            title: activating ? 'Activate Employee' : 'Deactivate Employee',
            message: activating
                ? 'Are you sure you want to activate this employee? They will regain access to the system.'
                : 'Are you sure you want to deactivate this employee? They will lose access to the system immediately.',
            confirmText: activating ? 'Activate' : 'Deactivate',
            confirmClass: activating ? 'btn-success' : 'btn-danger'
        });

        if (!confirmed) return;

        if (window.hrmsUI) window.hrmsUI.setButtonLoading(triggerButton, true);

        $.ajax({
            url: `/api/employees/${employeeId}/status?status=${newStatus}`,
            method: 'PATCH',
            success: function () {
                showToast('success', activating ? 'Employee activated successfully' : 'Employee deactivated successfully');
                loadEmployees();
            },
            error: function (xhr) {
                showToast('error', xhr.responseJSON?.message || 'Failed to update employee status');
            },
            complete: function () {
                if (window.hrmsUI) window.hrmsUI.setButtonLoading(triggerButton, false);
            }
        });
    }

    // Delete employee
    function deleteEmployee(id) {
        const deleteButton = document.getElementById('confirmDelete');
        if (window.hrmsUI) window.hrmsUI.setButtonLoading(deleteButton, true);

        $.ajax({
            url: `/api/employees/${id}`,
            method: 'DELETE',
            success: function () {
                showToast('success', 'Employee deleted successfully');
                const modalInstance = bootstrap.Modal.getInstance(document.getElementById('deleteModal'));
                if (modalInstance) modalInstance.hide();
                loadEmployees(); // Reload list
            },
            error: function (xhr) {
                showToast('error', 'Failed to delete employee');
            },
            complete: function () {
                if (window.hrmsUI) window.hrmsUI.setButtonLoading(deleteButton, false);
            }
        });
    }

    // Utility functions
    function updateEmployeeCount(visibleCount) {
        const total = employees.length;
        const label = visibleCount === total
            ? `${total} ${total === 1 ? 'employee' : 'employees'}`
            : `Showing ${visibleCount} of ${total} employees`;
        $('#employeeCount').text(label);
    }

    function getStatusClass(status) {
        const classes = {
            'ACTIVE': 'bg-success',
            'INACTIVE': 'bg-secondary',
            'ON_LEAVE': 'bg-warning text-dark',
            'SUSPENDED': 'bg-warning text-dark',
            'TERMINATED': 'bg-danger',
            'EXIT': 'bg-dark'
        };
        return classes[status] || 'bg-secondary';
    }

    function getInitials(name) {
        if (!name) return '?';
        return name.trim().split(/\s+/).slice(0, 2).map(part => part[0]).join('').toUpperCase();
    }

    function formatDate(value) {
        if (!value) return '';
        const parts = String(value).slice(0, 10).split('-');
        if (parts.length !== 3) return value;
        const date = new Date(+parts[0], +parts[1] - 1, +parts[2]);
        return isNaN(date.getTime()) ? value : date.toLocaleDateString('en-GB', {
            day: '2-digit',
            month: 'short',
            year: 'numeric'
        });
    }

    function formatText(text) {
        if (!text) return 'N/A';
        return text.replace(/_/g, ' ').replace(/\b\w/g, l => l.toUpperCase());
    }

    function escapeHtml(text) {
        if (!text) return '';
        const map = {
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#039;'
        };
        return text.replace(/[&<>"']/g, m => map[m]);
    }
});