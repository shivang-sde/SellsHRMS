<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<section class="guide-page" id="greetingsSetupGuide" aria-labelledby="guideTitle">
    <div class="guide-breadcrumb">
        <a href="${pageContext.request.contextPath}/org/employee-greetings">
            <i class="fa-solid fa-arrow-left me-2" aria-hidden="true"></i>Back to Employee Greetings
        </a>
    </div>

    <header class="guide-hero">
        <div class="guide-hero-copy">
            <span class="guide-eyebrow">Employee Greetings</span>
            <h1 id="guideTitle">Occasion &amp; Greeting Setup Guide</h1>
            <p class="guide-lead">
                A complete, beginner-friendly walkthrough for setting up occasions, creating email
                templates with AI, importing them safely and configuring employee birthdays and work
                anniversaries. Everything here matches what SellsHRMS currently supports.
            </p>
            <div class="guide-hero-meta" aria-label="Guide details">
                <span><i class="fa-solid fa-list-check" aria-hidden="true"></i>7 steps</span>
                <span><i class="fa-regular fa-clock" aria-hidden="true"></i>About 25 minutes</span>
                <span><i class="fa-solid fa-box-open" aria-hidden="true"></i>Samples included</span>
                <span><i class="fa-solid fa-envelope-circle-check" aria-hidden="true"></i>No email is sent from this page</span>
            </div>
            <div class="guide-hero-actions">
                <a class="btn btn-primary" href="${pageContext.request.contextPath}/org/employee-greetings">
                    Open Employee Greetings
                </a>
                <a class="btn btn-outline-primary"
                   href="${pageContext.request.contextPath}/assets/guides/greetings/greeting-starter-pack.zip"
                   download>
                    <i class="fa-solid fa-download me-2" aria-hidden="true"></i>Download starter pack
                </a>
                <a class="btn btn-outline-secondary" href="#step-c">
                    <i class="fa-solid fa-wand-magic-sparkles me-2" aria-hidden="true"></i>Jump to AI prompt
                </a>
            </div>
        </div>
        <div class="guide-progress-card" aria-live="polite">
            <div class="guide-progress-head">
                <span>Your progress</span>
                <strong id="guideProgressText">0 of 7 steps complete</strong>
            </div>
            <div class="guide-progress-track" role="progressbar" aria-label="Setup guide progress"
                 aria-valuemin="0" aria-valuemax="7" aria-valuenow="0" id="guideProgressBar">
                <span id="guideProgressFill"></span>
            </div>
            <p class="guide-progress-note">
                Tick the box at the end of a step when it is done. Progress is stored only in this
                browser. Prefer the checklist file if you want a printable copy.
            </p>
            <a class="guide-inline-link"
               href="${pageContext.request.contextPath}/assets/guides/greetings/setup-checklist.txt"
               download>Download the printable checklist</a>
        </div>
    </header>

    <div class="guide-layout">
        <aside class="guide-rail">
            <nav class="guide-rail-nav" aria-label="Setup steps">
                <a href="#step-a" data-guide-nav="a"><span class="guide-rail-number">1</span>Occasion types</a>
                <a href="#step-b" data-guide-nav="b"><span class="guide-rail-number">2</span>Import occasions</a>
                <a href="#step-c" data-guide-nav="c"><span class="guide-rail-number">3</span>Create templates with AI</a>
                <a href="#step-d" data-guide-nav="d"><span class="guide-rail-number">4</span>Map templates</a>
                <a href="#step-e" data-guide-nav="e"><span class="guide-rail-number">5</span>Preview and import</a>
                <a href="#step-f" data-guide-nav="f"><span class="guide-rail-number">6</span>Birthdays and anniversaries</a>
                <a href="#step-g" data-guide-nav="g"><span class="guide-rail-number">7</span>Troubleshooting</a>
            </nav>
            <div class="guide-rail-pack">
                <strong>Starter pack</strong>
                <p>Occasion CSV, mapping CSV, five HTML templates, images, placeholders and checklist.</p>
                <a class="btn btn-sm btn-outline-primary w-100"
                   href="${pageContext.request.contextPath}/assets/guides/greetings/greeting-starter-pack.zip"
                   download>Download ZIP</a>
            </div>
        </aside>

        <div class="guide-content">
            <section class="guide-step" id="step-a" data-guide-step="a" aria-labelledby="stepATitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 1</span>
                    <div>
                        <h2 id="stepATitle">Understand the three kinds of occasions</h2>
                        <p>Pick the right recurrence before you import anything. This one decision prevents
                            most later mistakes.</p>
                    </div>
                </header>

                <div class="guide-grid-three">
                    <article class="guide-type-card">
                        <span class="guide-pill">FIXED_DATE</span>
                        <h3>One-time date</h3>
                        <p>A single dated event that does not repeat. The date column needs a full
                            <code>YYYY-MM-DD</code> date.</p>
                        <p class="guide-example">Example: office opening on <code>2027-01-05</code>.</p>
                    </article>
                    <article class="guide-type-card">
                        <span class="guide-pill">ANNUAL_DATE</span>
                        <h3>Same date every year</h3>
                        <p>Repeats on the same month and day. The date column is <code>MM-DD</code> and the
                            year is not stored.</p>
                        <p class="guide-example">Examples: Christmas <code>12-25</code>, Republic Day
                            <code>01-26</code>.</p>
                    </article>
                    <article class="guide-type-card">
                        <span class="guide-pill">VARIABLE_ANNUAL_DATE</span>
                        <h3>Date changes each year</h3>
                        <p>No fixed date is stored. You review the calendar and plan the date for each year.
                            Leave the date column blank.</p>
                        <p class="guide-example">Examples: Diwali, Holi, Eid.</p>
                    </article>
                </div>

                <div class="guide-callout guide-callout-warning">
                    <strong>A fixed month and day does not calculate movable festivals.</strong>
                    <p>SellsHRMS does not look up lunar or government calendars. If Diwali uses
                        <code>ANNUAL_DATE</code>, it will repeat on the same month and day every year and
                        be wrong in most years. Use <code>VARIABLE_ANNUAL_DATE</code> and plan each year's
                        date from the occasion card.</p>
                </div>

                <div class="guide-callout guide-callout-info">
                    <strong>Employee-based occasions are different.</strong>
                    <p>Employee Birthday and Work Anniversary are not dated events that you schedule for
                        the whole organisation. They are generated from each employee's own record. One
                        configuration serves every employee; never create one occasion per employee.</p>
                    <ul class="guide-compact-list">
                        <li><strong>Employee Birthday</strong> uses the employee date of birth and the key
                            <code>EMPLOYEE_BIRTHDAY</code>.</li>
                        <li><strong>Work Anniversary</strong> uses the employee joining date and the key
                            <code>WORK_ANNIVERSARY</code>.</li>
                        <li>Both keys are exact. A different key such as <code>BIRTHDAY</code> will not be
                            picked up by the employee occasion screen.</li>
                    </ul>
                </div>

                <table class="table guide-table">
                    <caption>What is supported today</caption>
                    <thead>
                        <tr><th scope="col">Use case</th><th scope="col">Supported?</th><th scope="col">How</th></tr>
                    </thead>
                    <tbody>
                        <tr><td>Employee birthday</td><td><span class="guide-badge is-yes">Yes</span></td>
                            <td>Employee occasions, key <code>EMPLOYEE_BIRTHDAY</code></td></tr>
                        <tr><td>Work anniversary</td><td><span class="guide-badge is-yes">Yes</span></td>
                            <td>Employee occasions, key <code>WORK_ANNIVERSARY</code></td></tr>
                        <tr><td>Festivals and national days</td><td><span class="guide-badge is-yes">Yes</span></td>
                            <td>Annual or variable annual occasion</td></tr>
                        <tr><td>One-time company event</td><td><span class="guide-badge is-yes">Yes</span></td>
                            <td>Fixed-date occasion</td></tr>
                        <tr><td>Probation completion, service milestones, contract expiry</td>
                            <td><span class="guide-badge is-no">Not yet</span></td>
                            <td>Only the two employee keys above are generated from employee records</td></tr>
                    </tbody>
                </table>

                <details class="guide-details">
                    <summary>Technical detail: how a greeting date is resolved</summary>
                    <p>For organisation occasions, an occurrence is planned for a year and stored with a
                        local date and time plus the occasion timezone. For employee occasions, the year
                        of the source date is ignored and the month and day are applied to the current
                        year. One employee configuration creates occurrences for the current year and the
                        next year. Leap-day birthdays follow the platform policy, which defaults to 28
                        February in non-leap years.</p>
                </details>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="a">
                    <span>Mark Step 1 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-b" data-guide-step="b" aria-labelledby="stepBTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 2</span>
                    <div>
                        <h2 id="stepBTitle">Import or create your occasions</h2>
                        <p>The occasion importer reads six columns in a fixed order. Extra columns are
                            ignored; missing columns are rejected.</p>
                    </div>
                </header>

                <div class="guide-code-head">
                    <h3>Exact CSV / XLSX columns</h3>
                    <a class="btn btn-sm btn-outline-primary"
                       href="${pageContext.request.contextPath}/api/org-admin/greetings/bulk/occasions/template">
                        <i class="fa-solid fa-download me-1" aria-hidden="true"></i>Built-in template
                    </a>
                </div>
                <p class="guide-small">The application's built-in template is a technical example.
                    It lists Diwali as <code>ANNUAL_DATE</code>, which is not suitable for a movable
                    festival. Use the sample below, or set Diwali to
                    <code>VARIABLE_ANNUAL_DATE</code> with a blank date.</p>
                <table class="table guide-table guide-table-compact guide-columns-table">
                    <thead>
                        <tr><th scope="col">#</th><th scope="col">Column</th><th scope="col">Required</th><th scope="col">What the importer does</th></tr>
                    </thead>
                    <tbody>
                        <tr><td>1</td><td><code>occasionName</code></td><td>Yes</td>
                            <td>2-120 characters. Also used to generate the occasion key.</td></tr>
                        <tr><td>2</td><td><code>occasionType</code></td><td>Yes column, label only</td>
                            <td>Not validated and not used. Keep a readable label such as FESTIVAL.</td></tr>
                        <tr><td>3</td><td><code>dateSource</code></td><td>Yes column, label only</td>
                            <td>Not validated and not used. Keep a readable label such as EMPLOYEE_DATE_OF_BIRTH.</td></tr>
                        <tr><td>4</td><td><code>date</code></td><td>Depends on recurrence</td>
                            <td><code>YYYY-MM-DD</code> for FIXED_DATE, <code>MM-DD</code> for ANNUAL_DATE,
                                blank for VARIABLE_ANNUAL_DATE.</td></tr>
                        <tr><td>5</td><td><code>recurrence</code></td><td>Yes</td>
                            <td>FIXED_DATE, ANNUAL_DATE or VARIABLE_ANNUAL_DATE.</td></tr>
                        <tr><td>6</td><td><code>enabled</code></td><td>Yes column</td>
                            <td>Yes, No, true, false, 1 or 0. Blank means No.</td></tr>
                    </tbody>
                </table>

                <div class="guide-code-block">
                    <div class="guide-code-head">
                        <h3>Working sample</h3>
                        <div class="guide-code-actions">
                            <button type="button" class="btn btn-sm btn-outline-secondary"
                                    data-copy-target="occasionsSample">Copy</button>
                            <a class="btn btn-sm btn-outline-primary"
                               href="${pageContext.request.contextPath}/assets/guides/greetings/occasions-sample.csv"
                               download>Download CSV</a>
                        </div>
                    </div>
