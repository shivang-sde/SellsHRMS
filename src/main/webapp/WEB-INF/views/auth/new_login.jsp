
<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="en">

<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <meta name="theme-color" content="#ffffff">

    <title>Login | SellsHRMS</title>

    <!-- Google Fonts -->
    <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap"
          rel="stylesheet">

    <!-- Font Awesome -->
    <link rel="stylesheet"
          href="https://cdnjs.cloudflare.com/ajax/libs/font-awesome/6.5.1/css/all.min.css">

    <!-- Bootstrap 5.3 -->
    <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css"
          rel="stylesheet">

    <link rel="stylesheet"
          href="${pageContext.request.contextPath}/css/design-system/design-tokens.css">

    <style>
        :root {
            --primary: var(--hrms-ink);
            --primary-dark: var(--zinc-800);
            --primary-light: var(--hrms-line-soft);
            --navy: var(--hrms-ink);
            --text: var(--hrms-ink);
            --muted: var(--hrms-muted);
            --border: var(--hrms-line);
            --surface: var(--hrms-surface);
        }

        * {
            box-sizing: border-box;
        }

        html {
            min-height: 100%;
        }

        body {
            margin: 0;
            min-height: 100vh;
            min-height: 100svh;
            font-family: var(--hrms-font-sans);
            color: var(--text);
            background: var(--hrms-canvas);
        }

        /* =========================================
           MAIN LAYOUT
        ========================================= */

        .auth-wrapper {
            display: flex;
            width: 100%;
            min-height: 100vh;
            min-height: 100svh;
            overflow: hidden;
            background: var(--surface);
        }

        /* =========================================
           LEFT HERO SECTION
        ========================================= */

        .auth-hero {
            position: relative;
            isolation: isolate;
            flex: 1 1 auto;
            min-width: 0;
            min-height: 100vh;
            min-height: 100svh;
            display: flex;
            align-items: center;
            padding: clamp(30px, 5vw, 80px);
            overflow: hidden;
            background: var(--hrms-surface-soft);
        }

        .hero-illustration {
            position: absolute;
            inset: 0;
            z-index: -2;
            display: block;
            width: 100%;
            height: 100%;
            max-width: none;
            max-height: none;
            margin: 0;
            object-fit: cover;
            object-position: 65% center;
        }

        .auth-hero::before {
            content: "";
            position: absolute;
            inset: 0;
            z-index: -1;
            background: linear-gradient(
                90deg,
                rgba(250, 250, 250, 0.97) 0%,
                rgba(250, 250, 250, 0.91) 32%,
                rgba(250, 250, 250, 0.53) 57%,
                rgba(250, 250, 250, 0.05) 100%
            );
        }

        .hero-content {
            position: relative;
            z-index: 2;
            width: 100%;
            max-width: 470px;
            margin-top: -20px;
            text-align: left;
        }

        .hero-brand {
            display: flex;
            align-items: center;
            gap: 11px;
            margin-bottom: 42px;
            color: var(--navy);
            font-size: 25px;
            font-weight: 800;
            letter-spacing: -1px;
        }

        .hero-brand i {
            color: var(--primary);
            font-size: 30px;
        }

        .hero-badge {
            display: inline-flex;
            align-items: center;
            gap: 9px;
            padding: 9px 15px;
            margin-bottom: 23px;
            border: 1px solid var(--hrms-line);
            border-radius: var(--hrms-radius-pill);
            background: rgba(255, 255, 255, 0.78);
            color: var(--primary-dark);
            font-size: var(--hrms-text-2xs);
            font-weight: var(--hrms-weight-bold);
            letter-spacing: 0.06em;
            text-transform: uppercase;
            box-shadow: var(--hrms-shadow-sm);
        }

        .hero-title {
            max-width: 460px;
            margin: 0 0 17px;
            color: var(--navy);
            font-size: clamp(34px, 3.4vw, 53px);
            font-weight: var(--hrms-weight-extrabold);
            line-height: 1.12;
            letter-spacing: -2px;
        }

        .hero-subtitle {
            max-width: 390px;
            margin: 0;
            color: var(--hrms-ink-2);
            font-size: var(--hrms-text-lg);
            line-height: 1.8;
            font-weight: var(--hrms-weight-medium);
        }

        .hero-features {
            display: grid;
            grid-template-columns: repeat(3, minmax(0, 1fr));
            gap: 11px;
            max-width: 430px;
            margin-top: 32px;
        }

        .hero-feature {
            min-height: 82px;
            display: flex;
            flex-direction: column;
            justify-content: center;
            align-items: flex-start;
            gap: 9px;
            padding: 12px;
            border: 1px solid var(--hrms-line);
            border-radius: var(--hrms-radius-lg);
            background: rgba(255, 255, 255, 0.69);
            backdrop-filter: blur(10px);
            color: var(--hrms-ink-2);
            font-size: var(--hrms-text-2xs);
            line-height: 1.4;
            font-weight: var(--hrms-weight-semibold);
        }

        .hero-feature i {
            color: var(--primary);
            font-size: 19px;
        }

        .hero-trust {
            display: inline-flex;
            align-items: center;
            gap: 9px;
            margin-top: 28px;
            padding: 11px 17px;
            border-radius: var(--hrms-radius-pill);
            background: var(--primary);
            color: var(--hrms-inverse);
            font-size: var(--hrms-text-2xs);
            font-weight: var(--hrms-weight-semibold);
            box-shadow: var(--hrms-shadow-md);
        }

        /* =========================================
           RIGHT LOGIN SECTION
        ========================================= */

        .auth-form-side {
            flex: 0 0 470px;
            width: 470px;
            max-width: 100%;
            min-width: 0;
            min-height: 100vh;
            min-height: 100svh;
            display: flex;
            flex-direction: column;
            justify-content: center;
            align-items: center;
            padding: 40px;
            position: relative;
            z-index: 2;
            background: var(--surface);
            border-left: 1px solid var(--hrms-line-soft);
            box-shadow: var(--hrms-shadow-md);
        }

        .login-container-inner {
            width: 100%;
            max-width: 365px;
            margin: auto;
        }

        /* Brand */

        .brand-logo {
            height: 46px;
            margin-bottom: 37px;
            display: flex;
            align-items: center;
        }

        .brand-logo img {
            display: block;
            height: 100%;
            width: auto;
            max-width: 190px;
            object-fit: contain;
        }

        .brand-logo-text {
            color: var(--navy);
            font-size: 27px;
            font-weight: 800;
            letter-spacing: -1.3px;
        }

        .brand-logo-text span {
            color: var(--primary);
        }

        /* Login heading */

        .login-header {
            margin-bottom: 28px;
        }

        .login-header h2 {
            margin: 0 0 9px;
            color: var(--navy);
            font-size: 29px;
            line-height: 1.3;
            letter-spacing: -1px;
            font-weight: var(--hrms-weight-bold);
        }

        .login-header p {
            margin: 0;
            color: var(--hrms-muted);
            font-size: var(--hrms-text-sm);
            line-height: 1.7;
        }

        /* Form fields */

        .form-label {
            display: block;
            margin-bottom: 9px;
            color: var(--hrms-ink-2);
            font-size: var(--hrms-text-sm);
            font-weight: var(--hrms-weight-semibold);
        }

        .form-control {
            width: 100%;
            min-height: var(--hrms-control-height-lg);
            padding: 12px 15px;
            border: 1px solid var(--border);
            border-radius: var(--hrms-radius-sm);
            background: var(--hrms-surface-soft);
            color: var(--text);
            font-size: var(--hrms-text-sm);
            box-shadow: none;
            transition: border-color 0.2s ease,
                        box-shadow 0.2s ease,
                        background 0.2s ease;
        }

        .form-control::placeholder {
            color: var(--hrms-muted);
        }

        .form-control:focus {
            border-color: var(--hrms-ink);
            background: var(--surface);
            box-shadow: var(--hrms-focus-ring);
            outline: none;
        }

        .password-toggle {
            position: relative;
        }

        .password-toggle .form-control {
            padding-right: 48px;
        }

        .toggle-btn {
            position: absolute;
            top: 50%;
            right: 14px;
            transform: translateY(-50%);
            padding: 6px;
            border: none;
            background: transparent;
            color: var(--hrms-faint);
            cursor: pointer;
            font-size: 15px;
        }

        .toggle-btn:hover {
            color: var(--primary);
        }

        /* Forgot password */

        .login-options {
            display: flex;
            justify-content: flex-end;
            align-items: center;
            margin-top: -7px;
            margin-bottom: 22px;
        }

        .login-options a {
            color: var(--primary);
            font-size: var(--hrms-text-xs);
            font-weight: var(--hrms-weight-semibold);
            text-decoration: none;
        }

        .login-options a:hover {
            text-decoration: underline;
        }

        /* Login button */

        .btn-login {
            width: 100%;
            min-height: var(--hrms-control-height-lg);
            display: flex;
            justify-content: center;
            align-items: center;
            gap: 10px;
            margin-top: 5px;
            padding: 12px 18px;
            border: 1px solid var(--primary);
            border-radius: var(--hrms-radius-sm);
            background: var(--hrms-ink);
            color: var(--hrms-inverse);
            font-size: var(--hrms-text-md);
            font-weight: var(--hrms-weight-bold);
            box-shadow: var(--hrms-shadow-sm);
            transition: background-color var(--hrms-transition), border-color var(--hrms-transition), box-shadow var(--hrms-transition), transform var(--hrms-transition);
        }

        .btn-login:hover:not(:disabled) {
            border-color: var(--primary-dark);
            background: var(--zinc-800);
            transform: translateY(-1px);
            box-shadow: var(--hrms-shadow-md);
            color: var(--hrms-inverse);
        }

        .btn-login:active:not(:disabled) {
            transform: translateY(0);
        }

        .btn-login:disabled {
            opacity: 1;
            color: var(--hrms-ink-2);
            background: var(--hrms-line-strong);
            border-color: var(--hrms-line-strong);
            box-shadow: none;
            cursor: not-allowed;
        }

        .btn-login .spinner-border {
            display: none;
        }

        .btn-login.loading .spinner-border {
            display: inline-block;
        }

        .btn-login.loading span:not(.spinner-border) {
            display: none;
        }

        /* =========================================
           OTP VERIFICATION
        ========================================= */

        #otpLoginPanel {
            padding: 22px;
            border: 1px solid var(--hrms-line);
            border-radius: var(--hrms-radius-xl);
            background: var(--hrms-surface-soft);
        }

        #otpLoginPanel h3 {
            color: var(--navy);
        }

        #otpCode {
            text-align: center;
            font-size: var(--hrms-text-2xl);
            font-weight: var(--hrms-weight-bold);
            letter-spacing: 0.35em;
            font-variant-numeric: tabular-nums;
        }

        #resendOtpBtn,
        #cancelOtpBtn {
            font-size: var(--hrms-text-xs);
        }

        #resendOtpBtn:not(:disabled) {
            color: var(--primary);
        }

        /* Footer */

        .form-footer {
            margin-top: 28px;
            text-align: center;
            font-size: var(--hrms-text-xs);
        }

        .form-footer p {
            margin: 0;
            color: var(--hrms-muted);
        }

        .form-footer a {
            color: var(--primary);
            font-weight: var(--hrms-weight-semibold);
            text-decoration: none;
        }

        .form-footer a:hover {
            text-decoration: underline;
        }

        /* Messages */

        .alert {
            padding: 12px 14px;
            margin-bottom: 18px;
            border-radius: var(--hrms-radius-md);
            font-size: var(--hrms-text-xs);
        }

        /* Forgot password modal */

        #forgotPasswordModal .modal-content {
            border: none;
            border-radius: var(--hrms-radius-xl) !important;
        }

        #forgotPasswordModal .btn-dark {
            background: var(--primary);
            border-color: var(--primary);
        }

        #forgotPasswordModal .btn-dark:hover {
            background: var(--primary-dark);
        }

        /* =========================================
           TABLET
        ========================================= */

        @media (max-width: 900px) {
            .auth-wrapper {
                flex-direction: column;
                overflow: visible;
            }

            .auth-hero {
                flex: none;
                width: 100%;
                min-height: 300px;
                min-height: 300px;
                padding: 35px 40px;
                align-items: center;
            }

            .auth-hero::before {
                background: linear-gradient(
                    90deg,
                    rgba(250, 250, 250, 0.97),
                    rgba(250, 250, 250, 0.83) 55%,
                    rgba(250, 250, 250, 0.24)
                );
            }

            .hero-content {
                margin: 0;
                max-width: 480px;
            }

            .hero-brand {
                margin-bottom: 20px;
            }

            .hero-title {
                max-width: 450px;
                font-size: 38px;
            }

            .hero-subtitle {
                max-width: 410px;
                font-size: 13px;
            }

            .hero-features {
                margin-top: 20px;
                gap: 8px;
            }

            .hero-feature {
                min-height: 65px;
                padding: 9px;
                font-size: 10px;
            }

            .hero-feature i {
                font-size: 16px;
            }

            .hero-trust {
                margin-top: 16px;
            }

            .auth-form-side {
                flex: none;
                width: 100%;
                min-height: auto;
                padding: 45px 25px 55px;
                border-left: none;
                border-top: 1px solid var(--hrms-line-soft);
                box-shadow: none;
            }

            .login-container-inner {
                max-width: 440px;
            }

            .brand-logo {
                margin-bottom: 25px;
            }
        }

        /* =========================================
           MOBILE
        ========================================= */

        @media (max-width: 575px) {
            body {
                background: var(--surface);
            }

            .auth-wrapper {
                min-height: 100vh;
                min-height: 100svh;
            }

            .auth-hero {
                min-height: 205px;
                height: 205px;
                padding: 23px 22px;
                align-items: flex-end;
            }

            .hero-illustration {
                object-position: 72% 35%;
            }

            .auth-hero::before {
                background: linear-gradient(
                    90deg,
                    rgba(250, 250, 250, 0.94),
                    rgba(250, 250, 250, 0.76) 55%,
                    rgba(250, 250, 250, 0.12)
                );
            }

            .hero-content {
                max-width: 280px;
                margin: 0;
            }

            .hero-brand {
                margin-bottom: 12px;
                font-size: 19px;
            }

            .hero-brand i {
                font-size: 22px;
            }

            .hero-badge {
                padding: 6px 10px;
                margin-bottom: 9px;
                font-size: 9px;
            }

            .hero-title {
                max-width: 270px;
                margin-bottom: 6px;
                font-size: 25px;
                line-height: 1.15;
                letter-spacing: -0.8px;
            }

            .hero-subtitle {
                max-width: 260px;
                font-size: 11px;
                line-height: 1.5;
            }

            .hero-features,
            .hero-trust {
                display: none;
            }

            .auth-form-side {
                width: 100%;
                min-height: auto;
                flex: 1 0 auto;
                padding: 30px 23px 35px;
                justify-content: flex-start;
            }

            .login-container-inner {
                max-width: 100%;
            }

            .brand-logo {
                height: 39px;
                margin-bottom: 28px;
            }

            .brand-logo-text {
                font-size: 24px;
            }

            .login-header {
                margin-bottom: 25px;
            }

            .login-header h2 {
                font-size: 25px;
            }

            .login-header p {
                font-size: 12px;
            }

            .form-control {
                min-height: var(--hrms-control-height-lg);
            }

            .btn-login {
                min-height: var(--hrms-control-height-lg);
            }

            .form-footer {
                margin-top: 25px;
            }

            #otpLoginPanel {
                padding: 16px;
            }

            #forgotPasswordModal .modal-dialog {
                margin: 12px;
            }
        }

        /* Very small mobile */

        @media (max-width: 360px) {
            .auth-hero {
                min-height: 180px;
                height: 180px;
                padding: 17px;
            }

            .hero-title {
                font-size: 22px;
            }

            .hero-subtitle {
                font-size: 10px;
            }

            .auth-form-side {
                padding: 25px 18px 30px;
            }

            .login-header h2 {
                font-size: 23px;
            }

            .form-label {
                font-size: 12px;
            }
        }

        /* Short-height desktop */

        @media (min-width: 901px) and (max-height: 760px) {
            .auth-hero {
                padding-top: 25px;
                padding-bottom: 25px;
            }

            .hero-content {
                margin-top: 0;
            }

            .hero-title {
                font-size: 34px;
            }

            .hero-features {
                margin-top: 20px;
            }

            .hero-trust {
                margin-top: 16px;
            }

            .auth-form-side {
                padding-top: 22px;
                padding-bottom: 22px;
            }

            .brand-logo {
                margin-bottom: 22px;
            }

            .login-header {
                margin-bottom: 22px;
            }

            .form-footer {
                margin-top: 20px;
            }
        }

        /* Accessibility */

        @media (prefers-reduced-motion: reduce) {
            *,
            *::before,
            *::after {
                scroll-behavior: auto !important;
                animation-duration: 0.01ms !important;
                animation-iteration-count: 1 !important;
                transition-duration: 0.01ms !important;
            }
        }
    </style>
