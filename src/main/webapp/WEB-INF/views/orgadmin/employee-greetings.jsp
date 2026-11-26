<section class="greetings-page" id="employeeGreetingsPage" aria-labelledby="greetingsTitle">
    <header class="greetings-header">
        <div>
            <h1 id="greetingsTitle">Employee Greetings</h1>
            <p>Manage organisation occasions, approved templates and planned send dates. No email is sent from this page.</p>
        </div>
        <button type="button" class="btn btn-primary" id="createGreetingButton">
            <i class="fa-solid fa-plus me-2" aria-hidden="true"></i>Create occasion
        </button>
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
</section>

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
                                <button type="button" class="btn btn-sm btn-outline-secondary" data-rich-command="insertImage" aria-label="Insert image">Image</button>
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