<pre id="occasionsSample"><code>occasionName,occasionType,dateSource,date,recurrence,enabled
Diwali,FESTIVAL,MANUAL_ANNUAL,,VARIABLE_ANNUAL_DATE,No
Christmas,FESTIVAL,FIXED_ANNUAL,12-25,ANNUAL_DATE,No
Republic Day,NATIONAL,FIXED_ANNUAL,01-26,ANNUAL_DATE,No
Employee Birthday,BIRTHDAY,EMPLOYEE_DATE_OF_BIRTH,,VARIABLE_ANNUAL_DATE,No
Work Anniversary,ANNIVERSARY,EMPLOYEE_JOINING_DATE,,VARIABLE_ANNUAL_DATE,No</code></pre>
                </div>

                <div class="guide-two-col">
                    <div>
                        <h3>Occasion key rules</h3>
                        <ul class="guide-list">
                            <li>The key is generated from the name: uppercase, then every character other
                                than A-Z, 0-9, underscore and hyphen becomes an underscore.</li>
                            <li><code>Employee Birthday</code> becomes <code>EMPLOYEE_BIRTHDAY</code>;
                                <code>Work Anniversary</code> becomes <code>WORK_ANNIVERSARY</code>.</li>
                            <li>The key must be 2-64 characters and start with a letter or digit. If the
                                generated key does not match, the row is stored as <code>OCC_&lt;row number&gt;</code>.</li>
                            <li>Changing an occasion name later does not change its key. The key is what the
                                mapping file must use.</li>
                            <li>If the key already exists in the organisation, the row is skipped. Existing
                                occasions are never overwritten by the importer.</li>
                        </ul>
                    </div>
                    <div>
                        <h3>Employee rows</h3>
                        <p>The sample creates the two employee occasions without inventing a birth date.
                            They use <code>VARIABLE_ANNUAL_DATE</code> with a blank date, because the actual
                            date comes from each employee record.</p>
                        <p>Use the exact names <strong>Employee Birthday</strong> and
                            <strong>Work Anniversary</strong> so the keys match. If those occasions already
                            exist, the rows are skipped, which is safe.</p>
                        <div class="guide-callout guide-callout-info">
                            There is no separate "add employee occasion" screen. The bulk occasion import
                            is the supported way to create the two employee occasions.
                        </div>
                    </div>
                </div>

                <details class="guide-details" open>
                    <summary>Common validation errors and fixes</summary>
                    <table class="table guide-table guide-table-compact">
                        <thead><tr><th scope="col">Message</th><th scope="col">Cause and fix</th></tr></thead>
                        <tbody>
                            <tr><td>Row must have at least 6 columns</td>
                                <td>A column is missing. Keep the exact six-column order.</td></tr>
                            <tr><td>Occasion name is required</td><td>Column 1 is blank or too long (max 120).</td></tr>
                            <tr><td>Invalid recurrence: X</td>
                                <td>Use FIXED_DATE, ANNUAL_DATE or VARIABLE_ANNUAL_DATE.</td></tr>
                            <tr><td>Fixed-date occasions require a date</td>
                                <td>Supply a full date such as <code>2027-01-05</code>.</td></tr>
                            <tr><td>Invalid date format (use YYYY-MM-DD)</td>
                                <td>Do not use DD-MM-YYYY or slashes for a fixed date.</td></tr>
                            <tr><td>Annual occasions require a date (MM-DD)</td>
                                <td>Supply a month and day such as <code>12-25</code>.</td></tr>
                            <tr><td>Invalid annual date (use MM-DD)</td>
                                <td>The month or day does not exist, for example <code>02-30</code>.</td></tr>
                            <tr><td>Invalid enabled value (use Yes/No)</td>
                                <td>Use Yes, No, true, false, 1 or 0.</td></tr>
                            <tr><td>Duplicate occasion skipped: KEY</td>
                                <td>Not an error. The key already exists or appears twice in the file.</td></tr>
                        </tbody>
                    </table>
                </details>

                <details class="guide-details">
                    <summary>Technical detail: importer behaviour worth knowing</summary>
                    <ul class="guide-list">
                        <li>CSV is read as UTF-8 and split on commas with no quoted-comma support. Avoid
                            commas in every field.</li>
                        <li>XLSX reads the first sheet only. Paste rows use the same parser as CSV.</li>
                        <li>A first row is treated as a header only when the first cell contains
                            "occasionname". Otherwise it is validated as data.</li>
                        <li>The <code>occasionType</code> and <code>dateSource</code> columns are optional
                            labels in practice; the recurrence column drives all scheduling.</li>
                        <li>Preview never writes. Confirm creates valid rows and reports failures per row.</li>
                        <li>If a row asks for <code>enabled=Yes</code> but the organisation has no active
                            SMTP configuration, the occasion is still created but stays disabled. The row
                            can also be reported as failed, because the enable step is rejected. Check the
                            occasion list before re-importing, then enable the occasion from its card once
                            SMTP is ready.</li>
                    </ul>
                </details>

                <div class="guide-actions-row">
                    <a class="btn btn-outline-primary"
                       href="${pageContext.request.contextPath}/org/employee-greetings?action=import-occasions">
                        <i class="fa-solid fa-file-import me-2" aria-hidden="true"></i>Open import occasions
                    </a>
                </div>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="b">
                    <span>Mark Step 2 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-c" data-guide-step="c" aria-labelledby="stepCTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 3</span>
                    <div>
                        <h2 id="stepCTitle">Create templates with AI</h2>
                        <p>You do not need to write HTML. Copy the prompt below into ChatGPT or another AI
                            tool, add your occasion list, and ask for a mapping CSV plus a ZIP.</p>
                    </div>
                </header>

                <ol class="guide-steps-list">
                    <li>Press <strong>Copy AI prompt</strong>.</li>
                    <li>Paste the prompt into your AI tool and replace the occasion list with your own.</li>
                    <li>Answer the AI's questions about names, audience, tone, brand colours and logo.</li>
                    <li>Ask it to return the mapping CSV, the HTML files and the ZIP.</li>
                    <li>Come back here and preview everything in SellsHRMS before importing.</li>
                </ol>

                <div class="guide-callout guide-callout-warning">
                    <strong>AI output is a draft, not an import guarantee.</strong>
                    <p>SellsHRMS validates every template itself. A template the AI calls "ready" can
                        still be rejected for an unsupported placeholder, a script tag or a URL scheme.
                        The in-app preview is the authority.</p>
                </div>

                <div class="guide-code-block guide-prompt-block">
                    <div class="guide-code-head">
                        <h3>Copy-ready AI prompt</h3>
                        <button type="button" class="btn btn-primary" data-copy-target="aiPromptText">
                            <i class="fa-regular fa-copy me-2" aria-hidden="true"></i>Copy AI prompt
                        </button>
                    </div>