<!-- Phase 5.7-B: CSRF token for login/JavaScript calls -->
<c:if test="${not empty _csrf}"><meta name="_csrf" content="${_csrf.token}"><meta name="_csrf_header" content="${_csrf.headerName}"></c:if>
</head>

<body>

<div class="auth-wrapper">

    <!-- =====================================
         LEFT HERO / BRANDING
    ====================================== -->

    <section class="auth-hero">

        <img
            src="/images/login_page-hrm.png"
            alt="Professional HR team"
            class="hero-illustration"
        >

        <div class="hero-content">

            <div class="hero-brand">
                <i class="fa-solid fa-users"></i>
                <span>HRMS</span>
            </div>

            <div class="hero-badge">
                <i class="fa-solid fa-sparkles"></i>
                Workforce Platform
            </div>

            <h1 class="hero-title">
                Empower People.<br>
                Build a Better Workplace.
            </h1>

            <p class="hero-subtitle">
                Simplify workforce management with intelligent
                HR technology designed for modern organizations.
            </p>

            <div class="hero-features">

                <div class="hero-feature">
                    <i class="fa-solid fa-users"></i>
                    <span>Employee Management</span>
                </div>

                <div class="hero-feature">
                    <i class="fa-solid fa-calendar-check"></i>
                    <span>Attendance Tracking</span>
                </div>

                <div class="hero-feature">
                    <i class="fa-solid fa-money-check-dollar"></i>
                    <span>Payroll Management</span>
                </div>

                <div class="hero-feature">
                    <i class="fa-solid fa-calendar-days"></i>
                    <span>Leave Management</span>
                </div>

                <div class="hero-feature">
                    <i class="fa-solid fa-chart-line"></i>
                    <span>HR Analytics</span>
                </div>

                <div class="hero-feature">
                    <i class="fa-solid fa-laptop"></i>
                    <span>Employee Self Service</span>
                </div>

            </div>

            <div class="hero-trust">
                <i class="fa-solid fa-shield-halved"></i>
                Smart HR. Stronger Teams.
            </div>

        </div>
    </section>


    <!-- =====================================
         RIGHT LOGIN SECTION
    ====================================== -->

    <section class="auth-form-side">

        <div class="login-container-inner">

            <!-- Organization Logo -->

            <!-- <div class="brand-logo">

                <c:choose>
                    <c:when test="${not empty orgLogo}">
                        <img src="${orgLogo}" alt="Organization Logo">
                    </c:when>

                    <c:otherwise>
                        <span class="brand-logo-text">
                            Sells<span>HRMS</span>
                        </span>
                    </c:otherwise>
                </c:choose>

            </div> -->


            <!-- Login Heading -->

            <div class="login-header">
                <h2>Welcome Back!</h2>
                <p>Sign in to access your HRMS account</p>
            </div>


            <!-- Login Messages -->

            <div id="loginMessage" aria-live="polite"></div>


            <!-- =================================
                 PASSWORD LOGIN FORM
            ================================== -->

            <form id="loginForm">

                <div class="mb-3">

                    <label for="email" class="form-label">
                        Email Address
                    </label>

                    <input
                        type="email"
                        class="form-control"
                        id="email"
                        placeholder="name@company.com"
                        required
                        autocomplete="username"
                    >

                </div>


                <div class="mb-4">

                    <label for="password" class="form-label">
                        Password
                    </label>

                    <div class="password-toggle">

                        <input
                            type="password"
                            class="form-control"
                            id="password"
                            placeholder="Enter your password"
                            required
                            autocomplete="current-password"
                        >

                        <button
                            type="button"
                            class="toggle-btn"
                            id="togglePassword"
                            aria-label="Toggle password visibility"
                        >
                            <i class="fa-regular fa-eye"></i>
                        </button>

                    </div>

                </div>


                <!-- Forgot Password -->

                <div class="login-options">
                    <a href="#" id="forgotPasswordLink">
                        Forgot Password?
                    </a>
                </div>


                <!-- Sign In -->

                <button
                    type="submit"
                    class="btn btn-login"
                    id="loginBtn"
                >
                    <span
                        class="spinner-border spinner-border-sm"
                        role="status"
                        aria-hidden="true">
                    </span>

                    <span>
                        Sign In
                        <i class="fa-solid fa-arrow-right ms-1"></i>
                    </span>

                </button>

            </form>


            <!-- =================================
                 OTP VERIFICATION PANEL
            ================================== -->

            <section
                id="otpLoginPanel"
                class="d-none mt-2"
                aria-live="polite"
            >

                <div class="d-flex align-items-center gap-2 mb-2">

                    <i class="fa-solid fa-envelope-circle-check text-primary"></i>

                    <h3 class="h6 fw-bold mb-0">
                        Verify your sign-in
                    </h3>

                </div>


                <p class="text-muted small mb-3">
                    Enter the six-digit code sent to
                    <strong class="text-dark" id="otpDestination"></strong>.
                    It expires in five minutes.
                </p>


                <div id="otpMessage" aria-live="polite"></div>


                <form id="otpVerificationForm">

                    <div class="mb-3">

                        <label for="otpCode" class="form-label">
                            Email verification code
                        </label>

                        <input
                            type="text"
                            class="form-control"
                            id="otpCode"
                            inputmode="numeric"
                            autocomplete="one-time-code"
                            pattern="[0-9]{6}"
                            maxlength="6"
                            placeholder="000000"
                            required
                        >

                    </div>


                    <button
                        type="submit"
                        class="btn btn-login"
                        id="verifyOtpBtn"
                    >

                        <span
                            class="spinner-border spinner-border-sm"
                            role="status"
                            aria-hidden="true">
                        </span>

                        <span>
                            Verify and Sign In
                            <i class="fa-solid fa-arrow-right ms-1"></i>
                        </span>

                    </button>

                </form>


                <div class="d-flex justify-content-between align-items-center mt-3 small">

                    <button
                        type="button"
                        class="btn btn-link p-0 fw-semibold text-decoration-none"
                        id="resendOtpBtn"
                        disabled
                    >
                        Resend code
                    </button>


                    <button
                        type="button"
                        class="btn btn-link p-0 text-muted text-decoration-none"
                        id="cancelOtpBtn"
                    >
                        Restart login
                    </button>

                </div>


                <small
                    id="otpResendCountdown"
                    class="text-muted d-block mt-2">
                </small>

            </section>


            <!-- Desktop approval panel -->
            <section id="desktopApprovalPanel" class="d-none mt-2">
                <div class="alert alert-info small">
                    Approve sign-in for <strong>Sellspark Connect desktop app</strong>.
                    Open your Sellspark Connect desktop app, read the code shown there, and type it below.
                </div>
                <div id="desktopMsg" aria-live="polite"></div>
                <form id="desktopApprovalForm">
                    <div class="mb-3">
                        <label for="desktopUserCode" class="form-label">User code from desktop app</label>
                        <input type="text" class="form-control" id="desktopUserCode" placeholder="XXXX-XXXX" required>
                    </div>
                    <button type="submit" class="btn btn-login" id="approveDesktopBtn">
                        <span class="spinner-border spinner-border-sm" role="status" aria-hidden="true"></span>
                        <span>Approve <i class="fa-solid fa-arrow-right ms-1"></i></span>
                    </button>
                </form>
            </section>

            <!-- Footer -->

            <div class="form-footer">

                <p>
                    Don't have an account?
                    <a href="/public/onboard">
                        Click here to get started
                    </a>
                </p>

            </div>

        </div>

    </section>

