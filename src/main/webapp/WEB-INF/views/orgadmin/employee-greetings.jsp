<section class="greetings-page" id="employeeGreetingsPage" aria-labelledby="greetingsTitle">
    <header class="greetings-header">
        <div>
            <h1 id="greetingsTitle">Employee Greetings</h1>
            <p>Manage organisation occasions, approved templates and planned send dates. No email is sent from this page.</p>
        </div>
        <div class="d-flex flex-wrap gap-2">
            <a class="btn btn-outline-secondary" id="greetingsSetupGuideButton"
               href="${pageContext.request.contextPath}/org/employee-greetings/setup-guide">
                <i class="fa-solid fa-circle-question me-2" aria-hidden="true"></i>Setup guide
            </a>
            <button type="button" class="btn btn-outline-primary" id="importOccasionsButton">
                <i class="fa-solid fa-file-import me-2" aria-hidden="true"></i>Import occasions
            </button>
            <button type="button" class="btn btn-outline-primary" id="importTemplatesButton">
                <i class="fa-solid fa-envelopes-bulk me-2" aria-hidden="true"></i>Bulk template import
            </button>
            <button type="button" class="btn btn-primary" id="createGreetingButton">
                <i class="fa-solid fa-plus me-2" aria-hidden="true"></i>Create occasion
            </button>
        </div>
    </header>

    <div id="greetingSmtpNotice" class="alert d-none" role="status" aria-live="polite"></div>
    <div id="greetingPageError" class="alert alert-danger d-none" role="alert"></div>

    <section class="greetings-dashboard" aria-label="Greeting overview">
        <article class="greetings-metric"><span>Total occasions</span><strong id="metricTotalOccasions">0</strong></article>
        <article class="greetings-metric"><span>Enabled</span><strong id="metricEnabledOccasions">0</strong></article>
        <article class="greetings-metric"><span>Upcoming</span><strong id="metricUpcomingOccasions">0</strong></article>
        <article class="greetings-metric"><span>Custom templates</span><strong id="metricCustomTemplates">0</strong></article>
        <article class="greetings-metric greetings-metric-attention"><span>Needs attention</span><strong id="metricAttentionOccasions">0</strong></article>
    </section>

    <section class="greetings-section" aria-labelledby="organisationOccasionsTitle">
        <div class="greetings-section-heading">
            <h2 id="organisationOccasionsTitle">Your occasions</h2>
            <p>Enablement saves settings only. It does not send a greeting.</p>
        </div>
        <div class="greetings-toolbar">
            <div>
                <label for="occasionSearch" class="visually-hidden">Search occasions</label>
                <input id="occasionSearch" class="form-control" type="search" placeholder="Search occasions">
            </div>
            <div>
                <label for="occasionStatusFilter" class="visually-hidden">Filter occasion status</label>
                <select id="occasionStatusFilter" class="form-select">
                    <option value="all">All occasions</option>
                    <option value="enabled">Enabled</option>
                    <option value="disabled">Disabled</option>
                    <option value="custom">Custom templates</option>
                </select>
            </div>
        </div>
        <div id="organisationOccasionsBody" class="greetings-card-grid" aria-live="polite">
            <div class="greetings-skeleton" aria-label="Loading occasions"></div>
        </div>
        <div id="organisationOccasionsEmpty" class="greetings-empty d-none">
            <h3>No occasions configured</h3>
            <p>Add a system occasion or create one for your organisation.</p>
        </div>
    </section>

    <section class="greetings-section" aria-labelledby="systemOccasionsTitle">
        <div class="greetings-section-heading">
            <h2 id="systemOccasionsTitle">System occasions</h2>
            <p>Add a system occasion to configure its schedule for your organisation.</p>
        </div>
        <div class="table-responsive greetings-table-wrap">
            <table class="table align-middle mb-0">
                <thead>
                    <tr>
                        <th scope="col">Occasion</th>
                        <th scope="col">Default date pattern</th>
                        <th scope="col">Availability</th>
                        <th scope="col"><span class="visually-hidden">Actions</span></th>
                    </tr>
                </thead>
                <tbody id="systemOccasionsBody">
                    <tr><td colspan="4"><div class="greetings-skeleton" aria-label="Loading system occasions"></div></td></tr>
                </tbody>
            </table>
        </div>
    </section>

    <section class="greetings-section" aria-labelledby="plannedOccurrencesTitle">
        <div class="greetings-section-heading">
            <h2 id="plannedOccurrencesTitle">Planned dates</h2>
            <p>Dates are stored in the occasion timezone and converted to UTC for future scheduling.</p>
        </div>
        <div class="table-responsive greetings-table-wrap">
            <table class="table align-middle mb-0">
                <thead>
                    <tr>
                        <th scope="col">Occasion</th>
                        <th scope="col">Local date and time</th>
                        <th scope="col">Timezone</th>
                        <th scope="col">Status</th>
                    </tr>
                </thead>
                <tbody id="greetingOccurrencesBody">
                    <tr><td colspan="4" class="text-muted">Loading planned dates...</td></tr>
                </tbody>
            </table>
        </div>
        <div id="greetingOccurrencesEmpty" class="greetings-empty d-none">
            <p>No planned dates yet.</p>
        </div>
    </section>

    <section class="greetings-section" aria-labelledby="employeeOccasionsTitle">
        <div class="greetings-section-heading">
            <div>
                <h2 id="employeeOccasionsTitle">Employee occasions</h2>
                <p>Birthdays and work anniversaries use the official employee date unless a celebration-date override is saved.</p>
            </div>
            <div class="d-flex flex-wrap gap-2">
                <button type="button" class="btn btn-outline-secondary" id="reconcileEmployeeOccasionsButton">Sync future dates</button>
                <button type="button" class="btn btn-outline-primary" id="bulkEmployeeOccasionButton">Bulk corrections</button>
                <button type="button" class="btn btn-primary" id="configureEmployeeOccasionsButton">Configure for all employees</button>
            </div>
        </div>
        <div id="employeeOccasionSummary" class="alert alert-info d-none" role="status" aria-live="polite"></div>
        <div class="greetings-toolbar">
            <div>
                <label for="employeeOccasionSearch" class="visually-hidden">Search employees</label>
                <input id="employeeOccasionSearch" class="form-control" type="search" placeholder="Search employee name or code">
            </div>
            <div>
                <label for="employeeOccasionFilter" class="visually-hidden">Filter employee occasion</label>
                <select id="employeeOccasionFilter" class="form-select">
                    <option value="all">All occasions</option>
                    <option value="EMPLOYEE_BIRTHDAY">Birthday</option>
                    <option value="WORK_ANNIVERSARY">Work anniversary</option>
                </select>
            </div>
            <div>
                <label for="employeeOccasionIssueFilter" class="visually-hidden">Filter review issue</label>
                <select id="employeeOccasionIssueFilter" class="form-select">
                    <option value="all">All review states</option>
                    <option value="MISSING_DATE_OF_BIRTH">Missing birth date</option>
                    <option value="MISSING_JOINING_DATE">Missing joining date</option>
                    <option value="UNVERIFIED_DATE_OF_BIRTH">Unverified birth date</option>
                    <option value="NEEDS_CORRECTION">Needs correction</option>
                    <option value="OCCASION_DISABLED">Occasion disabled</option>
                </select>
            </div>
            <div>
                <label for="employeeOccasionVerificationFilter" class="visually-hidden">Filter verification</label>
                <select id="employeeOccasionVerificationFilter" class="form-select">
                    <option value="all">All verification</option>
                    <option value="UNVERIFIED">Unverified</option>
                    <option value="VERIFIED">Verified</option>
                    <option value="NEEDS_CORRECTION">Needs correction</option>
                    <option value="DAY_MONTH_CONFIRMED">Day and month confirmed</option>
                </select>
            </div>
            <div>
                <label for="employeeOccasionSort" class="visually-hidden">Sort employee occasions</label>
                <select id="employeeOccasionSort" class="form-select">
                    <option value="name">Employee A-Z</option>
                    <option value="occasion">Occasion</option>
                    <option value="official">Official date</option>
                    <option value="next">Next greeting</option>
                </select>
            </div>
        </div>
        <div class="table-responsive greetings-table-wrap">
            <table class="table align-middle mb-0">
                <thead>
                    <tr>
                        <th scope="col">Employee</th>
                        <th scope="col">Occasion</th>
                        <th scope="col">Official date</th>
                        <th scope="col">Celebration date</th>
                        <th scope="col">Accuracy</th>
                        <th scope="col">Verification</th>
                        <th scope="col">Next greeting</th>
                        <th scope="col">Review</th>
                        <th scope="col"><span class="visually-hidden">Actions</span></th>
                    </tr>
                </thead>
                <tbody id="employeeOccasionsBody">
                    <tr><td colspan="9" class="text-muted">Loading employee occasions...</td></tr>
                </tbody>
            </table>
        </div>
        <div id="employeeOccasionsEmpty" class="greetings-empty d-none">
            <p>No employee occasions match these filters.</p>
        </div>
    </section>