<pre id="aiPromptText" class="guide-prompt-pre"><code>You are helping an HR administrator prepare greeting templates for HRMS.

I will paste my occasion list below. Before generating anything, ask me for any
missing detail you need (occasion names, intended audience, tone, brand colours,
logo URL, language). Do not invent dates or business rules.

Rules you must follow:

1. Occasion keys
- Uppercase the occasion name and replace every character that is not A-Z, 0-9,
  underscore or hyphen with an underscore.
- The key must be 2-64 characters and start with a letter or digit.
- Employee Birthday must be EMPLOYEE_BIRTHDAY and Work Anniversary must be
  WORK_ANNIVERSARY. Never create one occasion per employee.

2. Audiences
- PERSONAL goes to the employee the occasion is about.
- TEAM goes to colleagues and excludes the employee the occasion is about.
- ORGANISATION goes to all active employees; use it for festivals and
  company-wide occasions.
- Only these three audience values are valid.

3. Mapping CSV
- Output exactly four columns: occasionKey,audience,subject,htmlFile
- Write one row per occasion and audience.
- htmlFile must match a file you include in the ZIP.
- Do not put commas in a CSV subject. If a subject needs a comma, tell me to use
  XLSX instead.
- Do not rely on quoted commas; this importer splits CSV fields on commas.

4. HTML templates
- Produce one self-contained HTML fragment per mapping row.
- Use a table-based layout with inline CSS. No style blocks and no external
  stylesheets.
- Allowed elements: a, p, br, strong, b, em, i, u, ul, ol, li, blockquote, h1,
  h2, h3, h4, hr, div, span, table, thead, tbody, tfoot, tr, td, th, img.