</div>


<!-- =========================================
     FORGOT PASSWORD MODAL
========================================= -->

<div
    class="modal fade"
    id="forgotPasswordModal"
    tabindex="-1"
    aria-labelledby="forgotPasswordTitle"
    aria-hidden="true"
>

    <div class="modal-dialog modal-dialog-centered">

        <div class="modal-content shadow-lg">

            <div class="modal-header border-0 pb-0">

                <h5
                    class="modal-title fw-bold"
                    id="forgotPasswordTitle"
                >
                    Reset Password
                </h5>

                <button
                    type="button"
                    class="btn-close"
                    data-bs-dismiss="modal"
                    aria-label="Close">
                </button>

            </div>


            <div class="modal-body py-4">

                <p class="text-muted mb-4" style="font-size: 13px;">
                    Enter your registered email address and we'll
                    send you a link to reset your password.
                </p>

                <div class="mb-3">

                    <label for="forgotEmail" class="form-label">
                        Email Address
                    </label>

                    <input
                        type="email"
                        id="forgotEmail"
                        class="form-control"
                        placeholder="admin@yourorg.com"
                    >

                </div>

            </div>


            <div class="modal-footer border-0 pt-0">

                <button
                    type="button"
                    class="btn btn-link text-muted text-decoration-none"
                    data-bs-dismiss="modal"
                >
                    Cancel
                </button>

                <button
                    type="button"
                    class="btn btn-dark px-4 py-2"
                    id="submitForgot"
                                        style="border-radius: var(--hrms-radius-sm); font-weight: 600;">
                    Send Reset Link
                </button>

            </div>

        </div>

    </div>

