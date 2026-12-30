/**
 * SMTP Configuration Module
 * Path: /js/org/notifications/smtp-config.js
 */

(function () {
    'use strict';

    // DOM Elements
    const form = document.getElementById('smtpConfigForm');
    const testBtn = document.getElementById('testSmtpBtn');
    const resetBtn = document.getElementById('resetBtn');
    const cancelEditBtn = document.getElementById('cancelEditBtn');
    const editConfigBtn = document.getElementById('editConfigBtn');
    const togglePassword = document.getElementById('togglePassword');
    const testResult = document.getElementById('testResult');
    const loadingOverlay = document.getElementById('loadingOverlay');
    const configStatus = document.getElementById('configStatus');
    const passwordField = document.getElementById('password');
    const passwordRequiredMark = document.getElementById('passwordRequiredMark');

    // View / Edit mode containers
    const viewMode = document.getElementById('smtpViewMode');
    const editMode = document.getElementById('smtpEditMode');

    // Tracks whether an SMTP config already exists for this org (create vs update)
    let configExists = false;

    // Cached config data (used when user clicks "Edit")
    let currentConfig = null;

    // Tracks whether a connection test is currently running
    let isTesting = false;

    // Masked sentinel values the backend returns for an existing password
    const MASKED_SENTINELS = new Set(['********', '••••••••', '<unchanged>']);

    // API Endpoints
    const API = {
        CONFIG: `${APP.CONTEXT_PATH}/api/notifications/email-config`,
        TEST: `${APP.CONTEXT_PATH}/api/notifications/email-config/test`,
        FETCH: `${APP.CONTEXT_PATH}/api/notifications/email-config/org/${APP.ORG_ID}`
    };

    // Initialize
    document.addEventListener('DOMContentLoaded', () => {
        initEventListeners();
        loadCurrentConfig();
    });

    function initEventListeners() {
        form.addEventListener('submit', handleSave);
        testBtn.addEventListener('click', handleTest);
        resetBtn.addEventListener('click', handleReset);
        cancelEditBtn.addEventListener('click', handleCancelEdit);
        editConfigBtn.addEventListener('click', handleEditConfig);
        togglePassword.addEventListener('click', togglePasswordVisibility);
        passwordField.addEventListener('input', () => updateTestButtonState());

        // Real-time validation and button state for all relevant fields
        ['smtpHost', 'smtpPort', 'username', 'fromEmail', 'password'].forEach(id => {
            const el = document.getElementById(id);
            if (el) {
                el.addEventListener('input', () => updateTestButtonState());
                el.addEventListener('blur', validateField);
            }
        });
        form.querySelectorAll('input[required]').forEach(input => {
            input.addEventListener('blur', validateField);
        });
    }

    function isTestFormValid() {
        const requiredFields = ['smtpHost', 'smtpPort', 'username', 'fromEmail'];
        for (const fieldId of requiredFields) {
            const field = document.getElementById(fieldId);
            if (!field || !field.value.trim()) {
                return false;
            }
        }
        const password = passwordField.value.trim();
        if (!password || MASKED_SENTINELS.has(password)) {
            return false;
        }
        return true;
    }

    function updateTestButtonState() {
        if (isTesting) {
            testBtn.disabled = true;
            return;
        }
        testBtn.disabled = !isTestFormValid();
    }

    function togglePasswordVisibility() {
        const password = document.getElementById('password');
        const icon = togglePassword.querySelector('i');
        if (password.type === 'password') {
            password.type = 'text';
            icon.classList.replace('fa-eye', 'fa-eye-slash');
        } else {
            password.type = 'password';
            icon.classList.replace('fa-eye-slash', 'fa-eye');
        }
    }

    function validateField(e) {
        const input = e.target;
        if (!input.checkValidity()) {
            input.classList.add('is-invalid');
        } else {
            input.classList.remove('is-invalid');
        }
    }

    /* ------------------------------------------------------------------ */
    /* Mode switching                                                     */
    /* ------------------------------------------------------------------ */

    function showViewMode() {
        editMode.classList.add('d-none');
        viewMode.classList.remove('d-none');
        form.classList.remove('was-validated');
        testResult.classList.add('d-none');
    }

    function showEditMode() {
        viewMode.classList.add('d-none');
        editMode.classList.remove('d-none');
        updateTestButtonState();
    }

    function handleEditConfig() {
        if (!currentConfig) return;
        cancelEditBtn.classList.remove('d-none');
        populateForm(currentConfig);
        showEditMode();
    }

    function handleCancelEdit() {
        if (configExists) {
            // Return to read-only view of the existing config
            showViewMode();
        } else {
            // No config existed: just clear the form and stay in edit mode
            form.reset();
            form.classList.remove('was-validated');
            document.getElementById('smtpPort').value = 587;
            document.getElementById('useTls').checked = true;
            document.getElementById('dailyLimit').value = 1000;
            document.getElementById('hourlyLimit').value = 100;
            passwordField.value = '';
            passwordField.placeholder = '••••••••';
            passwordField.required = true;
            passwordRequiredMark.classList.remove('d-none');
            testResult.classList.add('d-none');
            updateTestButtonState();
        }
    }

    /* ------------------------------------------------------------------ */
    /* Data loading                                                       */
    /* ------------------------------------------------------------------ */

    async function loadCurrentConfig() {
        try {
            showLoading(true);
            const response = await axios.get(API.FETCH, {
                headers: { 'X-Org-Id': APP.ORG_ID }
            });

            if (response.data?.data) {
                currentConfig = response.data.data;
                configExists = true;
                document.getElementById('configExists').value = 'true';
                updateConfigStatus(true);
                updateSummary(currentConfig);
                showViewMode();
            } else {
                currentConfig = null;
                configExists = false;
                document.getElementById('configExists').value = 'false';
                updateConfigStatus(false);
                cancelEditBtn.classList.add('d-none');
                showEditMode();
            }
        } catch (error) {
            console.log('No existing config or error:', error.message);
            currentConfig = null;
            configExists = false;
            document.getElementById('configExists').value = 'false';
            updateConfigStatus(false);
            cancelEditBtn.classList.add('d-none');
            showEditMode();
        } finally {
            showLoading(false);
        }
    }

    function populateForm(config) {
        document.getElementById('smtpHost').value = config.smtpHost || '';
        document.getElementById('smtpPort').value = config.smtpPort || 587;
        document.getElementById('useTls').checked = config.useTls !== false;
        document.getElementById('username').value = config.smtpUsername || '';
        document.getElementById('fromEmail').value = config.fromEmail || '';
        document.getElementById('fromName').value = config.fromName || '';
        document.getElementById('dailyLimit').value = config.dailyLimit || 1000;
        document.getElementById('hourlyLimit').value = config.hourlyLimit || 100;
        document.getElementById('isActive').value = config.isActive ? 'true' : 'false';

        // Mark that a config already exists so save uses PUT instead of POST
        configExists = true;
        document.getElementById('configExists').value = 'true';

        // Password is intentionally never populated with the real value.
        // Show a placeholder so the user knows leaving it blank keeps the existing password.
        passwordField.placeholder = 'Leave blank to keep existing password';
        passwordField.removeAttribute('required');
        passwordField.value = '';
        passwordRequiredMark.classList.add('d-none');

        updateTestButtonState();
    }

    function updateConfigStatus(isConfigured) {
        if (isConfigured) {
            configStatus.innerHTML = '<i class="fa fa-circle fa-xs text-success me-1"></i>Configured';
            configStatus.className = 'badge bg-success-subtle text-success';
        } else {
            configStatus.innerHTML = '<i class="fa fa-circle fa-xs text-warning me-1"></i>Not Configured';
            configStatus.className = 'badge bg-warning-subtle text-warning';
        }
    }

    function updateSummary(config) {
        document.getElementById('summaryStatus').textContent = config.isActive ? 'Active' : 'Inactive';
        document.getElementById('summaryHost').textContent = config.smtpHost || '-';
        document.getElementById('summaryPort').textContent = config.smtpPort || '-';
        document.getElementById('summaryUsername').textContent = config.smtpUsername || '-';
        document.getElementById('summaryFrom').textContent = config.fromEmail || '-';
        document.getElementById('summaryFromName').textContent = config.fromName || '-';
        document.getElementById('summaryUseTls').textContent = config.useTls ? 'Yes' : 'No';
        document.getElementById('summaryDailyLimit').textContent = config.dailyLimit || '-';
        document.getElementById('summaryHourlyLimit').textContent = config.hourlyLimit || '-';
        document.getElementById('summarySent').textContent =
            `${config.sentToday || 0}/${config.dailyLimit || 1000} today`;
    }

    /* ------------------------------------------------------------------ */
    /* Save / Test                                                        */
    /* ------------------------------------------------------------------ */

    async function handleSave(e) {
        e.preventDefault();

        if (!form.checkValidity()) {
            e.stopPropagation();
            form.classList.add('was-validated');
            showToast('warning', 'Please fill all required fields');
            return;
        }

        const payload = {
            orgId: APP.ORG_ID,
            smtpHost: document.getElementById('smtpHost').value.trim(),
            smtpPort: parseInt(document.getElementById('smtpPort').value),
            useTls: document.getElementById('useTls').checked,
            smtpUsername: document.getElementById('username').value.trim(),
            fromEmail: document.getElementById('fromEmail').value.trim(),
            fromName: document.getElementById('fromName').value.trim(),
            isActive: document.getElementById('isActive').value === 'true',
            dailyLimit: parseInt(document.getElementById('dailyLimit').value),
            hourlyLimit: parseInt(document.getElementById('hourlyLimit').value)
        };

        // Only send password when it was actually typed. On update, a blank password
        // means "keep the existing password" and must be omitted from the payload.
        const password = passwordField.value.trim();
        if (password && !MASKED_SENTINELS.has(password)) {
            payload.smtpPassword = password;
        }

        try {
            showLoading(true);
            const response = configExists
                ? await axios.put(API.CONFIG, payload)
                : await axios.post(API.CONFIG, payload);

            if (response.data?.success) {
                showToast('success', 'SMTP configuration saved successfully!');
                form.classList.remove('was-validated');
                document.getElementById('password').value = ''; // Clear password after save

                // Return to read-only view and refresh the displayed config
                configExists = true;
                document.getElementById('configExists').value = 'true';
                await loadCurrentConfig();
            }
        } catch (error) {
            const message = error.response?.data?.message || 'Failed to save configuration';
            showToast('error', message);
            showErrorModal('Save Failed', message);
        } finally {
            showLoading(false);
        }
    }

    async function handleTest(e) {
        if (e) {
            e.preventDefault();
            e.stopPropagation();
        }

        // Prevent repeated submissions while a test is running
        if (isTesting) {
            return;
        }

        // Validate required fields first
        const requiredFields = ['smtpHost', 'smtpPort', 'username', 'fromEmail'];
        let isValid = true;

        requiredFields.forEach(fieldId => {
            const field = document.getElementById(fieldId);
            if (!field.value.trim()) {
                field.classList.add('is-invalid');
                isValid = false;
            } else {
                field.classList.remove('is-invalid');
            }
        });

        const password = passwordField.value.trim();
        if (!password || MASKED_SENTINELS.has(password)) {
            passwordField.classList.add('is-invalid');
            isValid = false;
        } else {
            passwordField.classList.remove('is-invalid');
        }

        if (!isValid) {
            showToast('warning', 'Please fill all required fields before testing');
            return;
        }

        const payload = {
            orgId: APP.ORG_ID,
            smtpHost: document.getElementById('smtpHost').value.trim(),
            smtpPort: parseInt(document.getElementById('smtpPort').value),
            useTls: document.getElementById('useTls').checked,
            smtpUsername: document.getElementById('username').value.trim(),
            smtpPassword: password,
            fromEmail: document.getElementById('fromEmail').value.trim(),
            fromName: document.getElementById('fromName').value.trim(),
            isActive: document.getElementById('isActive').value === 'true',
            dailyLimit: parseInt(document.getElementById('dailyLimit').value) || 1000,
            hourlyLimit: parseInt(document.getElementById('hourlyLimit').value) || 100
        };

        isTesting = true;
        updateTestButtonState();
        testBtn.innerHTML = '<i class="fa fa-spinner fa-spin me-1"></i>Testing...';

        try {
            showLoading(true);
            showTestResult('info', 'Testing connection...', 'Please wait');

            const response = await axios.post(API.TEST, payload);

            if (response.data?.success) {
                showTestResult('success', '✓ Connection Successful!',
                    'Your SMTP settings are working correctly. A test email was sent.');
                showToast('success', 'SMTP test successful!');
            } else {
                const msg = response.data?.message || response.data?.error || 'Unable to connect to SMTP server';
                showTestResult('danger', '✗ Connection Failed', msg);
            }
        } catch (error) {
            const message = error.response?.data?.message || error.response?.data?.error || error.message || 'Test failed';
            showTestResult('danger', '✗ Test Failed',
                `Error: ${message}. Please verify your credentials and network.`);
            showErrorModal('SMTP Test Failed', message);
        } finally {
            isTesting = false;
            showLoading(false);
            testBtn.innerHTML = '<i class="fa fa-plug me-1"></i>Test Connection';
            updateTestButtonState();
        }
    }

    function showTestResult(type, title, message) {
        testResult.classList.remove('d-none', 'alert-success', 'alert-danger', 'alert-warning', 'alert-info');
        testResult.classList.add(`alert-${type}`);

        document.getElementById('testResultIcon').innerHTML =
            type === 'success' ? '<i class="fa fa-check-circle me-1"></i>' :
                type === 'danger' ? '<i class="fa fa-times-circle me-1"></i>' :
                    '<i class="fa fa-info-circle me-1"></i>';
        document.getElementById('testResultTitle').textContent = title;
        document.getElementById('testResultMessage').textContent = message;

        // Auto-hide success after 5 seconds
        if (type === 'success') {
            setTimeout(() => {
                testResult.classList.add('d-none');
            }, 5000);
        }
    }

    function handleReset() {
        Swal.fire({
            title: 'Reset Form?',
            text: 'This will clear all entered values. Continue?',
            icon: 'warning',
            showCancelButton: true,
            confirmButtonText: 'Yes, Reset',
            cancelButtonText: 'Cancel',
            customClass: { confirmButton: 'btn-primary-hrms', cancelButton: 'btn-secondary-hrms' }
        }).then((result) => {
            if (result.isConfirmed) {
                form.reset();
                form.classList.remove('was-validated');
                document.getElementById('smtpPort').value = 587;
                document.getElementById('useTls').checked = true;
                document.getElementById('dailyLimit').value = 1000;
                document.getElementById('hourlyLimit').value = 100;
                passwordField.value = '';
                if (configExists) {
                    passwordField.placeholder = 'Leave blank to keep existing password';
                    passwordField.removeAttribute('required');
                    passwordRequiredMark.classList.add('d-none');
                } else {
                    passwordField.placeholder = '••••••••';
                    passwordField.required = true;
                    passwordRequiredMark.classList.remove('d-none');
                }
                testResult.classList.add('d-none');
                updateTestButtonState();
                showToast('info', 'Form reset');
            }
        });
    }

    function showLoading(show) {
        if (show) {
            loadingOverlay.classList.remove('d-none');
            document.body.style.overflow = 'hidden';
        } else {
            loadingOverlay.classList.add('d-none');
            document.body.style.overflow = '';
        }
    }

    function showToast(type, message) {
        if (typeof window.showToast === 'function') {
            window.showToast(type, message);
        } else {
            // Fallback toast
            const toast = document.createElement('div');
            toast.className = `toast align-items-center text-bg-${type === 'error' ? 'danger' : type} border-0`;
            toast.setAttribute('role', 'alert');
            toast.innerHTML = `
                <div class="d-flex">
                    <div class="toast-body">${message}</div>
                    <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast"></button>
                </div>
            `;
            document.getElementById('toast-container')?.appendChild(toast);
            const bsToast = new bootstrap.Toast(toast);
            bsToast.show();
            toast.addEventListener('hidden.bs.toast', () => toast.remove());
        }
    }

    function showErrorModal(title, message) {
        if (typeof window.showErrorModal === 'function') {
            window.showErrorModal(title, message);
        } else {
            Swal.fire({
                icon: 'error',
                title: title || 'Error',
                text: message || 'An unexpected error occurred',
                confirmButtonText: 'OK',
                customClass: { confirmButton: 'btn-primary-hrms' }
            });
        }
    }

})();