- Do not use script, style, iframe, object, embed, svg, math, form, input, button,
  textarea, select, option, video, audio, source, track, link, meta, base,
  canvas, applet, frame or frameset.
- Do not use JavaScript, event-handler attributes, class or id attributes, forms
  or embedded content.
- Do not use url(), expression(), @import or behaviour declarations in CSS.
- Links must be absolute https URLs. Images must be https URLs or local paths
  inside the ZIP. Use PNG, JPEG or WebP only.
- Placeholders may appear only in visible text, never inside an attribute.
- Use only these placeholders:
  {{employeeName}}, {{recipientEmployeeName}}, {{firstName}}, {{lastName}},
  {{employeeCode}}, {{employeeEmail}}, {{departmentName}},
  {{designationName}}, {{managerName}}, {{joiningDate}},
  {{yearsOfService}}, {{subjectEmployeeName}},
  {{subjectEmployeeFirstName}}, {{subjectEmployeeLastName}},
  {{subjectEmployeeCode}}, {{occasionName}}, {{organisationName}},
  {{organisationEmail}}, {{currentYear}}
- In TEAM templates the employee placeholders refer to the recipient and the
  subjectEmployee placeholders refer to the celebrating employee.
- Avoid unsupported template syntax such as dollar-brace expressions, double
  square brackets, percent-brace tags and Thymeleaf th: attributes.

5. ZIP
- Package all HTML files under templates/ and all local images under assets/.
- Use unique HTML file names.
- Reference local images as assets/file-name.png.
- Keep every file under 10 MB.
- Return the mapping CSV and the ZIP, plus a short list of what you assumed.
- Check that every mapping row points to an existing HTML file before answering.

My occasion list:
[paste your list here]

My organisation name:
[add it]

Tone:
[add it, for example warm and professional]</code></pre>
                </div>

                <div class="guide-callout guide-callout-danger">
                    <strong>Protect company data.</strong>
                    <p>Do not paste employee names, email addresses, salary data or other personal data
                        into an external AI tool. The prompt only needs occasion names, tone and brand
                        details.</p>
                </div>

                <h3>Supported placeholders</h3>
                <p>These are all 19 placeholders the template contract accepts. SellsHRMS rejects any
                    other name with "Unsupported greeting template placeholder".</p>
                <table class="table guide-table guide-table-compact">
                    <thead><tr><th scope="col">Placeholder</th><th scope="col">What it shows</th><th scope="col">Best audience</th></tr></thead>
                    <tbody>
                        <tr><td><code>{{employeeName}}</code></td><td>Recipient full name (falls back to employee code)</td><td>All</td></tr>
                        <tr><td><code>{{recipientEmployeeName}}</code></td><td>Recipient full name</td><td>All</td></tr>
                        <tr><td><code>{{firstName}}</code></td><td>Recipient first name</td><td>PERSONAL</td></tr>
                        <tr><td><code>{{lastName}}</code></td><td>Recipient last name</td><td>All</td></tr>
                        <tr><td><code>{{employeeCode}}</code></td><td>Recipient employee code</td><td>All</td></tr>
                        <tr><td><code>{{employeeEmail}}</code></td><td>Recipient work email</td><td>All</td></tr>
                        <tr><td><code>{{departmentName}}</code></td><td>Recipient department</td><td>All</td></tr>
                        <tr><td><code>{{designationName}}</code></td><td>Recipient job title</td><td>All</td></tr>
                        <tr><td><code>{{managerName}}</code></td><td>Recipient reporting manager</td><td>All</td></tr>
                        <tr><td><code>{{joiningDate}}</code></td><td>Recipient joining date, YYYY-MM-DD</td><td>All</td></tr>
                        <tr><td><code>{{yearsOfService}}</code></td><td>Completed years since joining</td><td>PERSONAL</td></tr>
                        <tr><td><code>{{subjectEmployeeName}}</code></td><td>Full name of the celebrating employee</td><td>TEAM</td></tr>
                        <tr><td><code>{{subjectEmployeeFirstName}}</code></td><td>Celebrating employee first name</td><td>TEAM</td></tr>
                        <tr><td><code>{{subjectEmployeeLastName}}</code></td><td>Celebrating employee last name</td><td>TEAM</td></tr>
                        <tr><td><code>{{subjectEmployeeCode}}</code></td><td>Celebrating employee code</td><td>TEAM</td></tr>
                        <tr><td><code>{{occasionName}}</code></td><td>Name of the occasion saved in SellsHRMS</td><td>All</td></tr>
                        <tr><td><code>{{organisationName}}</code></td><td>Organisation name</td><td>All</td></tr>
                        <tr><td><code>{{organisationEmail}}</code></td><td>Organisation contact email</td><td>All</td></tr>
                        <tr><td><code>{{currentYear}}</code></td><td>Current year in the occasion timezone</td><td>All</td></tr>
                    </tbody>
                </table>
                <a class="guide-inline-link"
                   href="${pageContext.request.contextPath}/assets/guides/greetings/placeholder-reference.csv"
                   download>Download the placeholder reference</a>

                <details class="guide-details">
                    <summary>Technical detail: what the template validator allows</summary>
                    <ul class="guide-list">
                        <li>Only these elements survive sanitisation: a, p, br, strong, b, em, i, u, ul,
                            ol, li, blockquote, h1-h4, hr, div, span, table, thead, tbody, tfoot, tr, td,
                            th and img.</li>
                        <li>Scripts, styles, iframes, forms, media, SVG and other embedded content are
                            rejected, not silently cleaned.</li>
                        <li>Event handlers such as onclick and any attribute containing braces are rejected.</li>
                        <li>Images and links must use https. A link may also use http, mailto or tel.
                            Local image paths are rewritten only when the image is inside the ZIP.</li>
                        <li>Class and id attributes are outside the allowlist and are stripped.</li>
                        <li>Subjects may be 1-500 characters and may contain supported placeholders.
                            HTML may be up to 1,000,000 characters.</li>
                    </ul>
                </details>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="c">
                    <span>Mark Step 3 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-d" data-guide-step="d" aria-labelledby="stepDTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 4</span>
                    <div>
                        <h2 id="stepDTitle">Map templates to occasions and audiences</h2>
                        <p>The mapping file connects an occasion key and an audience to one HTML file inside
                            the ZIP.</p>
                    </div>
                </header>

                <div class="guide-code-head">
                    <h3>Mapping columns</h3>
                    <a class="btn btn-sm btn-outline-primary"
                       href="${pageContext.request.contextPath}/api/org-admin/greetings/bulk/templates/mapping/template">
                        <i class="fa-solid fa-download me-1" aria-hidden="true"></i>Built-in template
                    </a>
                </div>
                <table class="table guide-table guide-table-compact">
                    <thead><tr><th scope="col">Column</th><th scope="col">Meaning</th><th scope="col">Example</th></tr></thead>
                    <tbody>
                        <tr><td><code>occasionKey</code></td><td>Exact key that already exists in this organisation</td><td><code>EMPLOYEE_BIRTHDAY</code></td></tr>
                        <tr><td><code>audience</code></td><td>PERSONAL, TEAM or ORGANISATION</td><td><code>TEAM</code></td></tr>
                        <tr><td><code>subject</code></td><td>Email subject, up to 500 characters, placeholders allowed</td><td><code>Celebrating {{subjectEmployeeName}}</code></td></tr>
                        <tr><td><code>htmlFile</code></td><td>Path or file name of an HTML file inside the ZIP</td><td><code>templates/birthday-team.html</code></td></tr>
                    </tbody>
                </table>

                <div class="guide-two-col">
                    <div>
                        <h3>Audience behaviour</h3>
                        <table class="table guide-table guide-table-compact guide-audience-table">
                            <thead><tr><th scope="col">Audience</th><th scope="col">Who receives it</th></tr></thead>
                            <tbody>
                                <tr><td><code>PERSONAL</code></td><td>The employee the occasion is about</td></tr>
                                <tr><td><code>TEAM</code></td><td>All other active employees; the celebrating employee is excluded</td></tr>
                                <tr><td><code>ORGANISATION</code></td><td>All active employees with a valid email</td></tr>
                            </tbody>
                        </table>
                        <p class="guide-small">Recipients with a missing or invalid email are skipped and
                            reported. Duplicate email addresses receive one delivery. There is no fallback:
                            if no TEAM template exists for an employee occasion, only the PERSONAL email is
                            prepared.</p>
                    </div>
                    <div>
                        <h3>ZIP structure</h3>
