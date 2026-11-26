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
                ['employeeName', 'Full name'],
                ['firstName', 'First name'],
                ['lastName', 'Last name'],
                ['employeeCode', 'Employee code'],
                ['employeeEmail', 'Work email'],
                ['departmentName', 'Department'],
                ['designationName', 'Job title'],
                ['managerName', 'Manager name'],
                ['joiningDate', 'Date of joining'],
                ['yearsOfService', 'Years of service']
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
        await Promise.all([loadSmtpStatus(), loadOverview(), loadOccurrences()]);
        renderTemplateGallery();
        renderPlaceholderCatalogue();
    }

    function bindEvents() {
        document.getElementById('createGreetingButton').addEventListener('click', () => openOccasionEditor());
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
        clearFormError('greetingTemplateFormError');
        try {
            const [defaultsResponse, selectionResponse] = await Promise.all([
                axios.get(`${API}/occasions/${occasion.id}/templates/defaults`),
                axios.get(`${API}/occasions/${occasion.id}/templates/selection`)
            ]);
            templateDefaults = requireResponse(defaultsResponse).data || [];
            templateSelection = requireResponse(selectionResponse).data;
            renderDefaultOptions(templateSelection.defaultTemplateId);
            const isCustom = templateSelection.mode === 'CUSTOM';
            document.getElementById(isCustom ? 'templateModeCustom' : 'templateModeDefault').checked = true;
            document.getElementById('greetingSubject').value = isCustom
                ? (templateSelection.savedCustomSubject || templateSelection.subject || '')
                : (templateSelection.subject || '');
            loadDesignerFromHtml(isCustom
                ? (templateSelection.savedCustomHtmlBody || templateSelection.htmlBody || '')
                : (templateSelection.htmlBody || ''));
            handleTemplateModeChange();
            templateModal.show();
        } catch (error) {
            showPageError(errorMessage(error, 'Could not load greeting templates.'));
        }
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
            const image = document.createElement('img');
            image.src = src.trim();
            image.alt = window.prompt('Enter alternative text for this image.') || '';
            insertNodeAtBodySelection(image);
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
                    allowed = tag === 'img' && isHttpsUrl(value);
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
        await axios.put(`${API}/occasions/${selectedOccasion.id}/templates/custom`, {
            subject: document.getElementById('greetingSubject').value,
            htmlBody
        }).then(requireResponse);
        await loadOverview();
        showFormError('greetingTemplateFormError', 'Custom template saved.', 'success');
        window.showToast('success', 'Custom template saved.');
    }, error => {
        const message = errorMessage(error, 'Could not save template.');
        showFormError('greetingTemplateFormError', message);
        window.showToast('error', message);
    });
}
    

    async function selectDefaultTemplate() {
        if (!selectedOccasion) return;
        const defaultTemplateId = Number(document.getElementById('defaultTemplateSelect').value);
        if (!defaultTemplateId) {
            showFormError('greetingTemplateFormError', 'No system default is available.');
            return;
        }
        await perform(async () => {
            await axios.put(`${API}/occasions/${selectedOccasion.id}/templates/default`, { defaultTemplateId }).then(requireResponse);
            const selection = requireResponse(await axios.get(`${API}/occasions/${selectedOccasion.id}/templates/selection`)).data;
            templateSelection = selection;
            document.getElementById('templateModeDefault').checked = true;
            document.getElementById('greetingSubject').value = selection.subject;
            loadDesignerFromHtml(selection.htmlBody);
            handleTemplateModeChange();
            await loadOverview();
            showFormError('greetingTemplateFormError', 'System default restored. Saved custom content was preserved.', 'success');
            window.showToast('success', 'System default restored. Saved custom content was preserved.');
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