</section>

<div class="modal fade" id="employeeOccasionConfigModal" tabindex="-1" aria-labelledby="employeeOccasionConfigTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-scrollable">
        <div class="modal-content">
            <form id="employeeOccasionConfigForm">
                <div class="modal-header">
                    <div>
                        <h2 class="modal-title fs-5" id="employeeOccasionConfigTitle">Review employee occasion</h2>
                        <p class="small text-muted mb-0" id="employeeOccasionConfigWho"></p>
                    </div>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <div id="employeeOccasionConfigError" class="alert alert-danger d-none" role="alert"></div>
                    <div class="row g-3">
                        <div class="col-12">
                            <label for="employeeOccasionOfficialDate" class="form-label">Official employee date</label>
                            <input id="employeeOccasionOfficialDate" type="date" class="form-control">
                            <div class="form-text">Correcting this date changes the official employee record. A celebration-date override still takes precedence.</div>
                        </div>
                        <div class="col-md-6">
                            <label for="employeeOccasionAccuracy" class="form-label">Date accuracy</label>
                            <select id="employeeOccasionAccuracy" class="form-select">
                                <option value="FULL_DATE">Full date</option>
                                <option value="DAY_MONTH_ONLY">Day and month only</option>
                            </select>
                        </div>
                        <div class="col-md-6">
                            <label for="employeeOccasionVerification" class="form-label">Verification status</label>
                            <select id="employeeOccasionVerification" class="form-select">
                                <option value="UNVERIFIED">Unverified</option>
                                <option value="VERIFIED">Verified</option>
                                <option value="NEEDS_CORRECTION">Needs correction</option>
                                <option value="DAY_MONTH_CONFIRMED">Day and month confirmed</option>
                            </select>
                        </div>
                        <div class="col-12">
                            <div class="form-check form-switch">
                                <input class="form-check-input" type="checkbox" role="switch" id="employeeOccasionEnabled">
                                <label class="form-check-label" for="employeeOccasionEnabled">Enable this employee occasion</label>
                            </div>
                        </div>
                    </div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                    <button type="submit" class="btn btn-primary" id="saveEmployeeOccasionConfigButton">Save review</button>
                </div>
            </form>
        </div>
    </div>