<pre class="guide-pre"><code>templates.zip
  templates/
    diwali-organisation.html
    birthday-personal.html
    birthday-team.html
    anniversary-personal.html
  assets/
    logo.png
    celebration-banner.png</code></pre>
                        <p class="guide-small">The extractor reads <code>.html</code> and <code>.htm</code>
                            entries as templates and every other entry as a binary asset. Folder names are
                            not enforced, but this structure keeps things clear.</p>
                    </div>
                </div>

                <div class="guide-code-block">
                    <div class="guide-code-head">
                        <h3>Complete mapping sample</h3>
                        <div class="guide-code-actions">
                            <button type="button" class="btn btn-sm btn-outline-secondary"
                                    data-copy-target="mappingSample">Copy</button>
                            <a class="btn btn-sm btn-outline-primary"
                               href="${pageContext.request.contextPath}/assets/guides/greetings/template-mapping-sample.csv"
                               download>Download CSV</a>
                        </div>
                    </div>
<pre id="mappingSample"><code>occasionKey,audience,subject,htmlFile
DIWALI,ORGANISATION,Happy Diwali from {{organisationName}},templates/diwali-organisation.html
CHRISTMAS,ORGANISATION,Season's greetings from {{organisationName}},templates/christmas-organisation.html
EMPLOYEE_BIRTHDAY,PERSONAL,Happy birthday {{firstName}},templates/birthday-personal.html
EMPLOYEE_BIRTHDAY,TEAM,Celebrating {{subjectEmployeeName}},templates/birthday-team.html
WORK_ANNIVERSARY,PERSONAL,Happy work anniversary {{firstName}},templates/anniversary-personal.html</code></pre>
                </div>

                <div class="guide-callout guide-callout-warning">
                    <strong>CSV does not support commas inside a field.</strong>
                    <p>The mapping parser splits on every comma. A subject like
                        <code>Happy Diwali, team</code> becomes two broken columns. Either remove the comma
                        or use an XLSX mapping file, which preserves the text.</p>
                </div>

                <details class="guide-details" open>
                    <summary>Mapping rules, replacement and duplicates</summary>
                    <ul class="guide-list">
                        <li>The first row is skipped when the header row contains "occasionkey"; other
                            header names are treated as data and rejected.</li>
                        <li>An unknown occasion key produces "Occasion not found for key: ...". Import the
                            occasions first, then map templates.</li>
                        <li>An HTML file is found by exact path first, then by file name. Two files with the
                            same name in different folders are ambiguous; keep names unique.</li>
                        <li>A blank <code>htmlFile</code> uses the first HTML file found in the ZIP.</li>
                        <li>One occasion can have different templates for different audiences. Each
                            occasion-key and audience pair has at most one saved template.</li>
                        <li>If a template already exists for that pair, preview reports
                            REPLACEMENT_REQUIRED. The in-app import always replaces after you confirm.</li>
                        <li>Two rows for the same occasion and audience in one file both validate in
                            preview; on import the later row wins.</li>
                        <li>HTML files are sanitised again at import time. Passing preview does not skip the
                            safety checks.</li>
                    </ul>
                </details>

                <div class="guide-actions-row">
                    <a class="btn btn-outline-primary"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/greeting-starter-pack.zip"
                       download>
                        <i class="fa-solid fa-box-open me-2" aria-hidden="true"></i>Download sample ZIP and CSV
                    </a>
                </div>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="d">
                    <span>Mark Step 4 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-e" data-guide-step="e" aria-labelledby="stepETitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 5</span>
                    <div>
                        <h2 id="stepETitle">Upload, preview and import</h2>
                        <p>Preview is a dry run for template saving, but it is not completely side-effect
                            free. Read the warning below before you upload.</p>
                    </div>
                </header>

                <div class="guide-callout guide-callout-warning">
                    <strong>Preview uploads local images.</strong>
                    <p>When a template references a local image such as <code>assets/logo.png</code>,
                        preview extracts it from the ZIP and stores it in the organisation's greeting image
                        library. No template is saved, but the image asset is created. Remote https images
                        are not downloaded.</p>
                </div>

                <ol class="guide-steps-list guide-steps-numbered">
                    <li>Download the occasion sample from Step 2.</li>
                    <li>Open <strong>Import occasions</strong>, upload or paste the rows and preview.</li>
                    <li>Fix INVALID rows, then confirm. Check the occasions appear under Your occasions.</li>
                    <li>Prepare the mapping CSV and the ZIP from Steps 3 and 4.</li>
                    <li>Open <strong>Bulk template import</strong> and choose both files.</li>
                    <li>Press <strong>Preview mapping</strong>.</li>
                    <li>Review every row: VALID, REPLACEMENT_REQUIRED or INVALID.</li>
                    <li>Fix INVALID rows in the files and preview again.</li>
                    <li>Press <strong>Import valid rows</strong>. Existing templates for the same occasion
                        and audience are replaced.</li>
                    <li>Open the occasion card and choose <strong>Design template</strong> to confirm the
                        saved template and its audience tabs.</li>
                    <li>Enable the occasion only when SMTP is ready and you intend to deliver.</li>
                </ol>

                <div class="guide-two-col">
                    <article class="guide-mini-card">
                        <h3>Preview</h3>
                        <ul class="guide-list">
                            <li>Reads both files and validates each row.</li>
                            <li>Sanitises HTML exactly like the designer.</li>
                            <li>Uploads local ZIP images to the asset library.</li>
                            <li>Does not create or replace templates.</li>
                            <li>Reports REPLACEMENT_REQUIRED for existing pairs.</li>
                        </ul>
                    </article>
                    <article class="guide-mini-card">
                        <h3>Import</h3>
                        <ul class="guide-list">
                            <li>Repeats all preview validation.</li>
                            <li>Saves each valid template as a custom template.</li>
                            <li>Skips invalid rows and keeps valid ones.</li>
                            <li>Replaces an existing template for the same pair.</li>
                            <li>Does not send any email.</li>
                        </ul>
                    </article>
                </div>

                <table class="table guide-table guide-table-compact">
                    <caption>Status meanings</caption>
                    <thead><tr><th scope="col">Status</th><th scope="col">Meaning</th><th scope="col">What to do</th></tr></thead>
                    <tbody>
                        <tr><td><span class="guide-badge is-yes">VALID</span></td><td>Row can be imported</td><td>Nothing</td></tr>
                        <tr><td><span class="guide-badge is-warn">REPLACEMENT_REQUIRED</span></td><td>A template already exists for this pair</td><td>Confirm import if replacing is intended</td></tr>
                        <tr><td><span class="guide-badge is-warn">SKIPPED</span></td><td>Existing template and replace was not set</td><td>Use the in-app import, which replaces</td></tr>
                        <tr><td><span class="guide-badge is-no">INVALID</span></td><td>Validation failed for this row</td><td>Read the message, fix the file, preview again</td></tr>
                        <tr><td><span class="guide-badge is-yes">CREATED</span></td><td>Template was saved during import</td><td>Review it in the designer</td></tr>
                    </tbody>
                </table>

                <details class="guide-details">
                    <summary>Technical detail: what happens to invalid rows</summary>
                    <p>Mapping rows are processed independently. One invalid row does not stop valid rows
                        from importing. The confirmation summary reports created, skipped and invalid
                        counts, and the table keeps the per-row message. A whole request fails only when the
                        mapping file is missing, empty, or cannot be read.</p>
                </details>

                <div class="guide-actions-row">
                    <a class="btn btn-outline-primary"
                       href="${pageContext.request.contextPath}/org/employee-greetings?action=import-templates">
                        <i class="fa-solid fa-envelopes-bulk me-2" aria-hidden="true"></i>Open bulk template import
                    </a>
                </div>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="e">
                    <span>Mark Step 5 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-f" data-guide-step="f" aria-labelledby="stepFTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 6</span>
                    <div>
                        <h2 id="stepFTitle">Employee birthdays and work anniversaries</h2>
                        <p>Configure once for everyone. SellsHRMS then creates and maintains each employee's
                            future greeting dates.</p>
                    </div>
                </header>

                <div class="guide-two-col">
                    <article class="guide-mini-card">
                        <h3>Employee Birthday</h3>
                        <ul class="guide-list">
                            <li>Source: employee date of birth.</li>
                            <li>One occasion, key <code>EMPLOYEE_BIRTHDAY</code>.</li>
                            <li>Day and month only is supported when the birth year is uncertain.</li>
                            <li>Missing birth dates are reported, not guessed.</li>
                        </ul>
                    </article>
                    <article class="guide-mini-card">
                        <h3>Work Anniversary</h3>
                        <ul class="guide-list">
                            <li>Source: employee joining date.</li>
                            <li>One occasion, key <code>WORK_ANNIVERSARY</code>.</li>
                            <li>Correcting a joining date updates future occurrences.</li>
                            <li>Missing joining dates are reported.</li>
                        </ul>
                    </article>
                </div>

                <h3>Configure for all employees</h3>
                <ol class="guide-steps-list guide-steps-numbered">
                    <li>Confirm both employee occasions exist on the Employee Greetings page. If not,
                        import them with Step 2.</li>
                    <li>Open the <strong>Employee occasions</strong> section.</li>
                    <li>Press <strong>Configure for all employees</strong>. This covers active,
                        non-deleted employees only.</li>
                    <li>Review the rows: missing dates, unverified birth dates and needs-correction flags.</li>
                    <li>Correct real data errors with <strong>Review</strong> or use
                        <strong>Bulk corrections</strong>.</li>
                    <li>Press <strong>Sync future dates</strong> after a bulk correction or joining-date
                        change.</li>
                </ol>

                <div class="guide-callout guide-callout-info">
                    <strong>Running Configure again is safe.</strong>
                    <p>Existing employee configurations are preserved and only missing ones are added. The
                        result panel reports how many configurations were created and how many already
                        existed, plus how many schedules were created, updated or cancelled.</p>
                </div>

                <h3>Official date versus celebration override</h3>
                <table class="table guide-table guide-table-compact">
                    <thead><tr><th scope="col">Concept</th><th scope="col">What it changes</th><th scope="col">When to use it</th></tr></thead>
                    <tbody>
                        <tr><td><strong>Official employee date</strong></td>
                            <td>The employee record: date of birth or joining date.</td>
                            <td>The recorded date is genuinely wrong. This affects all uses of that employee
                                date.</td></tr>
                        <tr><td><strong>Celebration-date override</strong></td>
                            <td>Only this employee's celebration date for this occasion. The official record
                                is untouched.</td>
                            <td>The greeting should go out on a different day, for example a celebration
                                moved to a working day.</td></tr>
                    </tbody>
                </table>
                <p>The override always wins. Removing it immediately restores the official date. An
                    override requires a reason and is saved with who set it and when.</p>

                <div class="guide-two-col">
                    <div>
                        <h3>Date accuracy</h3>
                        <table class="table guide-table guide-table-compact">
                            <thead><tr><th scope="col">Value</th><th scope="col">Meaning</th></tr></thead>
                            <tbody>
                                <tr><td><code>FULL_DATE</code></td><td>The complete date is known, including the year.</td></tr>
                                <tr><td><code>DAY_MONTH_ONLY</code></td><td>Only day and month are known. The year is ignored and no age is inferred.</td></tr>
                            </tbody>
                        </table>
                        <p class="guide-small">Age is never shown for birthdays. A missing birth year cannot
                            produce a wrong age or a wrong celebration day.</p>
                    </div>
                    <div>
                        <h3>Verification status</h3>
                        <table class="table guide-table guide-table-compact">
                            <thead><tr><th scope="col">Status</th><th scope="col">Meaning</th></tr></thead>
                            <tbody>
                                <tr><td><code>UNVERIFIED</code></td><td>Not yet checked. Birthdays without an override stay flagged for review.</td></tr>
                                <tr><td><code>VERIFIED</code></td><td>Checked and correct for a full date.</td></tr>
                                <tr><td><code>NEEDS_CORRECTION</code></td><td>Known to be wrong or doubtful; fix the date.</td></tr>
                                <tr><td><code>DAY_MONTH_CONFIRMED</code></td><td>Day and month checked; year intentionally unknown.</td></tr>
                            </tbody>
                        </table>
                        <p class="guide-small">Choosing VERIFIED while accuracy is day-and-month-only becomes
                            DAY_MONTH_CONFIRMED. Switching back to a full date resets that confirmation to
                            UNVERIFIED so the new date is checked again.</p>
                    </div>
                </div>

                <h3>Bulk corrections</h3>
                <p>Bulk corrections use a CSV or XLSX file with this order:</p>
                <pre class="guide-pre"><code>employeeCode,occasionKey,date,applyTo,dateAccuracy,verificationStatus,reason