</div>


<!-- =========================================
     JAVASCRIPT DEPENDENCIES
========================================= -->

<script src="https://code.jquery.com/jquery-3.6.0.min.js"></script>
<script src="${pageContext.request.contextPath}/js/utils/csrf.js"></script>

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>


<!-- =========================================
     EXISTING AUTHENTICATION JAVASCRIPT
========================================= -->

<script>
    $(document).ready(function () {

        let resendTimer = null;
        let desktopBound = false;

        // Desktop auth fragment handling: read attempt params, remove from URL, bind via begin.
        (function initDesktopAuth() {
            const hash = window.location.hash || '';
            if (!hash || hash.indexOf('desktop_auth=') === -1) return;
            const params = new URLSearchParams(hash.replace(/^#/, ''));
            const attemptId = params.get('desktop_auth');
            const state = params.get('desktop_state');
            if (window.history && window.history.replaceState) {
                window.history.replaceState(null, '', window.location.pathname + window.location.search);
            }
            if (!attemptId || !state) return;
            $.ajax({
                type: 'POST',
                url: '/api/hrms/connect-desktop/begin',
                contentType: 'application/json',
                data: JSON.stringify({ desktopAuth: attemptId, desktopState: state }),
                xhrFields: { withCredentials: true },
                success: function (res) {
                    if (res && res.ok) { desktopBound = true; }
                },
                error: function (jqXHR) {
                    const msg = jqXHR.responseJSON && (jqXHR.responseJSON.error || jqXHR.responseJSON.message);
                    showLoginMessage('Desktop sign-in request could not be verified. ' + (msg || 'Please start again from the desktop app.'));
                }
            });
        })();


        // =====================================
        // PASSWORD VISIBILITY TOGGLE
        // =====================================

        const togglePassword = document.querySelector("#togglePassword");
        const password = document.querySelector("#password");

        togglePassword.addEventListener("click", function () {

            const type = password.getAttribute("type") === "password"
                ? "text"
                : "password";

            password.setAttribute("type", type);

            const icon = this.querySelector("i");

            icon.classList.toggle("fa-eye");
            icon.classList.toggle("fa-eye-slash");

        });


        // =====================================
        // PASSWORD LOGIN
        // =====================================

        $("#loginForm").submit(function (e) {

            e.preventDefault();

            const btn = $("#loginBtn");
            const email = $("#email").val();
            const password = $("#password").val();
            const messageDiv = $("#loginMessage");

            messageDiv.empty();

            btn.addClass("loading").attr("disabled", true);

            $.ajax({

                type: "POST",

                url: "/api/auth/login",

                contentType: "application/json",

                data: JSON.stringify({
                    email: email,
                    password: password
                }),

                xhrFields: {
                    withCredentials: true
                },

                success: function (response) {

                    if (response.otpRequired) {

                        btn.removeClass("loading").attr("disabled", false);

                        $("#loginForm, .form-footer").addClass("d-none");

                        $("#otpLoginPanel").removeClass("d-none");

                        $("#otpDestination").text(
                            response.maskedEmail || "your registered email"
                        );

                        $("#otpCode").trigger("focus");

                        startResendCountdown(
                            response.resendAfterSeconds || 60
                        );

                        return;
                    }

                    redirectAfterLogin(response);

                },

                error: function (jqXHR) {

                    btn.removeClass("loading").attr("disabled", false);

                    const errorMsg = jqXHR.responseJSON
                        ? (
                            jqXHR.responseJSON.message ||
                            jqXHR.responseJSON.error
                        )
                        : null;

                    messageDiv.empty().append(
                        $("<div>")
                            .addClass("alert alert-danger")
                            .text(
                                errorMsg ||
                                "Invalid credentials. Please try again."
                            )
                    );

                }

            });

        });


        // =====================================
        // OTP VERIFICATION
        // =====================================

        $("#otpVerificationForm").submit(function (e) {

            e.preventDefault();

            const btn = $("#verifyOtpBtn")
                .addClass("loading")
                .prop("disabled", true);

            $("#otpMessage").empty();

            $.ajax({

                type: "POST",

                url: "/api/auth/otp/verify",

                contentType: "application/json",

                data: JSON.stringify({
                    otpCode: $("#otpCode").val()
                }),

                xhrFields: {
                    withCredentials: true
                },

                success: function (response) {

                    redirectAfterLogin(response);

                },

                error: function (jqXHR) {

                    const errorMsg = jqXHR.responseJSON
                        ? (
                            jqXHR.responseJSON.message ||
                            jqXHR.responseJSON.error
                        )
                        : null;

                    const message = errorMsg ||
                        "Unable to verify the code. Please try again.";

                    if (
                        (jqXHR.status === 401 || jqXHR.status === 429) &&
                        /start again|no longer valid/i.test(message)
                    ) {

                        restartLoginView();

                        showLoginMessage(message);

                    } else {

                        showOtpMessage(message);

                    }

                    if (/expired/i.test(message)) {
                        $("#otpCode").val("");
                    }

                },

                complete: function () {

                    btn.removeClass("loading").prop("disabled", false);

                }

            });

        });


        // =====================================
        // RESEND OTP
        // =====================================

        $("#resendOtpBtn").on("click", function () {

            const btn = $(this).prop("disabled", true);

            $.ajax({

                type: "POST",

                url: "/api/auth/otp/resend",

                xhrFields: {
                    withCredentials: true
                },

                success: function (response) {

                    showOtpMessage(
                        response.message ||
                        "A new verification code was sent.",
                        "success"
                    );

                    startResendCountdown(
                        response.resendAfterSeconds || 60
                    );

                },

                error: function (jqXHR) {

                    const errorMsg = jqXHR.responseJSON
                        ? (
                            jqXHR.responseJSON.message ||
                            jqXHR.responseJSON.error
                        )
                        : null;

                    showOtpMessage(
                        errorMsg ||
                        "Unable to resend the code. Please restart login."
                    );

                    const wait = jqXHR.responseJSON &&
                        jqXHR.responseJSON.retryAfterSeconds;

                    if (wait) {

                        startResendCountdown(wait);

                    } else if (jqXHR.status === 401) {

                        restartLoginView();

                        showLoginMessage(
                            errorMsg ||
                            "Login verification expired. Please start again."
                        );

                    } else {

                        btn.prop("disabled", false);

                    }

                }

            });

        });


        // =====================================
        // CANCEL OTP / RESTART LOGIN
        // =====================================

        $("#cancelOtpBtn").on("click", function () {

            $.ajax({

                type: "POST",

                url: "/api/auth/otp/cancel",

                xhrFields: {
                    withCredentials: true
                },

                complete: restartLoginView

            });

        });


        // =====================================
        // OTP MESSAGE
        // =====================================

        function showOtpMessage(message, type) {

            const alert = $("<div>")
                .addClass("alert alert-" + (type || "danger"))
                .text(message);

            $("#otpMessage").empty().append(alert);

        }


        // =====================================
        // LOGIN MESSAGE
        // =====================================

        function showLoginMessage(message) {

            const alert = $("<div>")
                .addClass("alert alert-danger")
                .text(message);

            $("#loginMessage").empty().append(alert);

        }


        // =====================================
        // OTP RESEND COUNTDOWN
        // =====================================

        function startResendCountdown(seconds) {

            if (resendTimer) {
                clearInterval(resendTimer);
            }

            let remaining = Math.max(0, Number(seconds) || 0);

            const button = $("#resendOtpBtn")
                .prop("disabled", remaining > 0);

            const update = function () {

                if (remaining <= 0) {

                    $("#otpResendCountdown").text("");

                    button.prop("disabled", false);

                    clearInterval(resendTimer);

                    resendTimer = null;

                    return;
                }

                $("#otpResendCountdown").text(
                    "You can request another code in " +
                    remaining +
                    " seconds."
                );

                remaining -= 1;

            };

            update();

            resendTimer = setInterval(update, 1000);

        }


        // =====================================
        // RESTART LOGIN VIEW
        // =====================================

        function restartLoginView() {

            if (resendTimer) {

                clearInterval(resendTimer);

                resendTimer = null;

            }

            $("#otpLoginPanel").addClass("d-none");

            $("#loginForm, .form-footer").removeClass("d-none");

            $("#otpCode").val("");

            $("#otpMessage").empty();

            $("#loginMessage").empty();

        }


        // =====================================
        // ROLE-BASED LOGIN REDIRECTION
        // =====================================

        function redirectAfterLogin(response) {

            if (desktopBound) {
                // Show explicit approval screen; no automatic authorization.
                $("#loginForm, .form-footer, #otpLoginPanel").addClass("d-none");
                $("#desktopApprovalPanel").removeClass("d-none");
                return;
            }

            if ($("#otpLoginPanel").is(":visible")) {

                showOtpMessage(
                    "Login successful! Redirecting...",
                    "success"
                );

            } else {

                $("#loginMessage").empty().append(
                    $("<div>")
                        .addClass("alert alert-success")
                        .text("Login successful! Redirecting...")
                );

            }

            setTimeout(() => {

                if (response.systemRole === 'SUPER_ADMIN') {

                    window.location.href = "/superadmin/dashboard";

                } else if (response.systemRole === 'ORG_ADMIN') {

                    window.location.href = "/org/dashboard";

                } else if (response.systemRole === 'ACCOUNTANT') {

                    window.location.href = "/accountant-panel";

                } else {

                    window.location.href = "/employee/dashboard";

                }

            }, 800);

        }


        // =====================================
        // FORGOT PASSWORD MODAL
        // =====================================

        $('#forgotPasswordLink').on('click', function (e) {

            e.preventDefault();

            const modal = new bootstrap.Modal(
                document.getElementById('forgotPasswordModal')
            );

            modal.show();

        });


        // =====================================
        // SUBMIT FORGOT PASSWORD
        // =====================================

        $('#submitForgot').on('click', function () {

            const email = $('#forgotEmail').val().trim();

            const btn = $(this);

            if (!email) {

                alert('Please enter your email address');

                return;

            }

            btn.attr("disabled", true).text("Sending...");

            $.ajax({

                url: '/api/auth/forgot-password',

                method: 'POST',

                contentType: 'application/json',

                data: JSON.stringify({
                    email: email
                }),

                success: function (res) {

                    alert(
                        res.message ||
                        'If this email is valid, a reset link has been sent.'
                    );

                    $('#forgotPasswordModal').modal('hide');

                },

                error: function (xhr) {

                    alert(
                        xhr.responseJSON?.message ||
                        'Something went wrong. Please try again later.'
                    );

                },

                complete: function () {

                    btn.attr("disabled", false)
                        .text("Send Reset Link");

                }

            });

                    });

            // Desktop approval submit
            $("#desktopApprovalForm").on("submit", function (e) {
                e.preventDefault();
                const btn = $("#approveDesktopBtn").addClass("loading").attr("disabled", true);
                $("#desktopMsg").empty();
                const userCode = $("#desktopUserCode").val();
                $.ajax({
                    type: "POST",
                    url: "/api/hrms/connect-desktop/authorize",
                    contentType: "application/json",
                    data: JSON.stringify({ userCode: userCode }),
                    xhrFields: { withCredentials: true },
                    success: function (response) {
                        if (response && response.callbackUrl) {
                            window.location.href = response.callbackUrl;
                        } else {
                            $("#desktopMsg").empty().append(
                                $("<div>").addClass("alert alert-danger").text("Approval failed. Please try again.")
                            );
                        }
                    },
                    error: function (jqXHR) {
                        const msg = jqXHR.responseJSON && (jqXHR.responseJSON.error || jqXHR.responseJSON.message);
                        $("#desktopMsg").empty().append(
                            $("<div>").addClass("alert alert-danger").text(msg || "Approval failed. Please try again.")
                        );
                    },
                    complete: function () {
                        btn.removeClass("loading").attr("disabled", false);
                    }
                });
            });

        });
</script>

</body>
</html>