</div>

<div class="modal fade" id="employeeOccasionOverrideModal" tabindex="-1" aria-labelledby="employeeOccasionOverrideTitle" aria-hidden="true">
    <div class="modal-dialog modal-dialog-scrollable">
        <div class="modal-content">
            <form id="employeeOccasionOverrideForm">
                <div class="modal-header">
                    <div>
                        <h2 class="modal-title fs-5" id="employeeOccasionOverrideTitle">Celebration-date override</h2>
                        <p class="small text-muted mb-0" id="employeeOccasionOverrideWho"></p>
                    </div>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <div id="employeeOccasionOverrideError" class="alert alert-danger d-none" role="alert"></div>
                    <p class="small text-muted">An override changes only this employee's celebration date. The official employee record is never changed.</p>
                    <div class="mb-3">
                        <label for="employeeOccasionOverrideDate" class="form-label">Celebration date</label>
                        <input id="employeeOccasionOverrideDate" type="date" class="form-control" required>
                    </div>
                    <div>
                        <label for="employeeOccasionOverrideReason" class="form-label">Reason</label>
                        <textarea id="employeeOccasionOverrideReason" class="form-control" rows="3" maxlength="500" required></textarea>
                    </div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-danger me-auto" id="removeEmployeeOccasionOverrideButton">Remove override</button>
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                    <button type="submit" class="btn btn-primary" id="saveEmployeeOccasionOverrideButton">Save override</button>
                </div>
            </form>
        </div>
    </div>
</div>