EMP001,EMPLOYEE_BIRTHDAY,1994-08-21,OFFICIAL,FULL_DATE,VERIFIED,
EMP002,WORK_ANNIVERSARY,2021-04-12,CELEBRATION,FULL_DATE,,Joined mid-year</code></pre>
                <ul class="guide-list">
                    <li><code>applyTo</code> is OFFICIAL or CELEBRATION. Blank means OFFICIAL.</li>
                    <li>A CELEBRATION row requires a reason; the reason is required by the override rule.</li>
                    <li>Official dates cannot be in the future.</li>
                    <li>Duplicate employee-and-occasion pairs in one file are rejected.</li>
                    <li>Preview first. Only VALID rows are applied when you confirm.</li>
                </ul>

                <h3>Automatic synchronisation</h3>
                <table class="table guide-table guide-table-compact">
                    <thead><tr><th scope="col">Event</th><th scope="col">What happens</th></tr></thead>
                    <tbody>
                        <tr><td>Employee created, updated or status changed</td>
                            <td>Both employee occasions are configured if needed and future dates are reconciled.</td></tr>
                        <tr><td>Occasion enabled, disabled or rescheduled</td>
                            <td>Future occurrences for configured employees are reconciled.</td></tr>
                        <tr><td>Joining date corrected</td>
                            <td>Future anniversary dates move. Already sent greetings and their history are not rewritten.</td></tr>
                        <tr><td>Employee deactivated</td>
                            <td>Future pending occurrences are cancelled. Re-activating revives them if the date is still ahead.</td></tr>
                        <tr><td>Employee soft-deleted</td>
                            <td>The employee leaves the review list. The delete action does not reconcile existing future occurrences, so deactivate first if they must be cancelled.</td></tr>
                        <tr><td>Configure for all employees</td>
                            <td>Creates only missing configurations; safe to run again.</td></tr>
                        <tr><td>Sync future dates</td>
                            <td>Reconciles every configured employee without creating duplicate rows.</td></tr>
                    </tbody>
                </table>

                <details class="guide-details">
                    <summary>Technical detail: dates, timing and leap day</summary>
                    <ul class="guide-list">
                        <li>Occurrences are generated for the current year and the next year.</li>
                        <li>Employee greetings use a local send time of 09:00 by default, in the occasion
                            timezone (falling back to the organisation timezone, then UTC).</li>
                        <li>29 February birthdays follow the platform leap-day policy: celebrate on 28
                            February, celebrate on 1 March, or skip the year. The default is 28 February.</li>
                        <li>Occurrences that already have a sent, processing, retrying or unknown delivery
                            are protected from rescheduling and cancellation.</li>
                        <li>When the effective date has already passed, a pending occurrence for the current
                            year is cancelled rather than sent late.</li>
                    </ul>
                </details>

                <div class="guide-callout guide-callout-warning">
                    <strong>Do not create one occasion per employee.</strong>
                    <p>Adding a separate occasion for each person breaks the employee occasion flow. Use
                        the two shared employee occasions and let Configure for all employees build the
                        per-employee configuration and schedule.</p>
                </div>

                <div class="guide-actions-row">
                    <a class="btn btn-outline-primary"
                       href="${pageContext.request.contextPath}/org/employee-greetings?action=employee-occasions">
                        <i class="fa-solid fa-users-gear me-2" aria-hidden="true"></i>Open Employee occasions
                    </a>
                </div>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="f">
                    <span>Mark Step 6 complete</span>
                </label>
            </section>

            <section class="guide-step" id="step-g" data-guide-step="g" aria-labelledby="stepGTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number">Step 7</span>
                    <div>
                        <h2 id="stepGTitle">Troubleshooting</h2>
                        <p>Start with the exact message. It usually names the file, key or placeholder that
                            needs attention.</p>
                    </div>
                </header>

                <table class="table guide-table guide-table-compact guide-troubleshooting">
                    <thead><tr><th scope="col">Problem</th><th scope="col">Likely cause</th><th scope="col">Fix</th></tr></thead>
                    <tbody>
                        <tr><td>Occasion not found for key</td><td>The mapping uses a key that does not exist in this organisation.</td>
                            <td>Import the occasion first. Check the key on the occasion card; keys do not change when a name is edited.</td></tr>
                        <tr><td>Occasion key mismatch</td><td>The name was changed after import, or the key was guessed.</td>
                            <td>Use the actual key from the occasion card, for example <code>EMPLOYEE_BIRTHDAY</code>.</td></tr>
                        <tr><td>HTML file not found in ZIP</td><td>The htmlFile path or file name is wrong, or the file is not in the ZIP.</td>
                            <td>Use the exact path inside the ZIP. Keep file names unique.</td></tr>
                        <tr><td>Scripts and embedded content are not allowed</td><td>The template contains script, style, iframe, form, SVG or similar.</td>
                            <td>Remove the element. Use inline CSS on allowed elements instead.</td></tr>
                        <tr><td>Unsupported greeting template placeholder</td><td>A placeholder is misspelled or not in the 19-name contract.</td>
                            <td>Use the placeholder table in Step 3. Remove braces from anything else.</td></tr>
                        <tr><td>Placeholders are only supported in greeting text</td><td>A placeholder appears inside an attribute such as an image alt or link.</td>
                            <td>Move it into visible text.</td></tr>
                        <tr><td>Unsafe URL scheme</td><td>An image uses http, a relative remote URL, or a link uses a disallowed scheme.</td>
                            <td>Use https for images and links. Local images must exist in the ZIP.</td></tr>
                        <tr><td>Active CSS content and CSS URLs are not allowed</td><td>Inline CSS uses url(), expression(), @import or behaviour.</td>
                            <td>Remove those declarations.</td></tr>
                        <tr><td>Incorrect audience</td><td>A TEAM template is mapped to PERSONAL or the subject placeholders are used in PERSONAL.</td>
                            <td>PERSONAL goes to the celebrating employee; TEAM goes to colleagues and should use subjectEmployee placeholders.</td></tr>
                        <tr><td>CSV parsing failure or broken subject</td><td>A field contains a comma or a quoted comma.</td>
                            <td>Remove commas from CSV. Use XLSX when a subject or name needs a comma.</td></tr>
                        <tr><td>REPLACEMENT_REQUIRED</td><td>A template already exists for that occasion and audience.</td>
                            <td>Confirm the import if replacement is intended, or remove the row.</td></tr>
                        <tr><td>Occasion import row failed but the occasion exists</td>
                            <td>The row asked for <code>enabled=Yes</code> and no active SMTP configuration was available. Creation succeeded before enabling was rejected.</td>
                            <td>Do not re-import; the duplicate is skipped. Enable the occasion from its card after SMTP is ready.</td></tr>
                        <tr><td>Employee has no birth date</td><td>The employee record has no date of birth.</td>
                            <td>Add it in the employee record, or use Review to set the official date. The row shows "Missing birth date".</td></tr>
                        <tr><td>Employee has no joining date</td><td>The employee record has no date of joining.</td>
                            <td>Add it in the employee record or use the official-date correction. Anniversaries cannot be scheduled without it.</td></tr>
                        <tr><td>Birthday does not appear</td><td>No configuration, occasion disabled, date missing, or the employee is not active.</td>
                            <td>Press Configure for all employees, enable the occasion, fix missing dates. Check the Review column.</td></tr>
                        <tr><td>Incorrect celebration date</td><td>An override is set, or the official date is wrong.</td>
                            <td>Open the row. Remove the override to use the official date, or correct the official date if it is wrong.</td></tr>
                        <tr><td>Override takes precedence unexpectedly</td><td>A celebration override is active.</td>
                            <td>The celebration date column shows "Override". Remove it if the official date should be used.</td></tr>
                        <tr><td>Greeting was not sent</td><td>Delivery is disabled, the scheduler is off, SMTP is not ready, or the send time has not arrived.</td>
                            <td>Check SMTP readiness and ask your platform administrator about the delivery switch. Enabling an occasion never sends immediately.</td></tr>
                    </tbody>
                </table>

                <div class="guide-two-col">
                    <div class="guide-callout guide-callout-info">
                        <strong>Product behaviour, not user error</strong>
                        <p>Duplicate occasions are skipped by design. Preview uploading ZIP images is by
                            design. Existing templates are replaced only after confirmation. These are not
                            bugs.</p>
                    </div>
                    <div class="guide-callout guide-callout-warning">
                        <strong>Common user mistakes</strong>
                        <p>Using a guessed occasion key, putting commas in CSV, forgetting to import
                            occasions before mapping templates, or expecting enabling to send an email
                            straight away.</p>
                    </div>
                </div>

                <label class="guide-step-done">
                    <input type="checkbox" data-guide-step-done="g">
                    <span>Mark Step 7 complete</span>
                </label>
            </section>

            <section class="guide-step guide-downloads" id="downloads" aria-labelledby="downloadsTitle">
                <header class="guide-step-head">
                    <span class="guide-step-number"><i class="fa-solid fa-download" aria-hidden="true"></i></span>
                    <div>
                        <h2 id="downloadsTitle">Downloadable starter pack</h2>
                        <p>Every sample below was built from the current importer contract and is intended
                            to be previewed before use.</p>
                    </div>
                </header>

                <div class="guide-download-grid">
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/greeting-starter-pack.zip"
                       download>
                        <i class="fa-solid fa-file-zipper" aria-hidden="true"></i>
                        <strong>Complete starter pack</strong>
                        <span>ZIP with mapping CSV, five templates, images and reference files</span>
                    </a>
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/occasions-sample.csv"
                       download>
                        <i class="fa-solid fa-table-list" aria-hidden="true"></i>
                        <strong>Occasions CSV</strong>
                        <span>Diwali, Christmas, Republic Day, Employee Birthday, Work Anniversary</span>
                    </a>
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/template-mapping-sample.csv"
                       download>
                        <i class="fa-solid fa-diagram-project" aria-hidden="true"></i>
                        <strong>Template mapping CSV</strong>
                        <span>Five rows covering PERSONAL, TEAM and ORGANISATION</span>
                    </a>
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/placeholder-reference.csv"
                       download>
                        <i class="fa-solid fa-code" aria-hidden="true"></i>
                        <strong>Placeholder reference</strong>
                        <span>All 19 supported template variables</span>
                    </a>
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/setup-checklist.txt"
                       download>
                        <i class="fa-solid fa-clipboard-check" aria-hidden="true"></i>
                        <strong>Setup checklist</strong>
                        <span>Printable manual checklist for the whole process</span>
                    </a>
                    <a class="guide-download-card"
                       href="${pageContext.request.contextPath}/assets/guides/greetings/README.txt"
                       download>
                        <i class="fa-solid fa-book-open" aria-hidden="true"></i>
                        <strong>Starter pack README</strong>
                        <span>How the files fit together and import notes</span>
                    </a>
                </div>

                <h3>Individual HTML templates</h3>
                <ul class="guide-download-links">
                    <li><a href="${pageContext.request.contextPath}/assets/guides/greetings/templates/birthday-personal.html" download>Birthday &middot; PERSONAL</a></li>
                    <li><a href="${pageContext.request.contextPath}/assets/guides/greetings/templates/birthday-team.html" download>Birthday &middot; TEAM</a></li>
                    <li><a href="${pageContext.request.contextPath}/assets/guides/greetings/templates/anniversary-personal.html" download>Work anniversary &middot; PERSONAL</a></li>
                    <li><a href="${pageContext.request.contextPath}/assets/guides/greetings/templates/diwali-organisation.html" download>Diwali &middot; ORGANISATION</a></li>
                    <li><a href="${pageContext.request.contextPath}/assets/guides/greetings/templates/christmas-organisation.html" download>Christmas &middot; ORGANISATION</a></li>
                </ul>

                <p class="guide-small">These samples use the same safety rules as the designer. If you
                    import them into an organisation that already has a template for the same occasion and
                    audience, that template is replaced after confirmation.</p>
            </section>

            <footer class="guide-footnote">
                <strong>One rule above all others:</strong> preview in SellsHRMS before you import. This
                guide documents the current implementation, but the preview and validation messages are
                always the final authority.
            </footer>
        </div>
    </div>


</section>
