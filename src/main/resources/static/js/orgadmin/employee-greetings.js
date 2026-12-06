(function () {
    'use strict';

    const root = document.getElementById('employeeGreetingsPage');
    if (!root || !window.APP || !window.bootstrap) return;

    const API = '/api/org-admin/greetings';
    const SMTP_SETTINGS_URL = `${APP.CONTEXT_PATH}/org/notifications/smtp-settings`;
    const pageError = document.getElementById('greetingPageError');
    const smtpNotice = document.getElementById('greetingSmtpNotice');
    const organisationBody = document.getElementById('organisationOccasionsBody');
    const systemBody = document.getElementById('systemOccasionsBody');
    const occurrencesBody = document.getElementById('greetingOccurrencesBody');
    const occasionModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingOccasionModal'));
    const templateModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingTemplateModal'));
    const scheduleModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingScheduleModal'));
    const occasionImportModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingOccasionImportModal'));
    const templateMappingModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingTemplateMappingModal'));
    const assetModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('greetingAssetModal'));
    const employeeOccasionConfigModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('employeeOccasionConfigModal'));
    const employeeOccasionOverrideModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('employeeOccasionOverrideModal'));
    const employeeOccasionBulkModal = bootstrap.Modal.getOrCreateInstance(document.getElementById('employeeOccasionBulkModal'));

    let overview = { systemOccasions: [], organisationOccasions: [] };
    let occurrences = [];
    let smtpActive = false;
    let busy = false;
    let selectedOccasion = null;
    let editingOccasionId = null;
    let templateDefaults = [];
    let templateSelection = null;
    let selectedOccurrenceOccasion = null;
    let previewTimer = null;
    let loadedTemplateHtml = false;
    let bodySelectionRange = null;
    let currentAudience = 'PERSONAL';
    let audienceTemplates = [];
    let attachmentAssets = [];
    let currentAttachmentIds = [];
    let assetMode = 'INLINE_IMAGE';
    let assetPickerTarget = 'body';
    let templateDirty = false;
    let occasionImportReady = false;
    let mappingImportReady = false;
    let employeeOccasions = [];
    let selectedEmployeeOccasion = null;
    let employeeOccasionBulkReady = false;

    const galleryTemplates = [
        { id: 'diwali', category: 'Indian festivals', name: 'Festival of lights', className: 'gallery-diwali', motif: 'Lamps' },
        { id: 'holi', category: 'Indian festivals', name: 'Festival of colours', className: 'gallery-holi', motif: 'Colour' },
        { id: 'christmas', category: 'International festivals', name: 'Winter celebration', className: 'gallery-winter', motif: 'Evergreen' },
        { id: 'birthday', category: 'Birthday', name: 'Birthday wishes', className: 'gallery-birthday', motif: 'Confetti' },
        { id: 'work-anniversary', category: 'Work anniversary', name: 'Milestone anniversary', className: 'gallery-anniversary', motif: 'Milestone' },
        { id: 'appreciation', category: 'Appreciation', name: 'Thank you note', className: 'gallery-appreciation', motif: 'Gratitude' },
        { id: 'achievement', category: 'Achievement', name: 'Congratulations', className: 'gallery-achievement', motif: 'Achievement' },
        { id: 'organisation', category: 'Organisation', name: 'Organisation event', className: 'gallery-organisation', motif: 'Community' }
    ];

    const placeholderGroups = [
        {
            name: 'Employee',
            variables: [
                ['employeeName', 'Recipient name'],
                ['recipientEmployeeName', 'Recipient full name'],
                ['firstName', 'Recipient first name'],
                ['lastName', 'Recipient last name'],
                ['employeeCode', 'Recipient employee code'],
                ['employeeEmail', 'Recipient work email'],
                ['departmentName', 'Recipient department'],
                ['designationName', 'Recipient job title'],
                ['managerName', 'Recipient manager'],
                ['joiningDate', 'Recipient joining date'],
                ['yearsOfService', 'Recipient years of service']
            ]
        },
        {
            name: 'Person the occasion is about',
            variables: [
                ['subjectEmployeeName', 'Subject full name'],
                ['subjectEmployeeFirstName', 'Subject first name'],
                ['subjectEmployeeLastName', 'Subject last name'],
                ['subjectEmployeeCode', 'Subject employee code']
            ]
        },
        {
            name: 'Organisation and occasion',
            variables: [
                ['organisationName', 'Organisation name'],
                ['organisationEmail', 'Organisation contact email'],
                ['occasionName', 'Occasion name']
            ]
        },
        {
            name: 'Date',
            variables: [['currentYear', 'Current year']]
        }
    ];

    document.addEventListener('DOMContentLoaded', initialize);

    async function initialize() {
        bindEvents();
        await Promise.all([loadSmtpStatus(), loadOverview(), loadOccurrences(), loadEmployeeOccasions()]);
        renderTemplateGallery();
        renderPlaceholderCatalogue();
        handleSetupGuideDeepLink();
    }

    // Links from the Setup Guide open the matching action instead of only the page.
    function handleSetupGuideDeepLink() {
        const action = new URLSearchParams(window.location.search).get('action');
        if (!action) return;
        if (action === 'import-occasions') {
            openOccasionImport();
        } else if (action === 'import-templates') {
            openTemplateMappingImport();
        } else if (action === 'employee-occasions') {
            document.getElementById('employeeOccasionsTitle')
                ?.closest('section')
                ?.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
    }

    function bindEvents() {
        document.getElementById('createGreetingButton').addEventListener('click', () => openOccasionEditor());
        document.getElementById('importOccasionsButton').addEventListener('click', openOccasionImport);
        document.getElementById('importTemplatesButton').addEventListener('click', openTemplateMappingImport);
        document.getElementById('previewOccasionImportButton').addEventListener('click', previewOccasionImport);
        document.getElementById('confirmOccasionImportButton').addEventListener('click', confirmOccasionImport);
        document.getElementById('previewTemplateMappingButton').addEventListener('click', previewTemplateMapping);
        document.getElementById('confirmTemplateMappingButton').addEventListener('click', confirmTemplateMapping);
        document.getElementById('previewTemplateImportButton').addEventListener('click', previewTemplateImport);
        document.getElementById('confirmTemplateImportButton').addEventListener('click', confirmTemplateImport);
        document.getElementById('uploadAttachmentButton').addEventListener('click', () => openAssetPicker('ATTACHMENT'));
        document.getElementById('addTemplateAttachmentButton').addEventListener('click', addTemplateAttachment);
        document.getElementById('templateAttachmentList').addEventListener('click', removeTemplateAttachment);
        document.getElementById('uploadGreetingAssetButton').addEventListener('click', uploadGreetingAsset);
        document.getElementById('greetingAssetGrid').addEventListener('click', chooseGreetingAsset);
        document.querySelectorAll('[data-template-audience]').forEach(button =>
            button.addEventListener('click', () => switchAudience(button.dataset.templateAudience)));
        document.getElementById('greetingTemplateModal').addEventListener('hide.bs.modal', guardTemplateClose);
        document.querySelectorAll('#greetingSubject, #greetingHtmlBody, #greetingBody').forEach(control =>
            control.addEventListener('input', () => { templateDirty = true; }));
        document.querySelectorAll('#greetingTitle, #greetingFont, #greetingAlignment, #greetingTextColour, #greetingBackgroundColour, #greetingDecorativeStyle')
            .forEach(control => control.addEventListener('input', markTemplateDirty));
        document.getElementById('recurrenceType').addEventListener('change', updateRecurrenceFields);
        document.getElementById('greetingOccasionForm').addEventListener('submit', saveOccasion);
        document.getElementById('greetingScheduleForm').addEventListener('submit', saveOccurrence);
        document.getElementById('occasionSearch').addEventListener('input', renderOrganisationOccasions);
        document.getElementById('occasionStatusFilter').addEventListener('change', renderOrganisationOccasions);
        document.getElementById('previewGreetingButton').addEventListener('click', previewTemplate);
        const saveTemplateButton = document.getElementById('saveGreetingTemplateButton');
        if (saveTemplateButton) saveTemplateButton.addEventListener('click', saveCustomTemplate);
        document.getElementById('restoreGreetingDefaultButton').addEventListener('click', selectDefaultTemplate);
        document.getElementById('defaultTemplateSelect').addEventListener('change', updateDefaultEditor);
        document.getElementById('templateGalleryCategory').addEventListener('change', renderTemplateGallery);
        document.getElementById('templateGalleryGrid').addEventListener('click', applyGalleryTemplate);
        document.getElementById('greetingAdvancedSource').addEventListener('change', toggleSourceEditor);
        document.getElementById('greetingPlaceholderSearch').addEventListener('input', renderPlaceholderCatalogue);
        document.getElementById('greetingRichTextToolbar').addEventListener('mousedown', event => {
            if (event.target.closest('button')) event.preventDefault();
        });
        document.getElementById('greetingRichTextToolbar').addEventListener('click', applyRichTextCommand);
        document.querySelectorAll('input[name="templateMode"]').forEach(input =>
            input.addEventListener('change', handleTemplateModeChange));
        document.querySelectorAll('#greetingSubject, #greetingTitle, #greetingBody, #greetingFont, #greetingAlignment, #greetingTextColour, #greetingBackgroundColour, #greetingDecorativeStyle, #previewEmployeeName')
            .forEach(control => control.addEventListener('input', refreshDesignerPreview));
        const greetingBody = document.getElementById('greetingBody');
        ['focus', 'keyup', 'mouseup', 'input'].forEach(eventName =>
            greetingBody.addEventListener(eventName, rememberBodySelection));
        document.addEventListener('selectionchange', rememberBodySelection);
        document.getElementById('greetingPlaceholderButtons').addEventListener('click', insertPlaceholder);
        document.querySelectorAll('[data-preview-width]').forEach(button =>
            button.addEventListener('click', setPreviewWidth));
        organisationBody.addEventListener('click', handleOrganisationAction);
        systemBody.addEventListener('click', handleSystemAction);
        document.getElementById('employeeOccasionsBody').addEventListener('click', handleEmployeeOccasionAction);
        document.getElementById('configureEmployeeOccasionsButton').addEventListener('click', configureEmployeeOccasions);
        document.getElementById('reconcileEmployeeOccasionsButton').addEventListener('click', reconcileEmployeeOccasions);
        document.getElementById('bulkEmployeeOccasionButton').addEventListener('click', openEmployeeOccasionBulk);
        document.getElementById('employeeOccasionSearch').addEventListener('input', renderEmployeeOccasions);
        document.getElementById('employeeOccasionFilter').addEventListener('change', renderEmployeeOccasions);
        document.getElementById('employeeOccasionIssueFilter').addEventListener('change', renderEmployeeOccasions);
        document.getElementById('employeeOccasionVerificationFilter').addEventListener('change', renderEmployeeOccasions);
        document.getElementById('employeeOccasionSort').addEventListener('change', renderEmployeeOccasions);
        document.getElementById('employeeOccasionConfigForm').addEventListener('submit', saveEmployeeOccasionConfig);
        document.getElementById('employeeOccasionOverrideForm').addEventListener('submit', saveEmployeeOccasionOverride);
        document.getElementById('removeEmployeeOccasionOverrideButton').addEventListener('click', removeEmployeeOccasionOverride);
        document.getElementById('previewEmployeeOccasionBulkButton').addEventListener('click', previewEmployeeOccasionBulk);
        document.getElementById('confirmEmployeeOccasionBulkButton').addEventListener('click', confirmEmployeeOccasionBulk);
        document.getElementById('employeeOccasionAccuracy').addEventListener('change', updateEmployeeOccasionVerificationOptions);
    }

    async function loadSmtpStatus() {
        try {
            const response = await axios.get(`${API}/smtp-status`);
            smtpActive = response.data?.success === true && response.data.data === true;
        } catch (error) {
            smtpActive = false;
        }
        renderSmtpNotice();
    }

    function renderSmtpNotice() {
        smtpNotice.classList.remove('d-none', 'alert-success', 'alert-warning', 'alert-info');
        if (smtpActive) {
            smtpNotice.classList.add('alert-success');
            smtpNotice.textContent = 'Organisation SMTP is active. Enabling a greeting is available.';
        } else {
            smtpNotice.classList.add('alert-warning');
            smtpNotice.innerHTML = `Active organisation SMTP is required before greetings can be enabled. <a href="${escapeHtml(SMTP_SETTINGS_URL)}">Open SMTP settings</a>.`;
        }
    }

    async function loadOverview() {
        setBusy(true);
        try {
            const response = await axios.get(`${API}/overview`);
            overview = requireResponse(response).data;
            renderMetrics();
            renderSystemOccasions();
            renderOrganisationOccasions();
        } catch (error) {
            showPageError(errorMessage(error, 'Could not load greetings.'));
        } finally {
            setBusy(false);
        }
    }

    async function loadOccurrences() {
        try {
            const response = await axios.get(`${API}/occurrences`);
            occurrences = requireResponse(response).data || [];
            renderOccurrences();
        } catch (error) {
            occurrencesBody.innerHTML = `<tr><td colspan="4" class="text-danger">${escapeHtml(errorMessage(error, 'Could not load planned dates.'))}</td></tr>`;
        }
    }

    function renderMetrics() {
        document.getElementById('metricTotalOccasions').textContent = overview.totalOccasions || 0;
        document.getElementById('metricEnabledOccasions').textContent = overview.enabledOccasions || 0;
        document.getElementById('metricUpcomingOccasions').textContent = overview.upcomingOccasions || 0;
        document.getElementById('metricCustomTemplates').textContent = overview.customisedTemplates || 0;
        document.getElementById('metricAttentionOccasions').textContent = overview.occasionsRequiringAttention || 0;
    }

    function renderSystemOccasions() {
        const rows = overview.systemOccasions || [];
        if (!rows.length) {
            systemBody.innerHTML = '<tr><td colspan="4" class="text-muted">No system occasions are available.</td></tr>';
            return;
        }
        systemBody.innerHTML = rows.map(occasion => `
            <tr>
                <td><strong>${escapeHtml(occasion.occasionName)}</strong><div class="small text-muted">${escapeHtml(occasion.description || '')}</div></td>
                <td>${escapeHtml(formatPattern(occasion))}</td>
                <td>${occasion.addedToOrganisation ? '<span class="badge text-bg-light">Added</span>' : '<span class="text-muted">Available</span>'}</td>
                <td class="text-end">${occasion.addedToOrganisation ? '' : `<button type="button" class="btn btn-sm btn-outline-primary" data-action="add-system" data-id="${Number(occasion.id)}">Add occasion</button>`}</td>
            </tr>`).join('');
    }

    function renderOrganisationOccasions() {
        const search = (document.getElementById('occasionSearch')?.value || '').trim().toLowerCase();
        const filter = document.getElementById('occasionStatusFilter')?.value || 'all';
        const rows = (overview.organisationOccasions || []).filter(occasion => {
            const matchesSearch = !search || `${occasion.occasionName} ${occasion.description || ''}`.toLowerCase().includes(search);
            const matchesFilter = filter === 'all'
                || (filter === 'enabled' && occasion.enabled)
                || (filter === 'disabled' && !occasion.enabled)
                || (filter === 'custom' && occasion.templateMode === 'CUSTOM');
            return matchesSearch && matchesFilter;
        });
        document.getElementById('organisationOccasionsEmpty').classList.toggle('d-none', rows.length > 0);
        if (!rows.length) {
            organisationBody.innerHTML = '';
            return;
        }
        organisationBody.innerHTML = rows.map(occasion => {
            const planned = occurrences.find(item => item.occasionId === occasion.id);
            const enabled = occasion.enabled === true;
            return `
                <article class="greetings-occasion-card">
                    <div class="greetings-card-top">
                        <span class="greetings-category">${occasion.systemProvided ? 'System occasion' : 'Organisation occasion'}</span>
                        <span class="greetings-status ${enabled ? 'is-enabled' : 'is-disabled'}">${enabled ? 'Enabled' : 'Disabled'}</span>
                    </div>
                    <h3>${escapeHtml(occasion.occasionName)}</h3>
                    <p>${escapeHtml(occasion.description || 'No description has been added.')}</p>
                    <dl class="greetings-card-details">
                        <div><dt>Recurrence</dt><dd>${escapeHtml(formatPattern(occasion))}</dd></div>
                        <div><dt>Template</dt><dd>${escapeHtml(templateLabel(occasion.templateMode))}</dd></div>
                        <div><dt>Planned</dt><dd>${planned ? escapeHtml(formatLocalDateTime(planned.scheduledLocalDateTime)) : 'Not scheduled'}</dd></div>
                    </dl>
                    <div class="greetings-card-actions">
                        <button type="button" class="btn btn-outline-secondary" data-action="edit" data-id="${Number(occasion.id)}">Edit</button>
                        <button type="button" class="btn btn-outline-primary" data-action="template" data-id="${Number(occasion.id)}">Design template</button>
                        <button type="button" class="btn btn-primary" data-action="schedule" data-id="${Number(occasion.id)}" ${enabled ? '' : 'disabled'}>${planned ? 'Reschedule' : 'Plan date'}</button>
                        <div class="form-check form-switch ms-auto" title="${enabled ? 'Disable occasion' : 'Enable occasion'}">
                            <input class="form-check-input" type="checkbox" role="switch" data-action="toggle" data-id="${Number(occasion.id)}"
                                ${enabled ? 'checked' : ''} ${!enabled && !smtpActive ? 'disabled' : ''} aria-label="${enabled ? 'Disable' : 'Enable'} ${escapeHtml(occasion.occasionName)}">
                        </div>
                    </div>
                </article>`;
        }).join('');
    }

    function renderOccurrences() {
        document.getElementById('greetingOccurrencesEmpty').classList.toggle('d-none', occurrences.length > 0);
        if (!occurrences.length) {
            occurrencesBody.innerHTML = '';
            return;
        }
        occurrencesBody.innerHTML = occurrences.map(occurrence => `
            <tr>
                <td><strong>${escapeHtml(occurrence.occasionName)}</strong></td>
                <td>${escapeHtml(formatLocalDateTime(occurrence.scheduledLocalDateTime))}</td>
                <td>${escapeHtml(occurrence.timezone)}</td>
                <td><span class="badge text-bg-light">${escapeHtml(occurrence.status)}</span></td>
            </tr>`).join('');
    }

    async function handleSystemAction(event) {
        const button = event.target.closest('[data-action="add-system"]');
        if (!button || busy) return;
        const catalog = (overview.systemOccasions || []).find(item => item.id === Number(button.dataset.id));
        if (!catalog) return;
        await perform(async () => {
            await axios.post(`${API}/occasions`, {
                systemCatalogId: catalog.id,
                recurrenceType: catalog.recurrenceType,
                fixedDate: catalog.fixedDate,
                annualMonth: catalog.annualMonth,
                annualDay: catalog.annualDay,
                timezone: defaultTimezone()
            }).then(requireResponse);
            await loadOverview();
            showPageSuccess('System occasion added.');
        });
    }

    async function handleOrganisationAction(event) {
        const control = event.target.closest('[data-action]');
        if (!control || busy) return;
        const id = Number(control.dataset.id);
        const occasion = (overview.organisationOccasions || []).find(item => item.id === id);
        if (!occasion) return;
        if (control.dataset.action === 'toggle') {
            const enabled = control.checked;
            if (enabled && !smtpActive) {
                control.checked = false;
                showPageError('Configure active organisation SMTP before enabling this occasion.');
                return;
            }
            await perform(async () => {
                await axios.patch(`${API}/occasions/${id}/enabled`, { enabled }).then(requireResponse);
                await loadOverview();
                showPageSuccess(enabled ? 'Occasion enabled.' : 'Occasion disabled.');
            }, () => { control.checked = !enabled; });
        } else if (control.dataset.action === 'edit') {
            openOccasionEditor(id);
        } else if (control.dataset.action === 'template') {
            openTemplateEditor(occasion);
        } else if (control.dataset.action === 'schedule') {
            openScheduleEditor(occasion);
        }
    }

    async function openOccasionEditor(occasionId) {
        editingOccasionId = occasionId || null;
        clearFormError('greetingOccasionFormError');
        const form = document.getElementById('greetingOccasionForm');
        form.reset();
        document.getElementById('occasionTimezone').value = defaultTimezone();
        document.getElementById('occasionKeyField').classList.toggle('d-none', Boolean(occasionId));
        document.getElementById('greetingOccasionModalTitle').textContent = occasionId ? 'Edit occasion' : 'Create occasion';
        document.getElementById('occasionEnabled').disabled = !smtpActive;
        if (occasionId) {
            try {
                const occasion = requireResponse(await axios.get(`${API}/occasions/${occasionId}`)).data;
                document.getElementById('occasionKey').value = occasion.occasionKey;
                document.getElementById('occasionName').value = occasion.occasionName;
                document.getElementById('occasionDescription').value = occasion.description || '';
                document.getElementById('recurrenceType').value = occasion.recurrenceType;
                document.getElementById('fixedDate').value = occasion.fixedDate || '';
                document.getElementById('annualMonth').value = occasion.annualMonth || '';
                document.getElementById('annualDay').value = occasion.annualDay || '';
                document.getElementById('occasionTimezone').value = occasion.timezone;
                document.getElementById('occasionEnabled').checked = occasion.enabled === true;
                document.getElementById('occasionName').readOnly = occasion.systemProvided;
                document.getElementById('occasionDescription').readOnly = occasion.systemProvided;
            } catch (error) {
                showPageError(errorMessage(error, 'Could not load occasion.'));
                return;
            }
        }
        updateRecurrenceFields();
        occasionModal.show();
    }

    async function saveOccasion(event) {
        event.preventDefault();
        const recurrenceType = document.getElementById('recurrenceType').value;
        const payload = {
            occasionKey: document.getElementById('occasionKey').value.trim(),
            occasionName: document.getElementById('occasionName').value.trim(),
            description: document.getElementById('occasionDescription').value.trim(),
            recurrenceType,
            fixedDate: recurrenceType === 'FIXED_DATE' ? document.getElementById('fixedDate').value || null : null,
            annualMonth: recurrenceType === 'ANNUAL_DATE' ? numberOrNull('annualMonth') : null,
            annualDay: recurrenceType === 'ANNUAL_DATE' ? numberOrNull('annualDay') : null,
            timezone: document.getElementById('occasionTimezone').value.trim(),
            enabled: document.getElementById('occasionEnabled').checked
        };
        await perform(async () => {
            if (editingOccasionId) {
                await axios.put(`${API}/occasions/${editingOccasionId}`, payload).then(requireResponse);
            } else {
                await axios.post(`${API}/occasions`, payload).then(requireResponse);
            }
            occasionModal.hide();
            await loadOverview();
            showPageSuccess(editingOccasionId ? 'Occasion updated.' : 'Occasion created.');
        }, error => showFormError('greetingOccasionFormError', errorMessage(error, 'Could not save occasion.')));
    }

    function updateRecurrenceFields() {
        const type = document.getElementById('recurrenceType').value;
        document.getElementById('fixedDateField').classList.toggle('d-none', type !== 'FIXED_DATE');
        document.getElementById('annualMonthField').classList.toggle('d-none', type !== 'ANNUAL_DATE');
        document.getElementById('annualDayField').classList.toggle('d-none', type !== 'ANNUAL_DATE');
        document.getElementById('fixedDate').required = type === 'FIXED_DATE';
        document.getElementById('annualMonth').required = type === 'ANNUAL_DATE';
        document.getElementById('annualDay').required = type === 'ANNUAL_DATE';
    }

    async function openScheduleEditor(occasion) {
        selectedOccurrenceOccasion = occasion;
        clearFormError('greetingScheduleFormError');
        const existingPlan = occurrences.find(item => item.occasionId === occasion.id);
        const year = existingPlan?.occurrenceYear || new Date().getFullYear();
        document.getElementById('scheduledTimezone').value = occasion.timezone || 'UTC';
        document.getElementById('greetingScheduleTimezone').textContent = `Current timezone: ${occasion.timezone || 'UTC'}`;
        document.getElementById('greetingScheduleLifecycle').classList.add('d-none');
        try {
            const existing = requireResponse(await axios.get(`${API}/occasions/${occasion.id}/occurrences`, { params: { year } })).data;
            document.getElementById('scheduledLocalDateTime').value = toDateTimeLocal(existing.scheduledLocalDateTime);
            document.getElementById('scheduledTimezone').value = existing.timezone;
            document.getElementById('greetingScheduleModalTitle').textContent = 'Reschedule greeting';
            document.getElementById('greetingScheduleLifecycle').textContent = 'Existing plan found. Saving updates the existing occurrence and preserves delivery history.';
            document.getElementById('greetingScheduleLifecycle').classList.remove('d-none');
        } catch (error) {
            document.getElementById('scheduledLocalDateTime').value = '';
            document.getElementById('greetingScheduleModalTitle').textContent = 'Plan greeting date';
        }
        scheduleModal.show();
    }

    async function saveOccurrence(event) {
        event.preventDefault();
        if (!selectedOccurrenceOccasion) return;
        await perform(async () => {
            await axios.post(`${API}/occasions/${selectedOccurrenceOccasion.id}/occurrences`, {
                scheduledLocalDateTime: document.getElementById('scheduledLocalDateTime').value,
                timezone: document.getElementById('scheduledTimezone').value.trim()
            }).then(requireResponse);
            scheduleModal.hide();
            await loadOccurrences();
            await loadOverview();
            showPageSuccess('Greeting plan saved.');
        }, error => showFormError('greetingScheduleFormError', errorMessage(error, 'Could not save greeting plan.')));
    }

    async function openTemplateEditor(occasion) {
        selectedOccasion = occasion;
        currentAudience = 'PERSONAL';
        clearFormError('greetingTemplateFormError');
        try {
            const [defaultsResponse, overridesResponse, selectionResponse] = await Promise.all([
                axios.get(`${API}/occasions/${occasion.id}/templates/defaults`),
                axios.get(`${API}/occasions/${occasion.id}/templates/audiences`),
                axios.get(`${API}/occasions/${occasion.id}/templates/selection`)
            ]);
            templateDefaults = requireResponse(defaultsResponse).data || [];
            audienceTemplates = requireResponse(overridesResponse).data || [];
            templateSelection = requireResponse(selectionResponse).data;
            await loadAttachmentAssets();
            setAudienceTab(currentAudience);
            applyAudienceTemplate();
            templateDirty = false;
            templateModal.show();
        } catch (error) {
            showPageError(errorMessage(error, 'Could not load greeting templates.'));
        }
    }

    async function switchAudience(audience) {
        if (!selectedOccasion || audience === currentAudience) return;
        if (templateDirty && !window.confirm('Discard unsaved changes for this audience?')) return;
        currentAudience = audience;
        setAudienceTab(audience);
        applyAudienceTemplate();
        templateDirty = false;
    }

    function setAudienceTab(audience) {
        currentAudience = audience;
        document.querySelectorAll('[data-template-audience]').forEach(button => {
            const active = button.dataset.templateAudience === audience;
            button.classList.toggle('active', active);
            button.setAttribute('aria-selected', active ? 'true' : 'false');
        });
        const help = {
            PERSONAL: 'Personal sends to the person the occasion is about.',
            TEAM: 'Team sends to colleagues and excludes the subject by default.',
            ORGANISATION: 'Organisation sends to every active employee with a valid work email.'
        }[audience] || '';
        document.getElementById('templateAudienceHelp').textContent = help;
    }

    function applyAudienceTemplate() {
        renderDefaultOptions(null);
        const record = audienceTemplates.find(item => item.audience === currentAudience);
        const fallbackMode = templateSelection?.mode === 'CUSTOM' ? 'CUSTOM' : 'DEFAULT';
        const mode = record?.templateMode || fallbackMode;
        const subject = record
            ? (mode === 'CUSTOM' ? (record.savedCustomSubject || record.subject || '') : (record.subject || ''))
            : (templateSelection?.subject || '');
        const html = record
            ? (mode === 'CUSTOM' ? (record.savedCustomHtmlBody || record.htmlBody || '') : (record.htmlBody || ''))
            : (templateSelection?.htmlBody || '');
        document.getElementById(mode === 'CUSTOM' ? 'templateModeCustom' : 'templateModeDefault').checked = true;
        renderDefaultOptions(record?.defaultTemplateId || templateSelection?.defaultTemplateId);
        document.getElementById('greetingSubject').value = subject;
        loadDesignerFromHtml(html);
        currentAttachmentIds = record?.attachmentAssetIds || [];
        renderAttachmentList();
        handleTemplateModeChange();
    }

    function renderDefaultOptions(selectedId) {
        const select = document.getElementById('defaultTemplateSelect');
        if (!templateDefaults.length) {
            select.innerHTML = '<option value="">No default template available</option>';
            select.disabled = true;
            return;
        }
        select.disabled = false;
        select.innerHTML = templateDefaults.map(item => `<option value="${Number(item.id)}">Version ${Number(item.version)}</option>`).join('');
        if (selectedId) select.value = String(selectedId);
    }

    function handleTemplateModeChange() {
        const custom = document.getElementById('templateModeCustom').checked;
        document.getElementById('greetingSubject').readOnly = !custom;
        const controls = document.querySelectorAll(
            '#greetingTitle, #greetingFont, #greetingAlignment, #greetingTextColour, #greetingBackgroundColour, #greetingDecorativeStyle');
        controls
            .forEach(control => { control.disabled = !custom || loadedTemplateHtml; });
        const body = document.getElementById('greetingBody');
        body.setAttribute('contenteditable', custom ? 'true' : 'false');
        body.setAttribute('aria-disabled', custom ? 'false' : 'true');
        document.querySelectorAll(
            '#greetingRichTextToolbar button, #greetingPlaceholderSearch, #greetingPlaceholderTarget, #greetingPlaceholderButtons button')
            .forEach(control => { control.disabled = !custom; });
        document.getElementById('greetingHtmlBody').disabled = !custom;
        document.getElementById('saveGreetingTemplateButton').disabled = !custom;
        refreshDesignerPreview();
    }

    function updateDefaultEditor() {
        if (!document.getElementById('templateModeDefault').checked) return;
        const selected = templateDefaults.find(item => item.id === Number(document.getElementById('defaultTemplateSelect').value));
        if (!selected) return;
        document.getElementById('greetingSubject').value = selected.subject;
        loadDesignerFromHtml(selected.htmlBody);
        refreshDesignerPreview();
    }

    function loadDesignerFromHtml(html) {
        const value = html || '';
        document.getElementById('greetingHtmlBody').value = value;
        document.getElementById('greetingBody').innerHTML = sanitizeEditorMarkup(value);
        loadedTemplateHtml = Boolean(value);
        document.getElementById('greetingAdvancedSource').checked = false;
        document.getElementById('greetingSourceWrap').classList.add('d-none');
        refreshDesignerPreview();
    }

    function toggleSourceEditor() {
        const sourceMode = document.getElementById('greetingAdvancedSource').checked;
        const sourceWrap = document.getElementById('greetingSourceWrap');
        const visualEditor = document.getElementById('greetingVisualEditor');
        const source = document.getElementById('greetingHtmlBody');
        const body = document.getElementById('greetingBody');
        if (sourceMode) {
            source.value = buildDesignedHtml();
            sourceWrap.classList.remove('d-none');
            visualEditor.classList.add('d-none');
        } else {
            body.innerHTML = sanitizeEditorMarkup(source.value);
            loadedTemplateHtml = true;
            sourceWrap.classList.add('d-none');
            visualEditor.classList.remove('d-none');
        }
        handleTemplateModeChange();
        refreshDesignerPreview();
    }

    function buildDesignedHtml() {
        const body = document.getElementById('greetingBody');
        if (loadedTemplateHtml) return body.innerHTML;
        const title = document.getElementById('greetingTitle').value.trim() || 'Warm wishes';
        const font = document.getElementById('greetingFont').value;
        const align = document.getElementById('greetingAlignment').value;
        const textColour = document.getElementById('greetingTextColour').value;
        const background = document.getElementById('greetingBackgroundColour').value;
        const style = document.getElementById('greetingDecorativeStyle').value;
        const decoration = style === 'ribbon' ? '<div style="text-align:center"><strong>CELEBRATING YOU</strong></div>'
            : style === 'spark' ? '<div style="text-align:center">✦ &nbsp; ✦ &nbsp; ✦</div>'
            : style === 'botanical' ? '<div style="text-align:center">WARM WISHES</div>'
            : '';
        return `<div style="font-family:${escapeAttribute(font)};color:${escapeAttribute(textColour)};background:${escapeAttribute(background)};padding:32px;text-align:${escapeAttribute(align)}"><table role="presentation" width="100%" cellpadding="0" cellspacing="0"><tr><td>${decoration}<h2 style="font-family:${escapeAttribute(font)}">${escapeHtmlText(title)}</h2>${body.innerHTML}<p>Warm regards,<br><strong>{{organisationName}}</strong></p></td></tr></table></div>`;
    }

    function refreshDesignerPreview() {
        const custom = document.getElementById('templateModeCustom')?.checked;
        if (custom && !document.getElementById('greetingAdvancedSource').checked) {
            document.getElementById('greetingHtmlBody').value = buildDesignedHtml();
        }
        if (!selectedOccasion) return;
        window.clearTimeout(previewTimer);
        previewTimer = window.setTimeout(() => previewTemplate(), 350);
    }

    function insertPlaceholder(event) {
        const button = event.target.closest('[data-placeholder]');
        if (!button || !document.getElementById('templateModeCustom').checked) return;
        const token = button.dataset.placeholder;
        if (document.getElementById('greetingPlaceholderTarget').value === 'subject') {
            const subject = document.getElementById('greetingSubject');
            const start = subject.selectionStart == null ? subject.value.length : subject.selectionStart;
            const end = subject.selectionEnd == null ? start : subject.selectionEnd;
            subject.setRangeText(token, start, end, 'end');
            subject.focus();
        } else {
            focusBodyAtSavedSelection();
            document.execCommand('insertText', false, token);
            rememberBodySelection();
        }
        refreshDesignerPreview();
    }

    function renderPlaceholderCatalogue() {
        const search = document.getElementById('greetingPlaceholderSearch').value.trim().toLowerCase();
        const groups = placeholderGroups.map(group => ({
            name: group.name,
            variables: group.variables.filter(([key, label]) =>
                !search || `${key} ${label} ${group.name}`.toLowerCase().includes(search))
        })).filter(group => group.variables.length);
        const container = document.getElementById('greetingPlaceholderButtons');
        if (!groups.length) {
            container.textContent = 'No matching variables.';
            return;
        }
        container.innerHTML = groups.map(group => `
            <section class="greetings-variable-group">
                <h4>${escapeHtml(group.name)}</h4>
                <div class="greetings-variable-list">
                    ${group.variables.map(([key, label]) => `
                        <button type="button" class="greetings-variable-button"
                                data-placeholder="{{${escapeHtml(key)}}}"
                                aria-label="Insert ${escapeHtml(label)}">
                            <span>${escapeHtml(label)}</span>
                            <code>{{${escapeHtml(key)}}}</code>
                        </button>`).join('')}
                </div>
            </section>`).join('');
    }

    function applyRichTextCommand(event) {
        const button = event.target.closest('[data-rich-command]');
        if (!button || button.disabled) return;
        const command = button.dataset.richCommand;
        focusBodyAtSavedSelection();

        if (command === 'createLink') {
            const href = window.prompt('Enter an absolute HTTP(S), mailto, or tel link.');
            if (!href) return;
            if (!isAllowedLink(href)) {
                showFormError('greetingTemplateFormError', 'Links must use an absolute HTTP(S), mailto, or tel URL.');
                return;
            }
            document.execCommand('createLink', false, href.trim());
        } else if (command === 'insertImage') {
            const src = window.prompt('Enter an HTTPS image URL.');
            if (!src) return;
            if (!isHttpsUrl(src)) {
                showFormError('greetingTemplateFormError', 'Images must use an absolute HTTPS URL.');
                return;
            }
            insertImageNode(src);
        } else if (command === 'uploadImage') {
            openAssetPicker('INLINE_IMAGE');
            return;
        } else if (command === 'assetLibrary') {
            openAssetPicker('INLINE_IMAGE');
            return;
        } else if (command === 'insertTable') {
            document.execCommand('insertHTML', false,
                '<table role="presentation" width="100%" cellpadding="8" cellspacing="0" style="border-collapse:collapse">'
                + '<tr><td style="border:1px solid #d7dee8"><strong>Heading</strong></td><td style="border:1px solid #d7dee8">Value</td></tr>'
                + '<tr><td style="border:1px solid #d7dee8">Row</td><td style="border:1px solid #d7dee8">Content</td></tr></table>');
        } else if (command === 'insertCta') {
            const href = window.prompt('Enter the destination URL for the button.');
            if (!href) return;
            if (!isAllowedLink(href)) {
                showFormError('greetingTemplateFormError', 'Buttons must use an absolute HTTP(S), mailto, or tel URL.');
                return;
            }
            document.execCommand('insertHTML', false,
                `<p style="text-align:center;margin:24px 0"><a href="${escapeAttribute(href)}" `
                + 'style="background:#1f5fbf;color:#ffffff;padding:12px 22px;border-radius:6px;text-decoration:none;display:inline-block">'
                + 'View the celebration</a></p>');
        } else {
            document.execCommand(command, false, null);
        }
        rememberBodySelection();
        refreshDesignerPreview();
    }

    function rememberBodySelection() {
        const body = document.getElementById('greetingBody');
        const selection = window.getSelection();
        if (selection && selection.rangeCount && body.contains(selection.anchorNode)) {
            bodySelectionRange = selection.getRangeAt(0).cloneRange();
        }
    }

    function focusBodyAtSavedSelection() {
        const body = document.getElementById('greetingBody');
        body.focus();
        const selection = window.getSelection();
        if (!selection) return;
        selection.removeAllRanges();
        if (bodySelectionRange && body.contains(bodySelectionRange.commonAncestorContainer)) {
            selection.addRange(bodySelectionRange);
            return;
        }
        const range = document.createRange();
        range.selectNodeContents(body);
        range.collapse(false);
        selection.addRange(range);
    }

    function insertNodeAtBodySelection(node) {
        const selection = window.getSelection();
        if (!selection || !selection.rangeCount) return;
        const range = selection.getRangeAt(0);
        range.deleteContents();
        range.insertNode(node);
        range.setStartAfter(node);
        range.collapse(true);
        selection.removeAllRanges();
        selection.addRange(range);
    }

    function isAllowedLink(value) {
        try {
            const protocol = new URL(value.trim()).protocol.toLowerCase();
            return ['http:', 'https:', 'mailto:', 'tel:'].includes(protocol);
        } catch (error) {
            return false;
        }
    }

    function isHttpsUrl(value) {
        try {
            return new URL(value.trim()).protocol.toLowerCase() === 'https:';
        } catch (error) {
            return false;
        }
    }

    function isAllowedImageSrc(value) {
        return isHttpsUrl(value) || /^\/api\/org-admin\/greetings\/assets\/\d+\/content$/.test(value.trim());
    }

    function insertImageNode(src) {
        const image = document.createElement('img');
        image.src = src.trim();
        image.alt = window.prompt('Enter alternative text for this image.') || '';
        image.style.maxWidth = '100%';
        insertNodeAtBodySelection(image);
    }

    function sanitizeEditorMarkup(html) {
        const template = document.createElement('template');
        template.innerHTML = String(html == null ? '' : html);
        const allowedTags = new Set([
            'a', 'p', 'br', 'strong', 'b', 'em', 'i', 'u', 'ul', 'ol', 'li', 'blockquote',
            'h1', 'h2', 'h3', 'h4', 'hr', 'div', 'span', 'table', 'thead', 'tbody', 'tfoot',
            'tr', 'td', 'th', 'img'
        ]);
        const unsafeTags = new Set([
            'script', 'style', 'iframe', 'object', 'embed', 'svg', 'math', 'form', 'input',
            'button', 'textarea', 'select', 'option', 'video', 'audio', 'source', 'track',
            'link', 'meta', 'base', 'canvas', 'applet', 'frame', 'frameset', 'portal'
        ]);
        Array.from(template.content.querySelectorAll('*')).forEach(element => {
            const tag = element.localName.toLowerCase();
            if (unsafeTags.has(tag)) {
                element.remove();
                return;
            }
            if (!allowedTags.has(tag)) {
                element.replaceWith(...Array.from(element.childNodes));
                return;
            }
            Array.from(element.attributes).forEach(attribute => {
                const name = attribute.name.toLowerCase();
                const value = attribute.value;
                let allowed = name === 'title' || name === 'style';
                if (name === 'style') {
                    allowed = !/url\s*\(|expression\s*\(|@import|-moz-binding|behavior\s*:/i.test(value);
                } else if (name === 'href') {
                    allowed = tag === 'a' && isAllowedLink(value);
                } else if (name === 'src') {
                    allowed = tag === 'img' && isAllowedImageSrc(value);
                } else if (name === 'alt') {
                    allowed = tag === 'img';
                } else if (['width', 'height', 'align'].includes(name)) {
                    allowed = ['img', 'table', 'td', 'th', 'p', 'div', 'h1', 'h2', 'h3', 'h4'].includes(tag);
                } else if (['border', 'cellpadding', 'cellspacing', 'role'].includes(name)) {
                    allowed = tag === 'table';
                } else if (name === 'bgcolor') {
                    allowed = ['table', 'td', 'th'].includes(tag);
                } else if (['colspan', 'rowspan', 'valign'].includes(name)) {
                    allowed = tag === 'td' || tag === 'th';
                }
                if (!allowed || value.includes('{') || value.includes('}')) {
                    element.removeAttribute(attribute.name);
                }
            });
        });
        return template.innerHTML;
    }

    function setPreviewWidth(event) {
        document.querySelectorAll('[data-preview-width]').forEach(button => button.classList.remove('active'));
        event.target.classList.add('active');
        document.getElementById('greetingPreviewShell').className =
            `greetings-preview-shell ${event.target.dataset.previewWidth}`;
    }

    function renderTemplateGallery() {
        const category = document.getElementById('templateGalleryCategory')?.value || 'all';
        const filtered = category === 'all' ? galleryTemplates : galleryTemplates.filter(item => item.category === category);
        document.getElementById('templateGalleryGrid').innerHTML = filtered.map(template => `
            <button type="button" class="greetings-template-card ${template.className}" data-template-id="${template.id}">
                <span class="greetings-template-motif">${escapeHtml(template.motif)}</span>
                <strong>${escapeHtml(template.name)}</strong>
                <small>${escapeHtml(template.category)}</small>
            </button>`).join('');
    }

    function applyGalleryTemplate(event) {
        const card = event.target.closest('[data-template-id]');
        if (!card) return;
        document.querySelectorAll('[data-template-id]').forEach(item => item.classList.remove('is-selected'));
        card.classList.add('is-selected');
        document.getElementById('templateModeCustom').checked = true;
        const template = galleryTemplates.find(item => item.id === card.dataset.templateId);
        if (!template) return;
        loadedTemplateHtml = false;
        document.getElementById('greetingAdvancedSource').checked = false;
        document.getElementById('greetingSourceWrap').classList.add('d-none');
        document.getElementById('greetingVisualEditor').classList.remove('d-none');
        document.getElementById('greetingTitle').value = template.name;
        document.getElementById('greetingBody').innerHTML =
            '<p>Wishing you happiness and success on this special occasion.</p>';
        const palette = {
            'gallery-diwali': ['#7b2d12', '#fff4df'],
            'gallery-holi': ['#263b75', '#fff7fb'],
            'gallery-winter': ['#254d3d', '#eff7f3'],
            'gallery-birthday': ['#6d3d78', '#fff1f7'],
            'gallery-anniversary': ['#315c67', '#edf6f7'],
            'gallery-appreciation': ['#5d4a24', '#fbf7eb'],
            'gallery-achievement': ['#5a3d78', '#f6f1fb'],
            'gallery-organisation': ['#325c93', '#eff5fb']
        }[template.className] || ['#24324a', '#f4f7fb'];
        document.getElementById('greetingTextColour').value = palette[0];
        document.getElementById('greetingBackgroundColour').value = palette[1];
        handleTemplateModeChange();
        refreshDesignerPreview();
    }

    async function saveCustomTemplate() {
        if (!selectedOccasion || busy) return;
        if (!document.getElementById('templateModeCustom').checked) {
            showFormError('greetingTemplateFormError', 'Choose custom template mode before saving.');
            window.showToast('warning', 'Choose custom template mode before saving.');
            return;
        }
        const htmlBody = document.getElementById('greetingAdvancedSource').checked
            ? document.getElementById('greetingHtmlBody').value
            : buildDesignedHtml();
        await perform(async () => {
            const saved = requireResponse(await axios.put(
                `${API}/occasions/${selectedOccasion.id}/templates/audience/${currentAudience}`,
                {
                    audience: currentAudience,
                    templateMode: 'CUSTOM',
                    customSubject: document.getElementById('greetingSubject').value,
                    customHtmlBody: htmlBody
                })).data;
            mergeAudienceTemplate(saved);
            currentAttachmentIds = saved.attachmentAssetIds || [];
            renderAttachmentList();
            templateDirty = false;
            await loadOverview();
            showFormError('greetingTemplateFormError', 'Custom template saved.', 'success');
            window.showToast('success', 'Custom template saved.');
        }, error => {
            const message = errorMessage(error, 'Could not save template.');
            showFormError('greetingTemplateFormError', message);
            window.showToast('error', message);
        });
    }

    function mergeAudienceTemplate(saved) {
        if (!saved?.audience) return;
        audienceTemplates = audienceTemplates.filter(item => item.audience !== saved.audience);
        audienceTemplates.push(saved);
        if (saved.audience === currentAudience) {
            document.getElementById('greetingSubject').value =
                saved.templateMode === 'CUSTOM' ? (saved.savedCustomSubject || saved.subject || '')
                    : (saved.subject || '');
            loadDesignerFromHtml(saved.templateMode === 'CUSTOM'
                ? (saved.savedCustomHtmlBody || saved.htmlBody || '')
                : (saved.htmlBody || ''));
        }
    }

    async function selectDefaultTemplate() {
        if (!selectedOccasion) return;
        const defaultTemplateId = Number(document.getElementById('defaultTemplateSelect').value);
        if (!defaultTemplateId) {
            showFormError('greetingTemplateFormError', 'No system default is available.');
            return;
        }
        await perform(async () => {
            const saved = requireResponse(await axios.put(
                `${API}/occasions/${selectedOccasion.id}/templates/audience/${currentAudience}`,
                {
                    audience: currentAudience,
                    templateMode: 'DEFAULT',
                    defaultTemplateId
                })).data;
            mergeAudienceTemplate(saved);
            templateDirty = false;
            await loadOverview();
            showFormError('greetingTemplateFormError', 'System default restored for this audience.', 'success');
            window.showToast('success', 'System default restored for this audience.');
        }, error => showFormError('greetingTemplateFormError', errorMessage(error, 'Could not restore default.')));
    }

    async function previewTemplate() {
        if (!selectedOccasion) return;
        const htmlBody = document.getElementById('greetingAdvancedSource').checked
            ? document.getElementById('greetingHtmlBody').value
            : buildDesignedHtml();
        const subject = document.getElementById('greetingSubject').value;
        if (hasIncompletePlaceholder(subject) || hasIncompletePlaceholder(htmlBody)) {
            showFormError('greetingTemplateFormError', 'Finish typing the placeholder before previewing.');
            return;
        }
        await perform(async () => {
            const preview = requireResponse(await axios.post(`${API}/occasions/${selectedOccasion.id}/templates/preview`, {
                employeeName: document.getElementById('previewEmployeeName').value,
                subject,
                htmlBody
            })).data;
            document.getElementById('greetingPreviewSubject').textContent = preview.subject;
            document.getElementById('greetingPreviewFrame').srcdoc =
                `<!doctype html><html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><style>body{margin:0;font-family:Arial,sans-serif}</style></head><body>${preview.htmlBody}</body></html>`;
        }, error => showFormError('greetingTemplateFormError', errorMessage(error, 'Could not render preview.')));
    }

    function hasIncompletePlaceholder(value) {
        const withoutValidTokens = value.replace(/\{\{[A-Za-z][A-Za-z0-9]*\}\}/g, '');
        return withoutValidTokens.includes('{{') || withoutValidTokens.includes('}}');
    }

    function guardTemplateClose(event) {
        if (!templateDirty) return;
        event.preventDefault();
        if (window.confirm('Discard unsaved template changes?')) {
            templateDirty = false;
            templateModal.hide();
        }
    }

    function markTemplateDirty() {
        templateDirty = true;
    }

    window.addEventListener('beforeunload', event => {
        if (templateDirty) {
            event.preventDefault();
            event.returnValue = '';
        }
    });

    /* ---------------- Asset library ---------------- */

    async function loadAttachmentAssets() {
        try {
            const response = await axios.get(`${API}/assets`, { params: { type: 'ATTACHMENT' } });
            attachmentAssets = requireResponse(response).data || [];
        } catch (error) {
            attachmentAssets = [];
        }
        renderAttachmentOptions();
        renderAttachmentList();
    }

    async function openAssetPicker(mode) {
        assetMode = mode === 'ATTACHMENT' ? 'ATTACHMENT' : 'INLINE_IMAGE';
        document.getElementById('greetingAssetModalTitle').textContent =
            assetMode === 'ATTACHMENT' ? 'Attachment files' : 'Greeting images';
        document.getElementById('greetingAssetModalHelp').textContent = assetMode === 'ATTACHMENT'
            ? 'Upload a file and click it to attach it to this template.'
            : 'Upload an image or click one to insert it into the email.';
        document.getElementById('greetingAssetFile').value = '';
        document.getElementById('greetingAssetError').classList.add('d-none');
        await loadAssets();
        assetModal.show();
    }

    async function loadAssets() {
        try {
            const response = await axios.get(`${API}/assets`, { params: { type: assetMode } });
            renderAssetGrid(requireResponse(response).data || []);
        } catch (error) {
            document.getElementById('greetingAssetError').textContent =
                errorMessage(error, 'Could not load assets.');
            document.getElementById('greetingAssetError').classList.remove('d-none');
        }
    }

    function renderAssetGrid(assets) {
        const grid = document.getElementById('greetingAssetGrid');
        if (!assets.length) {
            grid.innerHTML = '<p class="text-muted">No files yet.</p>';
            return;
        }
        grid.innerHTML = assets.map(asset => `
            <figure class="greetings-asset-card" data-asset-id="${Number(asset.id)}"
                    data-asset-url="${escapeAttribute(asset.urlPath)}" tabindex="0" role="button">
                ${asset.assetType === 'INLINE_IMAGE'
                    ? `<img src="${escapeAttribute(asset.urlPath)}" alt="">`
                    : '<div class="greetings-asset-file"><i class="fa-solid fa-paperclip" aria-hidden="true"></i></div>'}
                <figcaption>
                    <span>${escapeHtml(asset.originalFilename)}</span>
                    <small>${formatFileSize(asset.sizeBytes)}</small>
                </figcaption>
                <button type="button" class="btn btn-sm btn-outline-danger greetings-asset-delete"
                        data-delete-asset="${Number(asset.id)}" aria-label="Delete ${escapeAttribute(asset.originalFilename)}">
                    <i class="fa-solid fa-trash" aria-hidden="true"></i>
                </button>
            </figure>`).join('');
    }

    async function uploadGreetingAsset() {
        const input = document.getElementById('greetingAssetFile');
        const file = input.files && input.files[0];
        if (!file) {
            showAssetError('Choose a file to upload.');
            return;
        }
        const formData = new FormData();
        formData.append('file', file);
        formData.append('type', assetMode);
        if (selectedOccasion) formData.append('occasionId', selectedOccasion.id);
        try {
            requireResponse(await axios.post(`${API}/assets`, formData));
            input.value = '';
            await loadAssets();
            if (assetMode === 'ATTACHMENT') await loadAttachmentAssets();
            window.showToast('success', 'File uploaded.');
        } catch (error) {
            showAssetError(errorMessage(error, 'Could not upload file.'));
        }
    }

    async function chooseGreetingAsset(event) {
        const deleteButton = event.target.closest('[data-delete-asset]');
        if (deleteButton) {
            if (!window.confirm('Delete this file? Templates already using it may stop rendering the image.')) return;
            try {
                requireResponse(await axios.delete(`${API}/assets/${deleteButton.dataset.deleteAsset}`));
                await loadAssets();
                await loadAttachmentAssets();
            } catch (error) {
                showAssetError(errorMessage(error, 'Could not delete file.'));
            }
            return;
        }
        const card = event.target.closest('[data-asset-id]');
        if (!card) return;
        if (assetMode === 'ATTACHMENT') {
            await addTemplateAttachmentById(Number(card.dataset.assetId));
            assetModal.hide();
            return;
        }
        assetModal.hide();
        focusBodyAtSavedSelection();
        insertImageNode(card.dataset.assetUrl);
        rememberBodySelection();
        refreshDesignerPreview();
        markTemplateDirty();
    }

    function showAssetError(message) {
        const element = document.getElementById('greetingAssetError');
        element.textContent = message;
        element.classList.remove('d-none');
    }

    function formatFileSize(bytes) {
        const value = Number(bytes) || 0;
        if (value < 1024) return `${value} B`;
        if (value < 1024 * 1024) return `${(value / 1024).toFixed(1)} KB`;
        return `${(value / (1024 * 1024)).toFixed(1)} MB`;
    }

    /* ---------------- Attachments ---------------- */

    function renderAttachmentOptions() {
        const select = document.getElementById('templateAttachmentSelect');
        const available = attachmentAssets.filter(asset => !currentAttachmentIds.includes(asset.id));
        select.innerHTML = available.length
            ? available.map(asset => `<option value="${Number(asset.id)}">${escapeHtml(asset.originalFilename)}</option>`).join('')
            : '<option value="">No unattached files</option>';
        select.disabled = !available.length;
        document.getElementById('addTemplateAttachmentButton').disabled = !available.length;
    }

    function renderAttachmentList() {
        const list = document.getElementById('templateAttachmentList');
        if (!currentAttachmentIds.length) {
            list.innerHTML = '<li class="text-muted">No attachments linked to this template.</li>';
            return;
        }
        list.innerHTML = currentAttachmentIds.map(id => {
            const asset = attachmentAssets.find(item => item.id === id);
            return `<li>
                <span><i class="fa-solid fa-paperclip me-1" aria-hidden="true"></i>${escapeHtml(asset?.originalFilename || `Asset #${id}`)}</span>
                <button type="button" class="btn btn-sm btn-link text-danger" data-remove-attachment="${Number(id)}">Remove</button>
            </li>`;
        }).join('');
        renderAttachmentOptions();
    }

    async function addTemplateAttachment() {
        const value = Number(document.getElementById('templateAttachmentSelect').value);
        if (!value) return;
        await addTemplateAttachmentById(value);
    }

    async function addTemplateAttachmentById(assetId) {
        if (!selectedOccasion) return;
        try {
            const saved = requireResponse(await axios.post(
                `${API}/occasions/${selectedOccasion.id}/templates/audience/${currentAudience}/attachments/${assetId}`)).data;
            mergeAudienceTemplate(saved);
            currentAttachmentIds = saved.attachmentAssetIds || [];
            renderAttachmentList();
            markTemplateDirty();
            window.showToast('success', 'Attachment linked.');
        } catch (error) {
            showFormError('greetingTemplateFormError', errorMessage(error, 'Could not link attachment.'));
        }
    }

    async function removeTemplateAttachment(event) {
        const button = event.target.closest('[data-remove-attachment]');
        if (!button || !selectedOccasion) return;
        try {
            const saved = requireResponse(await axios.delete(
                `${API}/occasions/${selectedOccasion.id}/templates/audience/${currentAudience}/attachments/${button.dataset.removeAttachment}`)).data;
            currentAttachmentIds = saved.attachmentAssetIds || [];
            renderAttachmentList();
            markTemplateDirty();
        } catch (error) {
            showFormError('greetingTemplateFormError', errorMessage(error, 'Could not remove attachment.'));
        }
    }

    /* ---------------- Bulk occasion import ---------------- */

    function openOccasionImport() {
        document.getElementById('occasionImportFile').value = '';
        document.getElementById('occasionImportPaste').value = '';
        document.getElementById('occasionImportRows').innerHTML = '';
        document.getElementById('occasionImportSummary').classList.add('d-none');
        document.getElementById('occasionImportError').classList.add('d-none');
        document.getElementById('occasionImportError').textContent = '';
        document.getElementById('confirmOccasionImportButton').disabled = true;
        occasionImportReady = false;
        occasionImportModal.show();
    }

    function occasionImportFormData() {
        const formData = new FormData();
        const file = document.getElementById('occasionImportFile').files[0];
        const paste = document.getElementById('occasionImportPaste').value.trim();
        if (file) formData.append('file', file);
        if (paste) formData.append('paste', paste);
        return formData;
    }

    async function previewOccasionImport() {
        const button = document.getElementById('previewOccasionImportButton');
        if (button.disabled) return;
        document.getElementById('occasionImportError').classList.add('d-none');
        document.getElementById('occasionImportError').textContent = '';
        const formData = occasionImportFormData();
        if (!formData.has('file') && !formData.has('paste')) {
            showImportError('occasionImportError', 'Choose a file or paste rows.');
            return;
        }
        button.disabled = true;
        try {
            const result = requireResponse(await axios.post(`${API}/bulk/occasions/preview`, formData)).data;
            renderOccasionImportResult(result, true);
        } catch (error) {
            showImportError('occasionImportError', errorMessage(error, 'Could not preview import.'));
        } finally {
            button.disabled = false;
        }
    }

    async function confirmOccasionImport() {
        if (!occasionImportReady) return;
        try {
            const result = requireResponse(await axios.post(
                `${API}/bulk/occasions/confirm`, occasionImportFormData())).data;
            renderOccasionImportResult(result, false);
            await loadOverview();
            await loadOccurrences();
            window.showToast('success', `Imported ${result.createdCount} occasion(s).`);
        } catch (error) {
            showImportError('occasionImportError', errorMessage(error, 'Could not import occasions.'));
        }
    }

    function renderOccasionImportResult(result, preview) {
        occasionImportReady = preview && result.validRows > 0;
        document.getElementById('confirmOccasionImportButton').disabled = !occasionImportReady;
        const summary = document.getElementById('occasionImportSummary');
        summary.classList.remove('d-none');
        summary.textContent = `${result.totalRows} rows: ${result.validRows} valid, ${result.invalidRows} invalid, `
            + `${result.skippedCount} skipped, ${result.createdCount} created, ${result.failedCount} failed.`
            + (preview ? ' Nothing has been created yet.' : '');
        document.getElementById('occasionImportRows').innerHTML = (result.results || []).map(row => `
            <tr>
                <td>${row.rowNumber}</td>
                <td>${escapeHtml(row.occasionName || '')}</td>
                <td>${escapeHtml(row.date || '')}</td>
                <td>${escapeHtml(row.recurrence || '')}</td>
                <td>${escapeHtml(row.enabled || '')}</td>
                <td>${statusBadge(row.status)}</td>
                <td>${escapeHtml(row.error || '')}</td>
            </tr>`).join('');
    }

    /* ---------------- Bulk template mapping ---------------- */

    function openTemplateMappingImport() {
        document.getElementById('templateMappingFile').value = '';
        document.getElementById('templateMappingZip').value = '';
        document.getElementById('templateMappingRows').innerHTML = '';
        document.getElementById('templateMappingSummary').classList.add('d-none');
        document.getElementById('templateMappingError').classList.add('d-none');
        document.getElementById('confirmTemplateMappingButton').disabled = true;
        mappingImportReady = false;
        templateMappingModal.show();
    }

    function templateMappingFormData() {
        const formData = new FormData();
        const mapping = document.getElementById('templateMappingFile').files[0];
        const zip = document.getElementById('templateMappingZip').files[0];
        if (mapping) formData.append('mappingFile', mapping);
        if (zip) formData.append('zipFile', zip);
        return formData;
    }

    async function previewTemplateMapping() {
        const formData = templateMappingFormData();
        if (!formData.has('mappingFile')) {
            showImportError('templateMappingError', 'Choose a CSV or XLSX mapping file.');
            return;
        }
        try {
            const result = requireResponse(await axios.post(
                `${API}/bulk/templates/mapping/preview`, formData)).data;
            renderMappingResult(result, true);
        } catch (error) {
            showImportError('templateMappingError', errorMessage(error, 'Could not preview mapping.'));
        }
    }

    async function confirmTemplateMapping() {
        if (!mappingImportReady) return;
        const formData = templateMappingFormData();
        formData.append('replace', 'true');
        try {
            const result = requireResponse(await axios.post(
                `${API}/bulk/templates/mapping/import`, formData)).data;
            renderMappingResult(result, false);
            await refreshAudienceTemplates();
            window.showToast('success', `Imported ${result.createdCount} template(s).`);
        } catch (error) {
            showImportError('templateMappingError', errorMessage(error, 'Could not import templates.'));
        }
    }

    function renderMappingResult(result, preview) {
        mappingImportReady = preview && (result.createdCount + result.skippedCount) > 0
            && result.failedCount < result.totalRows;
        const eligible = result.results.filter(row => row.status === 'VALID' || row.status === 'REPLACEMENT_REQUIRED')
            .length;
        mappingImportReady = preview && eligible > 0;
        document.getElementById('confirmTemplateMappingButton').disabled = !mappingImportReady;
        const summary = document.getElementById('templateMappingSummary');
        summary.classList.remove('d-none');
        summary.textContent = `${result.totalRows} rows: ${result.createdCount} created, `
            + `${result.skippedCount} skipped, ${result.failedCount} invalid.`
            + (preview ? ' Nothing has been saved yet.' : '')
            + (!preview && result.createdCount ? ' Templates updated.' : '');
        document.getElementById('templateMappingRows').innerHTML = (result.results || []).map(row => `
            <tr>
                <td>${row.rowNumber}</td>
                <td>${escapeHtml(row.occasionKey || '')}</td>
                <td>${escapeHtml(row.audience || '')}</td>
                <td>${escapeHtml(row.htmlFile || '')}</td>
                <td>${statusBadge(row.status)}</td>
                <td>${escapeHtml(row.error || '')}</td>
            </tr>`).join('');
        if (preview && result.replacementRequired) {
            summary.textContent += ' Existing templates will be replaced when you confirm.';
        }
    }

    /* ---------------- Single template import ---------------- */

    async function previewTemplateImport() {
        if (!selectedOccasion) return;
        const formData = templateImportFormData(false);
        if (!formData.has('htmlFile') && !formData.has('zipFile') && !formData.has('paste')) {
            showFormError('greetingTemplateFormError', 'Choose an HTML file, a ZIP, or paste HTML.');
            return;
        }
        try {
            const result = requireResponse(await axios.post(`${API}/bulk/templates/preview`, formData)).data;
            const status = document.getElementById('templateImportStatus');
            status.textContent = `${result.totalRows} row(s): ${result.createdCount} created, `
                + `${result.skippedCount} skipped, ${result.failedCount} invalid.`
                + (result.replacementRequired ? ' Existing template will be replaced on import.' : '');
            if (result.htmlPreview) {
                const frame = document.getElementById('templateImportPreview');
                frame.classList.remove('d-none');
                frame.srcdoc = `<!doctype html><html><head><meta charset="utf-8"></head><body>${result.htmlPreview}</body></html>`;
            }
        } catch (error) {
            showFormError('greetingTemplateFormError', errorMessage(error, 'Could not preview import.'));
        }
    }

    async function confirmTemplateImport() {
        if (!selectedOccasion) return;
        if (!window.confirm('Import this template for ' + currentAudience + '? An existing template for this audience will be replaced.')) {
            return;
        }
        try {
            const result = requireResponse(await axios.post(`${API}/bulk/templates/import`,
                templateImportFormData(true))).data;
            const status = document.getElementById('templateImportStatus');
            status.textContent = `${result.createdCount} created, ${result.skippedCount} skipped, `
                + `${result.failedCount} invalid.`;
            await refreshAudienceTemplates();
            if (result.createdCount) {
                window.showToast('success', 'Template imported.');
                document.getElementById('templateImportPreview').classList.add('d-none');
            }
        } catch (error) {
            showFormError('greetingTemplateFormError', errorMessage(error, 'Could not import template.'));
        }
    }

    function templateImportFormData(replace) {
        const formData = new FormData();
        const htmlFile = document.getElementById('templateImportHtmlFile').files[0];
        const zipFile = document.getElementById('templateImportZipFile').files[0];
        const paste = document.getElementById('templateImportHtmlPaste').value;
        if (htmlFile) formData.append('htmlFile', htmlFile);
        if (zipFile) formData.append('zipFile', zipFile);
        if (paste.trim()) formData.append('paste', paste);
        formData.append('occasionId', selectedOccasion.id);
        formData.append('audience', currentAudience);
        formData.append('subject', document.getElementById('greetingSubject').value.trim());
        formData.append('replace', replace ? 'true' : 'false');
        return formData;
    }

    async function refreshAudienceTemplates() {
        if (!selectedOccasion) return;
        try {
            audienceTemplates = requireResponse(await axios.get(
                `${API}/occasions/${selectedOccasion.id}/templates/audiences`)).data || [];
            applyAudienceTemplate();
            templateDirty = false;
        } catch (error) {
            // Keep the current editor content if refresh fails.
        }
    }

    function statusBadge(status) {
        const tone = status === 'VALID' || status === 'CREATED' ? 'success'
            : status === 'SKIPPED' || status === 'REPLACEMENT_REQUIRED' ? 'warning' : 'danger';
        return `<span class="badge text-bg-${tone}">${escapeHtml(status || 'INVALID')}</span>`;
    }

    function showImportError(id, message) {
        const element = document.getElementById(id);
        element.textContent = message;
        element.classList.remove('d-none');
    }

    async function perform(action, onError) {
    if (busy) return;
    setBusy(true);
    clearPageError();
    try {
        await action();
    } catch (error) {
        if (onError) {
            onError(error);
        } else {
            const message = errorMessage(error, 'The request could not be completed.');
            showPageError(message);
            window.showToast('error', message);
        }
    } finally {
        setBusy(false);
    }
}

    async function loadEmployeeOccasions() {
        const body = document.getElementById('employeeOccasionsBody');
        try {
            const response = await axios.get(`${API}/employee-occasions`);
            employeeOccasions = requireResponse(response).data || [];
            renderEmployeeOccasions();
        } catch (error) {
            body.innerHTML = `<tr><td colspan="9" class="text-danger">${escapeHtml(errorMessage(error, 'Could not load employee occasions.'))}</td></tr>`;
        }
    }

    function renderEmployeeOccasions() {
        const body = document.getElementById('employeeOccasionsBody');
        const empty = document.getElementById('employeeOccasionsEmpty');
        const search = (document.getElementById('employeeOccasionSearch')?.value || '').trim().toLowerCase();
        const occasionFilter = document.getElementById('employeeOccasionFilter')?.value || 'all';
        const issueFilter = document.getElementById('employeeOccasionIssueFilter')?.value || 'all';
        const verificationFilter = document.getElementById('employeeOccasionVerificationFilter')?.value || 'all';
        const rows = employeeOccasions.filter(row => {
            const matchesSearch = !search
                || `${row.employeeName || ''} ${row.employeeCode || ''}`.toLowerCase().includes(search);
            const matchesOccasion = occasionFilter === 'all' || row.occasionKey === occasionFilter;
            const matchesIssue = issueFilter === 'all' || row.issue === issueFilter;
            const matchesVerification = verificationFilter === 'all'
                || row.verificationStatus === verificationFilter;
            return matchesSearch && matchesOccasion && matchesIssue && matchesVerification;
        });
        const sort = document.getElementById('employeeOccasionSort')?.value || 'name';
        const compareText = (left, right) => String(left || '').localeCompare(String(right || ''), undefined, { sensitivity: 'base' });
        const compareDate = (left, right) => {
            if (!left && !right) return 0;
            if (!left) return 1;
            if (!right) return -1;
            return String(left).localeCompare(String(right));
        };
        rows.sort((left, right) => {
            if (sort === 'occasion') return compareText(left.occasionName, right.occasionName) || compareText(left.employeeName, right.employeeName);
            if (sort === 'official') return compareDate(left.officialDate, right.officialDate) || compareText(left.employeeName, right.employeeName);
            if (sort === 'next') return compareDate(left.nextOccurrenceDate, right.nextOccurrenceDate) || compareText(left.employeeName, right.employeeName);
            return compareText(left.employeeName, right.employeeName) || compareText(left.occasionName, right.occasionName);
        });
        empty.classList.toggle('d-none', rows.length > 0);
        if (!rows.length) {
            body.innerHTML = '';
            return;
        }
        body.innerHTML = rows.map(row => {
            const next = row.nextOccurrenceDate
                ? `${formatDateOnly(row.nextOccurrenceDate)} <span class="small text-muted">${escapeHtml(row.nextOccurrenceStatus || '')}</span>`
                : '<span class="text-muted">Not scheduled</span>';
            const issue = row.issue
                ? `<span class="badge text-bg-warning">${escapeHtml(employeeOccasionIssueLabel(row.issue))}</span>`
                : '<span class="badge text-bg-light">Clear</span>';
            return `
                <tr>
                    <td>
                        <strong>${escapeHtml(row.employeeName || row.employeeCode)}</strong>
                        <div class="small text-muted">${escapeHtml(row.employeeCode || '')}</div>
                    </td>
                    <td>${escapeHtml(row.occasionName || row.occasionKey)}</td>
                    <td>${row.officialDate ? escapeHtml(formatDateOnly(row.officialDate)) : '<span class="text-muted">Missing</span>'}</td>
                    <td>${row.effectiveDate ? escapeHtml(formatDateOnly(row.effectiveDate)) : '<span class="text-muted">Missing</span>'}
                        ${row.overrideDate ? '<div class="small text-muted">Override</div>' : ''}</td>
                    <td>${escapeHtml(employeeOccasionAccuracyLabel(row.dateAccuracy))}</td>
                    <td>${escapeHtml(employeeOccasionVerificationLabel(row.verificationStatus))}</td>
                    <td>${next}</td>
                    <td>${issue}</td>
                    <td class="text-end">
                        <button type="button" class="btn btn-sm btn-outline-secondary" data-action="review"
                                data-employee="${Number(row.employeeId)}" data-occasion="${escapeAttribute(row.occasionKey)}">Review</button>
                        <button type="button" class="btn btn-sm btn-outline-primary" data-action="override"
                                data-employee="${Number(row.employeeId)}" data-occasion="${escapeAttribute(row.occasionKey)}">Override</button>
                        ${row.overrideDate ? `<button type="button" class="btn btn-sm btn-outline-danger" data-action="remove-override"
                                data-employee="${Number(row.employeeId)}" data-occasion="${escapeAttribute(row.occasionKey)}">Remove override</button>` : ''}
                    </td>
                </tr>`;
        }).join('');
    }

    function handleEmployeeOccasionAction(event) {
        const button = event.target.closest('[data-action]');
        // Review and override only open local modals; they must stay usable while
        // background page loads are still finishing. Async actions guard in perform().
        if (!button) return;
        const employeeId = Number(button.dataset.employee);
        const occasionKey = button.dataset.occasion;
        const row = employeeOccasions.find(item => item.employeeId === employeeId
            && item.occasionKey === occasionKey);
        if (!row) return;
        if (button.dataset.action === 'review') {
            openEmployeeOccasionConfig(row);
        } else if (button.dataset.action === 'override') {
            openEmployeeOccasionOverride(row);
        } else if (button.dataset.action === 'remove-override') {
            // The handler resolves the row from the current selection; keep it in
            // sync so the row-level button is not a silent no-op.
            selectedEmployeeOccasion = row;
            removeEmployeeOccasionOverride(row);
        }
    }

    async function configureEmployeeOccasions() {
        await perform(async () => {
            const result = requireResponse(await axios.post(`${API}/employee-occasions/configure`)).data;
            const summary = document.getElementById('employeeOccasionSummary');
            summary.className = 'alert alert-info';
            summary.textContent = `${result.employees} employees reviewed, ${result.configurationsCreated} configurations created, `
                + `${result.configurationsExisting} already existed, ${result.skippedMissingSourceDate} skipped for missing dates, `
                + `${result.skippedOccasionMissing} skipped because the occasion is not configured, `
                + `${result.schedulesCreated} future dates created and ${result.schedulesUpdated} updated.`;
            await loadEmployeeOccasions();
        });
    }

    async function reconcileEmployeeOccasions() {
        await perform(async () => {
            const count = requireResponse(await axios.post(`${API}/employee-occasions/reconcile`)).data;
            const summary = document.getElementById('employeeOccasionSummary');
            summary.className = 'alert alert-success';
            summary.textContent = `${count} employee occasion${count === 1 ? '' : 's'} reconciled. Sent and in-progress deliveries were left untouched.`;
            await loadEmployeeOccasions();
        });
    }

    function openEmployeeOccasionConfig(row) {
        selectedEmployeeOccasion = row;
        clearFormError('employeeOccasionConfigError');
        document.getElementById('employeeOccasionConfigWho').textContent =
            `${row.employeeName} (${row.employeeCode}) - ${row.occasionName}`;
        document.getElementById('employeeOccasionOfficialDate').value = row.officialDate || '';
        document.getElementById('employeeOccasionAccuracy').value = row.dateAccuracy || 'FULL_DATE';
        document.getElementById('employeeOccasionVerification').value = row.verificationStatus || 'UNVERIFIED';
        document.getElementById('employeeOccasionEnabled').checked = row.enabled === true;
        updateEmployeeOccasionVerificationOptions();
        employeeOccasionConfigModal.show();
    }

    async function saveEmployeeOccasionConfig(event) {
        event.preventDefault();
        if (!selectedEmployeeOccasion) return;
        clearFormError('employeeOccasionConfigError');
        const row = selectedEmployeeOccasion;
        const officialDate = document.getElementById('employeeOccasionOfficialDate').value;
        await perform(async () => {
            if (officialDate && officialDate !== row.officialDate) {
                requireResponse(await axios.put(
                    `${API}/employee-occasions/${row.employeeId}/${encodeURIComponent(row.occasionKey)}/official-date`,
                    { date: officialDate }));
            }
            requireResponse(await axios.patch(
                `${API}/employee-occasions/${row.employeeId}/${encodeURIComponent(row.occasionKey)}`, {
                    dateAccuracy: document.getElementById('employeeOccasionAccuracy').value,
                    verificationStatus: document.getElementById('employeeOccasionVerification').value,
                    enabled: document.getElementById('employeeOccasionEnabled').checked
                }));
            employeeOccasionConfigModal.hide();
            await loadEmployeeOccasions();
            showPageSuccess('Employee occasion review saved.');
        }, error => showFormError('employeeOccasionConfigError',
            errorMessage(error, 'Could not save the employee occasion review.')));
    }

    function updateEmployeeOccasionVerificationOptions() {
        const accuracy = document.getElementById('employeeOccasionAccuracy').value;
        const verification = document.getElementById('employeeOccasionVerification');
        if (accuracy === 'FULL_DATE' && verification.value === 'DAY_MONTH_CONFIRMED') {
            verification.value = 'UNVERIFIED';
        }
        Array.from(verification.options).forEach(option => {
            option.disabled = accuracy === 'FULL_DATE' && option.value === 'DAY_MONTH_CONFIRMED';
        });
    }

    function openEmployeeOccasionOverride(row) {
        selectedEmployeeOccasion = row;
        clearFormError('employeeOccasionOverrideError');
        document.getElementById('employeeOccasionOverrideWho').textContent =
            `${row.employeeName} (${row.employeeCode}) - ${row.occasionName}`;
        document.getElementById('employeeOccasionOverrideDate').value =
            row.overrideDate || row.effectiveDate || row.officialDate || '';
        document.getElementById('employeeOccasionOverrideReason').value = row.overrideReason || '';
        document.getElementById('removeEmployeeOccasionOverrideButton').disabled = !row.overrideDate;
        employeeOccasionOverrideModal.show();
    }

    async function saveEmployeeOccasionOverride(event) {
        event.preventDefault();
        if (!selectedEmployeeOccasion) return;
        clearFormError('employeeOccasionOverrideError');
        const row = selectedEmployeeOccasion;
        await perform(async () => {
            requireResponse(await axios.put(
                `${API}/employee-occasions/${row.employeeId}/${encodeURIComponent(row.occasionKey)}/override`, {
                    date: document.getElementById('employeeOccasionOverrideDate').value,
                    reason: document.getElementById('employeeOccasionOverrideReason').value
                }));
            employeeOccasionOverrideModal.hide();
            await loadEmployeeOccasions();
            showPageSuccess('Celebration-date override saved. The official employee record was not changed.');
        }, error => showFormError('employeeOccasionOverrideError',
            errorMessage(error, 'Could not save the celebration-date override.')));
    }

    async function removeEmployeeOccasionOverride(event) {
        if (event && event.target && event.target.dataset.action !== 'remove-override') event.preventDefault();
        const row = event && event.target && event.target.dataset.action === 'remove-override'
            ? employeeOccasions.find(item => item.employeeId === Number(event.target.dataset.employee)
                && item.occasionKey === event.target.dataset.occasion)
            : selectedEmployeeOccasion;
        if (!row || !row.overrideDate) return;
        if (!window.confirm('Remove the celebration-date override and return to the current employee source date?')) return;
        await perform(async () => {
            requireResponse(await axios.delete(
                `${API}/employee-occasions/${row.employeeId}/${encodeURIComponent(row.occasionKey)}/override`));
            employeeOccasionOverrideModal.hide();
            employeeOccasionConfigModal.hide();
            await loadEmployeeOccasions();
            showPageSuccess('Override removed. Future greetings now use the current employee date.');
        }, error => showFormError('employeeOccasionOverrideError',
            errorMessage(error, 'Could not remove the celebration-date override.')));
    }

    function openEmployeeOccasionBulk() {
        employeeOccasionBulkReady = false;
        document.getElementById('employeeOccasionBulkRows').innerHTML = '';
        document.getElementById('employeeOccasionBulkSummary').classList.add('d-none');
        document.getElementById('employeeOccasionBulkError').classList.add('d-none');
        document.getElementById('confirmEmployeeOccasionBulkButton').disabled = true;
        employeeOccasionBulkModal.show();
    }

    function employeeOccasionBulkFormData() {
        const formData = new FormData();
        const file = document.getElementById('employeeOccasionBulkFile').files[0];
        const paste = document.getElementById('employeeOccasionBulkPaste').value.trim();
        if (file) formData.append('file', file);
        if (paste) formData.append('paste', paste);
        if (!file && !paste) throw new Error('Choose a CSV/XLSX file or paste rows.');
        return formData;
    }

    async function previewEmployeeOccasionBulk() {
        const error = document.getElementById('employeeOccasionBulkError');
        error.classList.add('d-none');
        await perform(async () => {
            const result = requireResponse(await axios.post(
                `${API}/employee-occasions/bulk/preview`, employeeOccasionBulkFormData())).data;
            renderEmployeeOccasionBulk(result);
            employeeOccasionBulkReady = result.validRows > 0;
            document.getElementById('confirmEmployeeOccasionBulkButton').disabled = !employeeOccasionBulkReady;
        }, exception => {
            error.textContent = errorMessage(exception, 'Could not preview bulk corrections.');
            error.classList.remove('d-none');
        });
    }

    async function confirmEmployeeOccasionBulk() {
        if (!employeeOccasionBulkReady) return;
        const error = document.getElementById('employeeOccasionBulkError');
        error.classList.add('d-none');
        await perform(async () => {
            const result = requireResponse(await axios.post(
                `${API}/employee-occasions/bulk/confirm`, employeeOccasionBulkFormData())).data;
            renderEmployeeOccasionBulk(result);
            employeeOccasionBulkReady = false;
            document.getElementById('confirmEmployeeOccasionBulkButton').disabled = true;
            const summary = document.getElementById('employeeOccasionBulkSummary');
            summary.className = 'alert alert-success mt-3';
            summary.textContent = `${result.appliedRows} correction rows applied and ${result.failedRows} failed.`;
            await loadEmployeeOccasions();
        }, exception => {
            error.textContent = errorMessage(exception, 'Could not apply bulk corrections.');
            error.classList.remove('d-none');
        });
    }

    function renderEmployeeOccasionBulk(result) {
        const summary = document.getElementById('employeeOccasionBulkSummary');
        summary.className = 'alert alert-info mt-3';
        summary.textContent = `${result.validRows} valid, ${result.rejectedRows} rejected, `
            + `${result.appliedRows} applied, ${result.failedRows} failed out of ${result.totalRows} rows.`;
        document.getElementById('employeeOccasionBulkRows').innerHTML = (result.rows || []).map(row => `
            <tr class="${row.status === 'VALID' || row.status === 'APPLIED' ? '' : 'table-warning'}">
                <td>${Number(row.rowNumber)}</td>
                <td>${escapeHtml(row.employeeCode || '')}<div class="small text-muted">${escapeHtml(row.employeeName || '')}</div></td>
                <td>${escapeHtml(row.occasionKey || '')}</td>
                <td>${escapeHtml(row.applyTo || '')}</td>
                <td>${row.currentDate ? escapeHtml(formatDateOnly(row.currentDate)) : ''}</td>
                <td>${row.newDate ? escapeHtml(formatDateOnly(row.newDate)) : escapeHtml(row.dateValue || '')}</td>
                <td>${escapeHtml(row.status || '')}</td>
                <td>${escapeHtml(row.message || '')}</td>
            </tr>`).join('');
    }

    function employeeOccasionAccuracyLabel(value) {
        return value === 'DAY_MONTH_ONLY' ? 'Day and month only' : 'Full date';
    }

    function employeeOccasionVerificationLabel(value) {
        switch (value) {
            case 'VERIFIED': return 'Verified';
            case 'NEEDS_CORRECTION': return 'Needs correction';
            case 'DAY_MONTH_CONFIRMED': return 'Day and month confirmed';
            default: return 'Unverified';
        }
    }

    function employeeOccasionIssueLabel(value) {
        switch (value) {
            case 'MISSING_DATE_OF_BIRTH': return 'Missing birth date';
            case 'MISSING_JOINING_DATE': return 'Missing joining date';
            case 'UNVERIFIED_DATE_OF_BIRTH': return 'Unverified birth date';
            case 'NEEDS_CORRECTION': return 'Needs correction';
            case 'OCCASION_DISABLED': return 'Occasion disabled';
            case 'OCCASION_NOT_CONFIGURED': return 'Occasion not configured';
            default: return value || '';
        }
    }

    function formatDateOnly(value) {
        if (!value) return '';
        const datePart = String(value).slice(0, 10);
        const date = new Date(`${datePart}T00:00:00`);
        return Number.isNaN(date.getTime()) ? datePart : date.toLocaleDateString(undefined, {
            year: 'numeric', month: 'short', day: 'numeric'
        });
    }

    function setBusy(value) {
        busy = value;
        root.setAttribute('aria-busy', value ? 'true' : 'false');
    }

    function requireResponse(response) {
        if (!response?.data || response.data.success !== true) {
            throw new Error(response?.data?.message || 'The request could not be completed.');
        }
        return response.data;
    }

    function errorMessage(error, fallback) {
        return error?.response?.data?.message || error?.message || fallback;
    }

    function showPageError(message) {
        pageError.textContent = message;
        pageError.className = 'alert alert-danger';
    }

    function showPageSuccess(message) {
        pageError.textContent = message;
        pageError.className = 'alert alert-success';
    }

    function clearPageError() {
        pageError.textContent = '';
        pageError.className = 'alert alert-danger d-none';
    }

    function showFormError(id, message, tone) {
        const element = document.getElementById(id);
        element.textContent = message;
        element.className = `alert ${tone === 'success' ? 'alert-success' : 'alert-danger'}`;
    }

    function clearFormError(id) {
        const element = document.getElementById(id);
        element.textContent = '';
        element.className = 'alert alert-danger d-none';
    }

    function formatPattern(occasion) {
        if (occasion.recurrenceType === 'FIXED_DATE') {
            return occasion.fixedDate ? new Date(`${occasion.fixedDate}T00:00:00`).toLocaleDateString() : 'One-time date';
        }
        if (occasion.recurrenceType === 'ANNUAL_DATE') {
            const month = Number(occasion.annualMonth);
            const day = Number(occasion.annualDay);
            return month && day ? `${new Date(2000, month - 1, day).toLocaleDateString(undefined, { month: 'long', day: 'numeric' })} each year` : 'Annual date';
        }
        return 'Variable annual date';
    }

    function formatLocalDateTime(value) {
        if (!value) return 'Not scheduled';
        const date = new Date(value);
        return Number.isNaN(date.getTime()) ? value.replace('T', ' ') : date.toLocaleString();
    }

    function toDateTimeLocal(value) {
        if (!value) return '';
        return value.slice(0, 16);
    }

    function templateLabel(mode) {
        if (mode === 'CUSTOM') return 'Organisation custom';
        if (mode === 'DEFAULT') return 'System default';
        return 'Not selected';
    }

    function numberOrNull(id) {
        const value = document.getElementById(id).value;
        return value ? Number(value) : null;
    }

    function defaultTimezone() {
        try { return Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'; }
        catch (error) { return 'UTC'; }
    }

    function escapeHtml(value) {
        return escapeHtmlText(value);
    }

    function escapeHtmlText(value) {
        return String(value == null ? '' : value)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    function escapeAttribute(value) {
        return escapeHtmlText(value).replace(/[`]/g, '');
    }
})();