<div class="modal fade" id="employeeOccasionBulkModal" tabindex="-1" aria-labelledby="employeeOccasionBulkTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <h2 class="modal-title fs-5" id="employeeOccasionBulkTitle">Bulk employee occasion corrections</h2>
                    <p class="small text-muted mb-0">Preview every row before applying corrections. Official employee data is changed only for OFFICIAL rows.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div class="row g-3">
                    <div class="col-md-5">
                        <label for="employeeOccasionBulkFile" class="form-label">CSV or XLSX file</label>
                        <input id="employeeOccasionBulkFile" type="file" class="form-control" accept=".csv,.xlsx,.xls">
                    </div>
                    <div class="col-md-5">
                        <label for="employeeOccasionBulkPaste" class="form-label">Or paste rows</label>
                        <textarea id="employeeOccasionBulkPaste" class="form-control" rows="3" placeholder="employeeCode,occasionKey,date,applyTo"></textarea>
                    </div>
                    <div class="col-md-2 d-flex align-items-end">
                        <a class="btn btn-outline-secondary w-100" href="/api/org-admin/greetings/employee-occasions/bulk/template">Template</a>
                    </div>
                    <div class="col-12">
                        <button type="button" class="btn btn-outline-primary" id="previewEmployeeOccasionBulkButton">Preview corrections</button>
                    </div>
                </div>
                <div id="employeeOccasionBulkSummary" class="alert alert-info d-none mt-3" role="status" aria-live="polite"></div>
                <div id="employeeOccasionBulkError" class="alert alert-danger d-none mt-3" role="alert"></div>
                <div class="table-responsive mt-3">
                    <table class="table table-sm align-middle">
                        <thead>
                            <tr>
                                <th scope="col">Row</th><th scope="col">Employee</th><th scope="col">Occasion</th>
                                <th scope="col">Apply to</th><th scope="col">Current date</th><th scope="col">New date</th>
                                <th scope="col">Status</th><th scope="col">Message</th>
                            </tr>
                        </thead>
                        <tbody id="employeeOccasionBulkRows"></tbody>
                    </table>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Close</button>
                <button type="button" class="btn btn-primary" id="confirmEmployeeOccasionBulkButton" disabled>Apply valid rows</button>
            </div>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingOccasionModal" tabindex="-1" aria-labelledby="greetingOccasionModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <form id="greetingOccasionForm">
                <div class="modal-header">
                    <div>
                        <h2 class="modal-title fs-5" id="greetingOccasionModalTitle">Create occasion</h2>
                        <p class="small text-muted mb-0">Dates are configured here. Planned send time is set separately.</p>
                    </div>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <div id="greetingOccasionFormError" class="alert alert-danger d-none" role="alert"></div>
                    <div class="row g-3">
                        <div class="col-md-6" id="occasionKeyField">
                            <label for="occasionKey" class="form-label">Occasion key</label>
                            <input id="occasionKey" class="form-control" maxlength="64" required>
                            <div class="form-text">Use letters, numbers, underscores or hyphens.</div>
                        </div>
                        <div class="col-md-6">
                            <label for="occasionName" class="form-label">Occasion name</label>
                            <input id="occasionName" class="form-control" maxlength="120" required>
                        </div>
                        <div class="col-12">
                            <label for="occasionDescription" class="form-label">Description</label>
                            <textarea id="occasionDescription" class="form-control" rows="2" maxlength="500"></textarea>
                        </div>
                        <div class="col-md-6">
                            <label for="recurrenceType" class="form-label">Recurrence</label>
                            <select id="recurrenceType" class="form-select" required>
                                <option value="FIXED_DATE">One-time date</option>
                                <option value="ANNUAL_DATE">Annual date</option>
                                <option value="VARIABLE_ANNUAL_DATE">Variable date each year</option>
                            </select>
                        </div>
                        <div class="col-md-6">
                            <label for="occasionTimezone" class="form-label">Timezone</label>
                            <input id="occasionTimezone" class="form-control" maxlength="64" required>
                            <div class="form-text">Use an IANA timezone, for example Asia/Kolkata.</div>
                        </div>
                        <div class="col-md-6 d-none" id="fixedDateField">
                            <label for="fixedDate" class="form-label">Date</label>
                            <input id="fixedDate" type="date" class="form-control">
                        </div>
                        <div class="col-md-3 d-none" id="annualMonthField">
                            <label for="annualMonth" class="form-label">Month</label>
                            <select id="annualMonth" class="form-select">
                                <option value="">Choose month</option>
                                <option value="1">January</option><option value="2">February</option>
                                <option value="3">March</option><option value="4">April</option>
                                <option value="5">May</option><option value="6">June</option>
                                <option value="7">July</option><option value="8">August</option>
                                <option value="9">September</option><option value="10">October</option>
                                <option value="11">November</option><option value="12">December</option>
                            </select>
                        </div>
                        <div class="col-md-3 d-none" id="annualDayField">
                            <label for="annualDay" class="form-label">Day</label>
                            <input id="annualDay" type="number" min="1" max="31" class="form-control">
                        </div>
                        <div class="col-12">
                            <div class="form-check form-switch">
                                <input class="form-check-input" type="checkbox" role="switch" id="occasionEnabled">
                                <label class="form-check-label" for="occasionEnabled">Enable this occasion</label>
                            </div>
                            <div class="form-text">An active organisation SMTP configuration is required to enable an occasion.</div>
                        </div>
                    </div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                    <button type="submit" class="btn btn-primary" id="saveGreetingOccasionButton">Save occasion</button>
                </div>
            </form>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingTemplateModal" tabindex="-1" aria-labelledby="greetingTemplateModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <h2 class="modal-title fs-5" id="greetingTemplateModalTitle">Greeting template</h2>
                    <p class="small text-muted mb-0">Only approved placeholders are supported. HTML is sanitized before saving and preview.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div id="greetingTemplateFormError" class="alert alert-danger d-none" role="alert"></div>
                <div class="greetings-audience-tabs" role="tablist" aria-label="Template audience">
                    <button type="button" class="btn btn-sm btn-outline-primary active" role="tab"
                            aria-selected="true" data-template-audience="PERSONAL">Personal</button>
                    <button type="button" class="btn btn-sm btn-outline-primary" role="tab"
                            aria-selected="false" data-template-audience="TEAM">Team</button>
                    <button type="button" class="btn btn-sm btn-outline-primary" role="tab"
                            aria-selected="false" data-template-audience="ORGANISATION">Organisation</button>
                </div>
                <p id="templateAudienceHelp" class="form-text">
                    Personal sends to the person the occasion is about.
                </p>
                <div class="greetings-template-choice mb-3">
                    <div class="form-check">
                        <input class="form-check-input" type="radio" name="templateMode" id="templateModeDefault" value="DEFAULT">
                        <label class="form-check-label" for="templateModeDefault">Use a system default</label>
                    </div>
                    <select id="defaultTemplateSelect" class="form-select mt-2" aria-label="System default version"></select>
                    <div class="form-check mt-3">
                        <input class="form-check-input" type="radio" name="templateMode" id="templateModeCustom" value="CUSTOM">
                        <label class="form-check-label" for="templateModeCustom">Use a custom organisation template</label>
                    </div>
                </div>
                <div class="greetings-gallery" aria-label="Template gallery">
                    <div class="greetings-gallery-heading">
                        <h3>Template gallery</h3>
                        <select id="templateGalleryCategory" class="form-select" aria-label="Template category">
                            <option value="all">All categories</option>
                            <option value="Indian festivals">Indian festivals</option>
                            <option value="International festivals">International festivals</option>
                            <option value="Birthday">Birthday greetings</option>
                            <option value="Work anniversary">Work anniversaries</option>
                            <option value="Appreciation">Employee appreciation</option>
                            <option value="Achievement">Achievement and congratulations</option>
                            <option value="Organisation">Organisation-defined occasions</option>
                        </select>
                    </div>
                    <div id="templateGalleryGrid" class="greetings-gallery-grid"></div>
                </div>
                <div class="greetings-designer-grid">
                    <div class="greetings-designer-controls">
                        <label for="greetingSubject" class="form-label">Subject</label>
                        <input id="greetingSubject" class="form-control" maxlength="500">
                        <label for="greetingTitle" class="form-label mt-3">Greeting title</label>
                        <input id="greetingTitle" class="form-control" value="Warm wishes for you">
                        <label for="greetingBody" class="form-label mt-3">Email design</label>
                        <div id="greetingVisualEditor" class="greetings-visual-editor">
                            <div id="greetingRichTextToolbar" class="greetings-rich-toolbar" role="toolbar" aria-label="Email formatting">
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="bold" aria-label="Bold"><strong>B</strong></button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="italic" aria-label="Italic"><em>I</em></button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="underline" aria-label="Underline"><u>U</u></button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertUnorderedList" aria-label="Bulleted list">Bullets</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertOrderedList" aria-label="Numbered list">Numbered</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="justifyLeft" aria-label="Align left">Left</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="justifyCenter" aria-label="Align centre">Centre</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="createLink" aria-label="Insert link">Link</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertImage" aria-label="Insert image">Image URL</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="uploadImage" aria-label="Upload image">Upload</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="assetLibrary" aria-label="Image library">Library</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertTable" aria-label="Insert table">Table</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertCta" aria-label="Insert call to action">CTA</button>
                            </div>
                            <div id="greetingBody" class="form-control form-control-lg greetings-rich-editor"
                                 contenteditable="true" role="textbox" aria-multiline="true"
                                 aria-label="Greeting email content"><p>Wishing you happiness and success on this special occasion.</p></div>
                        </div>
                        <div class="row g-2 mt-1">
                            <div class="col-6">
                                <label for="greetingFont" class="form-label">Typography</label>
                                <select id="greetingFont" class="form-select">
                                    <option value="Arial, sans-serif">Modern</option>
                                    <option value="Georgia, serif">Editorial</option>
                                    <option value="'Trebuchet MS', sans-serif">Friendly</option>
                                </select>
                            </div>
                            <div class="col-6">
                                <label for="greetingAlignment" class="form-label">Alignment</label>
                                <select id="greetingAlignment" class="form-select">
                                    <option value="left">Left</option>
                                    <option value="center">Center</option>
                                    <option value="right">Right</option>
                                </select>
                            </div>
                            <div class="col-6">
                                <label for="greetingTextColour" class="form-label">Text colour</label>
                                <input id="greetingTextColour" class="form-control form-control-color" type="color" value="#24324a">
                            </div>
                            <div class="col-6">
                                <label for="greetingBackgroundColour" class="form-label">Background</label>
                                <input id="greetingBackgroundColour" class="form-control form-control-color" type="color" value="#f4f7fb">
                            </div>
                            <div class="col-12">
                                <label for="greetingDecorativeStyle" class="form-label">Visual style</label>
                                <select id="greetingDecorativeStyle" class="form-select">
                                    <option value="minimal">Minimal border</option>
                                    <option value="ribbon">Celebration ribbon</option>
                                    <option value="spark">Decorative spark</option>
                                    <option value="botanical">Botanical frame</option>
                                </select>
                            </div>
                        </div>
                        <label for="greetingPlaceholderSearch" class="form-label mt-3">Personalisation variables</label>
                        <div class="greetings-variable-controls">
                            <input id="greetingPlaceholderSearch" class="form-control form-control-sm"
                                   type="search" placeholder="Search variables" aria-label="Search personalisation variables">
                            <select id="greetingPlaceholderTarget" class="form-select form-select-sm"
                                    aria-label="Insert variable into">
                                <option value="body">Email body</option>
                                <option value="subject">Subject</option>
                            </select>
                        </div>
                        <p class="form-text">Choose the subject or body, then insert a variable at its current cursor.</p>
                        <div id="greetingPlaceholderButtons" class="greetings-placeholder-buttons"
                             aria-label="Available personalisation variables"></div>
                        <div class="form-check mt-3">
                            <input class="form-check-input" type="checkbox" id="greetingAdvancedSource">
                            <label class="form-check-label" for="greetingAdvancedSource">Show HTML source</label>
                        </div>
                        <div id="greetingSourceWrap" class="d-none mt-2">
                            <label for="greetingHtmlBody" class="form-label">HTML source</label>
                            <textarea id="greetingHtmlBody" class="form-control greetings-html-editor" rows="12" spellcheck="true"></textarea>
                        </div>
                        <div class="form-text">Safe HTML is accepted. Unknown placeholders and executable or active content are rejected.</div>
                    </div>
                    <div class="greetings-designer-preview">
                        <div class="greetings-preview-toolbar">
                            <h3 class="h6 mb-0">Live preview</h3>
                            <div class="btn-group" role="group" aria-label="Preview width">
                                <button type="button" class="btn btn-sm btn-outline-secondary active" data-preview-width="desktop">Desktop</button>
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-preview-width="mobile">Mobile</button>
                            </div>
                        </div>
                        <p class="greetings-sample-label">Preview uses the first active employee in this organisation when available.</p>
                        <label for="previewEmployeeName" class="form-label">Fallback name when no active employee exists</label>
                        <input id="previewEmployeeName" class="form-control" maxlength="160" value="Aarav Mehta">
                        <div id="greetingPreviewSubject" class="greetings-preview-subject">Preview subject will appear here.</div>
                        <div id="greetingPreviewShell" class="greetings-preview-shell desktop">
                            <iframe id="greetingPreviewFrame" class="greetings-preview-frame" title="Sanitized greeting preview" sandbox></iframe>
                        </div>
                    </div>
                </div>
                <div class="greetings-template-actions">
                    <button type="button" class="btn btn-outline-primary" id="previewGreetingButton">Preview</button>
                    <button type="button" class="btn btn-primary" id="saveGreetingTemplateButton">Save custom template</button>
                    <button type="button" class="btn btn-outline-secondary" id="restoreGreetingDefaultButton">Restore system default</button>
                </div>
                <details class="greetings-import-panel mt-4">
                    <summary>Import HTML, .html file or ZIP with images</summary>
                    <div class="row g-3 mt-1">
                        <div class="col-md-6">
                            <label for="templateImportHtmlFile" class="form-label">HTML file</label>
                            <input type="file" id="templateImportHtmlFile" class="form-control" accept=".html,.htm,text/html">
                        </div>
                        <div class="col-md-6">
                            <label for="templateImportZipFile" class="form-label">ZIP with images (optional)</label>
                            <input type="file" id="templateImportZipFile" class="form-control" accept=".zip,application/zip">
                        </div>
                        <div class="col-12">
                            <label for="templateImportHtmlPaste" class="form-label">Or paste HTML</label>
                            <textarea id="templateImportHtmlPaste" class="form-control" rows="5"
                                      placeholder="<div>Happy {{occasionName}}…</div>"></textarea>
                        </div>
                        <div class="col-12 d-flex flex-wrap gap-2">
                            <button type="button" class="btn btn-outline-primary" id="previewTemplateImportButton">Preview import</button>
                            <button type="button" class="btn btn-primary" id="confirmTemplateImportButton">Import and replace</button>
                        </div>
                        <div class="col-12">
                            <div id="templateImportStatus" class="form-text" role="status" aria-live="polite"></div>
                            <iframe id="templateImportPreview" class="greetings-preview-frame d-none mt-2"
                                    title="Imported template preview" sandbox></iframe>
                        </div>
                    </div>
                </details>
                <section class="greetings-attachment-panel mt-4" aria-labelledby="templateAttachmentsTitle">
                    <h3 id="templateAttachmentsTitle" class="h6">Downloadable attachments</h3>
                    <p class="form-text">Attachments are sent as files. Inline images stay inside the email design.</p>
                    <div class="d-flex flex-wrap gap-2">
                        <select id="templateAttachmentSelect" class="form-select" aria-label="Attachment asset"></select>
                        <button type="button" class="btn btn-outline-primary" id="addTemplateAttachmentButton">Add attachment</button>
                        <button type="button" class="btn btn-outline-secondary" id="uploadAttachmentButton">Upload file</button>
                    </div>
                    <ul id="templateAttachmentList" class="greetings-attachment-list mt-2"></ul>
                </section>
            </div>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingScheduleModal" tabindex="-1" aria-labelledby="greetingScheduleModalTitle" aria-hidden="true">
    <div class="modal-dialog">
        <div class="modal-content">
            <form id="greetingScheduleForm">
                <div class="modal-header">
                    <h2 class="modal-title fs-5" id="greetingScheduleModalTitle">Plan a greeting date</h2>
                    <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="modal-body">
                    <div id="greetingScheduleFormError" class="alert alert-danger d-none" role="alert"></div>
                    <p id="greetingScheduleTimezone" class="small text-muted"></p>
                    <label for="scheduledLocalDateTime" class="form-label">Local delivery date and time</label>
                    <input id="scheduledLocalDateTime" type="datetime-local" class="form-control" required>
                    <label for="scheduledTimezone" class="form-label mt-3">Timezone</label>
                    <input id="scheduledTimezone" class="form-control" maxlength="64" required>
                    <div id="greetingScheduleLifecycle" class="alert alert-info mt-3 d-none" role="status"></div>
                    <div class="form-text">Updating an existing plan preserves its occurrence ID and delivery history. It does not send an email.</div>
                </div>
                <div class="modal-footer">
                    <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Cancel</button>
                    <button type="submit" class="btn btn-primary">Save planned date</button>
                </div>
            </form>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingOccasionImportModal" tabindex="-1" aria-labelledby="greetingOccasionImportTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <h2 class="modal-title fs-5" id="greetingOccasionImportTitle">Bulk import occasions</h2>
                    <p class="small text-muted mb-0">CSV, XLSX or pasted rows. Nothing is created until you confirm.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div class="row g-3">
                    <div class="col-md-5">
                        <label for="occasionImportFile" class="form-label">CSV or XLSX file</label>
                        <input id="occasionImportFile" type="file" class="form-control" accept=".csv,.xlsx,.xls">
                    </div>
                    <div class="col-md-7">
                        <label for="occasionImportPaste" class="form-label">Or paste rows (first row is a header)</label>
                        <textarea id="occasionImportPaste" class="form-control" rows="4"
                                  placeholder="occasionName,occasionType,dateSource,date,recurrence,enabled"></textarea>
                    </div>
                    <div class="col-12">
                        <button type="button" class="btn btn-outline-primary" id="previewOccasionImportButton">Preview import</button>
                        <a class="btn btn-link" href="/api/org-admin/greetings/bulk/occasions/template">Download CSV template</a>
                    </div>
                </div>
                <div id="occasionImportSummary" class="alert alert-info d-none mt-3" role="status" aria-live="polite"></div>
                <div id="occasionImportError" class="alert alert-danger d-none mt-2" role="alert"></div>
                <div class="table-responsive mt-3">
                    <table class="table table-sm align-middle">
                        <thead>
                            <tr>
                                <th scope="col">Row</th><th scope="col">Occasion</th><th scope="col">Date</th>
                                <th scope="col">Recurrence</th><th scope="col">Enabled</th>
                                <th scope="col">Status</th><th scope="col">Message</th>
                            </tr>
                        </thead>
                        <tbody id="occasionImportRows"></tbody>
                    </table>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Close</button>
                <button type="button" class="btn btn-primary" id="confirmOccasionImportButton" disabled>Import valid rows</button>
            </div>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingTemplateMappingModal" tabindex="-1" aria-labelledby="greetingTemplateMappingTitle" aria-hidden="true">
    <div class="modal-dialog modal-xl modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <h2 class="modal-title fs-5" id="greetingTemplateMappingTitle">Bulk template import</h2>
                    <p class="small text-muted mb-0">Map HTML files to occasions and audiences with CSV/XLSX.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div class="row g-3">
                    <div class="col-md-6">
                        <label for="templateMappingFile" class="form-label">Mapping CSV or XLSX</label>
                        <input id="templateMappingFile" type="file" class="form-control" accept=".csv,.xlsx,.xls">
                    </div>
                    <div class="col-md-6">
                        <label for="templateMappingZip" class="form-label">ZIP containing HTML and images</label>
                        <input id="templateMappingZip" type="file" class="form-control" accept=".zip,application/zip">
                    </div>
                    <div class="col-12">
                        <button type="button" class="btn btn-outline-primary" id="previewTemplateMappingButton">Preview mapping</button>
                        <a class="btn btn-link" href="/api/org-admin/greetings/bulk/templates/mapping/template">Download mapping template</a>
                    </div>
                </div>
                <div id="templateMappingSummary" class="alert alert-info d-none mt-3" role="status" aria-live="polite"></div>
                <div id="templateMappingError" class="alert alert-danger d-none mt-2" role="alert"></div>
                <div class="table-responsive mt-3">
                    <table class="table table-sm align-middle">
                        <thead>
                            <tr>
                                <th scope="col">Row</th><th scope="col">Occasion</th><th scope="col">Audience</th>
                                <th scope="col">HTML file</th><th scope="col">Status</th><th scope="col">Message</th>
                            </tr>
                        </thead>
                        <tbody id="templateMappingRows"></tbody>
                    </table>
                </div>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Close</button>
                <button type="button" class="btn btn-primary" id="confirmTemplateMappingButton" disabled>Import valid rows</button>
            </div>
        </div>
    </div>
