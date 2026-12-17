
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="description" content="Register your organisation on Sellspark HRMS and start your free trial.">
    <meta name="theme-color" content="#18181b">
    <title>Create your organisation | Sellspark HRMS</title>

    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
    <link rel="stylesheet" href="/plugins/bootstrap/css/bootstrap.min.css">
    <link rel="stylesheet" href="/css/design-system/design-tokens.css">
    <link rel="stylesheet" href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.0/css/all.min.css">
    <link rel="stylesheet" href="/css/public-onboard.css">
<!-- Phase 5.7-B: CSRF token for login/JavaScript calls -->
<c:if test="${not empty _csrf}"><meta name="_csrf" content="${_csrf.token}"><meta name="_csrf_header" content="${_csrf.headerName}"></c:if>
</head>

<body class="onboard-page">
    <main class="onboard-layout">

        <!-- Brand / trial information -->
        <aside class="onboard-aside">
            <div class="aside-inner">
                <a class="brand-lockup" href="/" aria-label="Sellspark HRMS home">
                    <span class="brand-mark"><i class="fas fa-layer-group"></i></span>
                    <span class="brand-name">sellspark<span>HRMS</span></span>
                </a>

                <div class="aside-content">
                    <div class="eyebrow">
                        <span class="eyebrow-dot"></span>
                        WORKFORCE MANAGEMENT, SIMPLIFIED
                    </div>

                    <h1>Build a better workplace, <span>starting today.</span></h1>
                    <p class="aside-description">
                        Bring your people, processes and everyday HR operations together
                        in one organised workspace.
                    </p>

                    <div class="trial-panel">
                        <div class="trial-panel-icon">
                            <i class="fas fa-gift"></i>
                        </div>
                        <div class="trial-panel-content">
                            <span class="trial-kicker">YOUR COMPLIMENTARY TRIAL</span>
                            <div class="trial-duration">6 months <span>free</span></div>
                            <p>Full access for up to 20 employees. No credit card required.</p>
                        </div>
                    </div>

                    <div class="benefit-list">
                        <div class="benefit-item">
                            <span class="benefit-icon"><i class="fas fa-check"></i></span>
                            <span>Set up your organisation in minutes</span>
                        </div>
                        <div class="benefit-item">
                            <span class="benefit-icon"><i class="fas fa-check"></i></span>
                            <span>Manage attendance, leave and employee records</span>
                        </div>
                        <div class="benefit-item">
                            <span class="benefit-icon"><i class="fas fa-check"></i></span>
                            <span>Upgrade when your organisation is ready</span>
                        </div>
                    </div>
                </div>

                <div class="aside-footer">
                    <span>© <span id="currentYear"></span> Sellspark HRMS</span>
                    <span class="secure-note"><i class="fas fa-lock"></i> Secure organisation registration</span>
                </div>
            </div>
        </aside>

        <!-- Registration form -->
        <section class="onboard-main">
            <div class="mobile-brand">
                <a class="brand-lockup" href="/" aria-label="Sellspark HRMS home">
                    <span class="brand-mark"><i class="fas fa-layer-group"></i></span>
                    <span class="brand-name">sellspark<span>HRMS</span></span>
                </a>
            </div>

            <div class="form-container">
                <header class="form-heading">
                    <div class="form-step-label">
                        <span class="step-indicator">01</span>
                        ORGANISATION SETUP
                    </div>
                    <h2>Create your workspace</h2>
                    <p>Enter your organisation details and create your administrator account.</p>
                </header>

                <form id="onboardForm" autocomplete="off" novalidate>
                    <!-- Organisation -->
                    <section class="form-section" aria-labelledby="organisationSectionTitle">
                        <div class="section-heading">
                            <div class="section-icon"><i class="fas fa-building"></i></div>
                            <div>
                                <h3 id="organisationSectionTitle">Organisation details</h3>
                                <p>Tell us a little about your organisation.</p>
                            </div>
                        </div>

                        <div class="row g-3">
                            <div class="col-12">
                                <label for="orgName" class="form-label">Organisation name <span class="required">*</span></label>
                                <input type="text" id="orgName" class="form-control"
                                       placeholder="e.g. Acme Technologies" required maxlength="150">
                            </div>

                            <div class="col-md-6">
                                <label for="prefix" class="form-label">Employee code prefix <span class="required">*</span></label>
                                <input type="text" id="prefix" class="form-control"
                                       placeholder="e.g. ACME" maxlength="6" required
                                       style="text-transform:uppercase" aria-describedby="prefixHelp">
                                <div class="field-meta" id="prefixHelp">
                                    Example employee code: <strong id="prefixExample">ACME001</strong>
                                    <span id="prefixStatus" class="prefix-status" aria-live="polite"></span>
                                </div>
                            </div>

                            <div class="col-md-6">
                                <label for="orgDomain" class="form-label">Organisation domain <span class="required">*</span></label>
                                <input type="text" id="orgDomain" class="form-control"
                                       placeholder="yourcompany.com" required maxlength="253"
                                       aria-describedby="domainHelp">
                                <div class="field-meta" id="domainHelp">Enter the domain without http:// or www.</div>
                            </div>

                            <div class="col-md-6">
                                <label for="orgTimeZone" class="form-label">Time zone <span class="required">*</span></label>
                                <select id="orgTimeZone" class="form-select" required>
                                    <option value="">Select time zone</option>
                                    <option value="Asia/Kolkata" selected>India Standard Time (IST)</option>
                                    <option value="America/New_York">Eastern Time (ET)</option>
                                    <option value="Europe/London">Greenwich Mean Time (GMT)</option>
                                    <option value="Asia/Dubai">Gulf Standard Time (GST)</option>
                                    <option value="Asia/Singapore">Singapore Time (SGT)</option>
                                    <option value="America/Los_Angeles">Pacific Time (PT)</option>
                                </select>
                            </div>

                            <div class="col-md-6">
                                <label for="orgEmail" class="form-label">Contact email <span class="required">*</span></label>
                                <input type="email" id="orgEmail" class="form-control"
                                       placeholder="hr@yourcompany.com" required maxlength="254">
                            </div>

                            <div class="col-md-6">
                                <label for="orgPhone" class="form-label">Contact phone</label>
                                <input type="tel" id="orgPhone" class="form-control"
                                       placeholder="+91 98765 43210" maxlength="25">
                            </div>

                            <div class="col-md-6">
                                <label for="logoFile" class="form-label">Organisation logo <span class="optional-label">Optional</span></label>
                                <div class="logo-upload">
                                    <input type="file" id="logoFile" class="form-control"
                                           accept="image/png,image/jpeg,image/webp,image/svg+xml">
                                    <input type="hidden" id="logoUrl">
                                    <div class="logo-preview-wrap" id="logoPreviewWrap">
                                        <img id="logoPreview" src="" alt="Organisation logo preview">
                                    </div>
                                </div>
                                <div class="field-meta">PNG, JPG, WEBP or SVG image.</div>
                            </div>
                        </div>
                    </section>

                    <div class="section-divider"></div>

                    <!-- Administrator -->
                    <section class="form-section" aria-labelledby="adminSectionTitle">
                        <div class="section-heading">
                            <div class="section-icon"><i class="fas fa-user-shield"></i></div>
                            <div>
                                <h3 id="adminSectionTitle">Administrator account</h3>
                                <p>These details will be used to access your workspace.</p>
                            </div>
                        </div>

                        <div class="row g-3">
                            <div class="col-md-6">
                                <label for="adminFullName" class="form-label">Full name <span class="required">*</span></label>
                                <input type="text" id="adminFullName" class="form-control"
                                       placeholder="e.g. John Doe" required maxlength="120">
                            </div>

                            <div class="col-md-6">
                                <label for="adminEmail" class="form-label">Administrator email <span class="required">*</span></label>
                                <input type="email" id="adminEmail" class="form-control"
                                       placeholder="admin@yourcompany.com" required maxlength="254">
                            </div>

                            <div class="col-md-6">
                                <label for="adminPassword" class="form-label">Password <span class="required">*</span></label>
                                <div class="password-field">
                                    <input type="password" id="adminPassword" class="form-control"
                                           placeholder="Create a password" required minlength="8"
                                           autocomplete="new-password" aria-describedby="pwHint">
                                    <button type="button" class="password-toggle" data-password-target="adminPassword"
                                            aria-label="Show password" aria-pressed="false">
                                        <i class="far fa-eye"></i>
                                    </button>
                                </div>
                                <div class="password-strength" aria-hidden="true">
                                    <span class="password-strength-fill" id="pwFill"></span>
                                </div>
                                <div class="field-meta password-hint" id="pwHint">Use at least 8 characters.</div>
                            </div>

                            <div class="col-md-6">
                                <label for="confirmPassword" class="form-label">Confirm password <span class="required">*</span></label>
                                <div class="password-field">
                                    <input type="password" id="confirmPassword" class="form-control"
                                           placeholder="Re-enter your password" required
                                           autocomplete="new-password">
                                    <button type="button" class="password-toggle" data-password-target="confirmPassword"
                                            aria-label="Show password" aria-pressed="false">
                                        <i class="far fa-eye"></i>
                                    </button>
                                </div>
                                <div class="field-meta" id="confirmPasswordHint" aria-live="polite">
                                    Re-enter the password to confirm it.
                                </div>
                            </div>
                        </div>
                    </section>

                    <div class="form-submit-area">
                        <div class="privacy-note">
                            <i class="fas fa-shield-alt"></i>
                            Your organisation information is used to set up your HRMS workspace.
                        </div>

                        <button type="submit" class="btn-onboard" id="onboardBtn">
                            <span class="btn-text"><i class="fas fa-arrow-right"></i> Create my organisation</span>
                            <span class="btn-loader" style="display:none">
                                <span class="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>
                                Creating your workspace...
                            </span>
                        </button>
                    </div>
                </form>

                <footer class="form-footer">
                    <span>Already have an account?</span>
                    <a href="/login">Sign in <i class="fas fa-arrow-right"></i></a>
                </footer>
            </div>
        </section>
    </main>

    <script src="https://code.jquery.com/jquery-3.6.0.min.js"></script>
<script src="${pageContext.request.contextPath}/js/utils/csrf.js"></script>
    <script src="/js/public-onboard.js"></script>
</body>
</html>