</div>

<div class="modal fade" id="greetingAssetModal" tabindex="-1" aria-labelledby="greetingAssetModalTitle" aria-hidden="true">
    <div class="modal-dialog modal-lg modal-dialog-scrollable">
        <div class="modal-content">
            <div class="modal-header">
                <div>
                    <h2 class="modal-title fs-5" id="greetingAssetModalTitle">Greeting images</h2>
                    <p class="small text-muted mb-0" id="greetingAssetModalHelp">Upload an image or choose one from this organisation's library.</p>
                </div>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body">
                <div id="greetingAssetError" class="alert alert-danger d-none" role="alert"></div>
                <div class="row g-2 align-items-end">
                    <div class="col-md-8">
                        <label for="greetingAssetFile" class="form-label">Image file</label>
                        <input id="greetingAssetFile" type="file" class="form-control"
                               accept="image/png,image/jpeg,image/webp">
                    </div>
                    <div class="col-md-4">
                        <button type="button" class="btn btn-primary w-100" id="uploadGreetingAssetButton">Upload</button>
                    </div>
                </div>
                <div id="greetingAssetGrid" class="greetings-asset-grid mt-3"></div>
            </div>
            <div class="modal-footer">
                <button type="button" class="btn btn-outline-secondary" data-bs-dismiss="modal">Close</button>
            </div>
        </div>
    </div>
</div>
