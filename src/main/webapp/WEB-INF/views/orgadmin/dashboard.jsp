<%@ page contentType="text/html;charset=UTF-8" %>
    <%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
        <%@ taglib prefix="sec" uri="http://www.springframework.org/security/tags" %>
            <%@ taglib prefix="app" tagdir="/WEB-INF/tags" %>

                <style>
                    /* HR Command Centre — scoped to this page only */
                    .hrc-page {
                        --hrc-ink: #18181b;
                        --hrc-ink-2: #3f3f46;
                        --hrc-muted: #71717a;
                        --hrc-faint: #a1a1aa;
                        --hrc-line: #e4e4e7;
                        --hrc-line-soft: #f4f4f5;
                        --hrc-surface: #ffffff;
                        --hrc-success: #15803d;
                        --hrc-warn: #b45309;
                        --hrc-info: #1d4ed8;
                        --hrc-danger: #b91c1c;
                        max-width: 1440px;
                        margin: 0 auto;
                        color: var(--hrc-ink);
                        font-family: inherit;
                    }

                    /* ── Header ─────────────────────────────────────── */
                    .hrc-header {
                        display: flex;
                        justify-content: space-between;
                        align-items: flex-start;
                        gap: 1.5rem;
                        flex-wrap: wrap;
                        margin-bottom: 1.25rem;
                    }

                    .hrc-eyebrow {
                        display: flex;
                        align-items: center;
                        gap: 0.5rem;
                        font-size: 0.6875rem;
                        font-weight: 700;
                        letter-spacing: 0.12em;
                        text-transform: uppercase;
                        color: var(--hrc-muted);
                    }

                    .hrc-live-dot {
                        width: 6px;
                        height: 6px;
                        border-radius: 50%;
                        background: #10b981;
                        box-shadow: 0 0 0 3px rgba(16, 185, 129, 0.12);
                    }

                    .hrc-eyebrow-sep {
                        color: var(--hrc-line);
                    }

                    .hrc-header h1 {
                        font-size: clamp(1.45rem, 2.1vw, 1.85rem);
                        font-weight: 800;
                        letter-spacing: -0.03em;
                        line-height: 1.15;
                        margin: 0.45rem 0 0.3rem;
                    }

                    .hrc-header p {
                        margin: 0;
                        font-size: 0.875rem;
                        color: var(--hrc-muted);
                    }

                    .hrc-actions {
                        display: flex;
                        align-items: center;
                        gap: 0.5rem;
                        flex-wrap: wrap;
                    }

                    
.hrc-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 0.45rem;
    padding: 0.55rem 0.9rem;
    border: 1px solid var(--hrc-line);
    border-radius: 0.6rem;
    background: var(--hrc-surface);
    color: var(--hrc-ink-2);
    font-size: 0.8125rem;
    font-weight: 600;
    text-decoration: none;
    line-height: 1.4;
    cursor: pointer;
    transition: color 0.18s ease,
                background-color 0.18s ease,
                border-color 0.18s ease,
                box-shadow 0.18s ease,
                transform 0.18s ease;
}

.hrc-btn:hover {
    color: var(--hrc-ink);
    background: var(--hrc-surface);
    border-color: var(--hrc-faint);
    box-shadow: 0 6px 18px rgba(9, 9, 11, 0.06);
    transform: translateY(-1px);
}

.hrc-btn:focus-visible {
    outline: 2px solid var(--hrc-ink);
    outline-offset: 2px;
}

.hrc-btn:active {
    transform: translateY(0);
    box-shadow: none;
}

.hrc-btn i {
    font-size: 0.75rem;
    color: var(--hrc-muted);
}

/* Dark primary button: always light foreground */
.hrc-btn-primary,
.hrc-btn-primary:visited {
    background: var(--hrc-ink);
    border-color: var(--hrc-ink);
    color: #ffffff;
}

.hrc-btn-primary:hover,
.hrc-btn-primary:focus,
.hrc-btn-primary:active {
    background: #27272a;
    border-color: #27272a;
    color: #ffffff;
}

.hrc-btn-primary i {
    color: rgba(255, 255, 255, 0.85);
}

.hrc-btn-primary:focus-visible {
    outline-color: var(--hrc-ink);
}

/* Disabled state */
.hrc-btn:disabled,
.hrc-btn.disabled,
.hrc-btn[aria-disabled="true"] {
    opacity: 1;
    cursor: not-allowed;
    transform: none;
    box-shadow: none;
}

.hrc-btn-primary:disabled,
.hrc-btn-primary.disabled,
.hrc-btn-primary[aria-disabled="true"] {
    background: var(--hrc-ink);
    border-color: var(--hrc-ink);
    color: #ffffff;
}


                    /* ── KPI strip ──────────────────────────────────── */
                    .hrc-kpis {
                        display: grid;
                        grid-template-columns: repeat(5, minmax(0, 1fr));
                        gap: 0.75rem;
                        margin-bottom: 1.25rem;
                    }

                    .hrc-kpi {
                        position: relative;
                        display: block;
                        min-width: 0;
                        padding: 1rem 1.1rem;
                        background: var(--hrc-surface);
                        border: 1px solid var(--hrc-line);
                        border-radius: 0.875rem;
                        color: inherit;
                        text-decoration: none;
                        transition: border-color 0.18s ease, box-shadow 0.18s ease, transform 0.18s ease;
                    }

                    .hrc-kpi:hover {
                        color: inherit;
                        border-color: var(--hrc-faint);
                        box-shadow: 0 10px 28px rgba(9, 9, 11, 0.07);
                        transform: translateY(-1px);
                    }

                    .hrc-kpi-label {
                        display: block;
                        padding-right: 1.5rem;
                        font-size: 0.6875rem;
                        font-weight: 700;
                        letter-spacing: 0.06em;
                        text-transform: uppercase;
                        color: var(--hrc-muted);
                    }

                    .hrc-kpi-value {
                        display: block;
                        margin-top: 0.4rem;
                        font-size: 1.65rem;
                        font-weight: 800;
                        line-height: 1.05;
                        letter-spacing: -0.03em;
                    }

                    .hrc-kpi-meta {
                        display: block;
                        margin-top: 0.35rem;
                        font-size: 0.72rem;
                        color: var(--hrc-muted);
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-kpi-icon {
                        position: absolute;
                        top: 0.9rem;
                        right: 0.95rem;
                        font-size: 0.9rem;
                        color: var(--hrc-faint);
                    }

                    .hrc-kpi-icon.is-success { color: var(--hrc-success); }
                    .hrc-kpi-icon.is-warn { color: var(--hrc-warn); }
                    .hrc-kpi-icon.is-info { color: var(--hrc-info); }

                    /* ── Layout grid ────────────────────────────────── */
                    .hrc-grid {
                        display: grid;
                        grid-template-columns: repeat(12, minmax(0, 1fr));
                        gap: 1rem;
                        align-items: stretch;
                    }

                    .hrc-span-12 { grid-column: span 12; }
                    .hrc-span-8 { grid-column: span 8; }
                    .hrc-span-7 { grid-column: span 7; }
                    .hrc-span-5 { grid-column: span 5; }
                    .hrc-span-4 { grid-column: span 4; }

                    .hrc-panel {
                        min-width: 0;
                        padding: 1.1rem 1.2rem;
                        background: var(--hrc-surface);
                        border: 1px solid var(--hrc-line);
                        border-radius: 0.875rem;
                    }

                    .hrc-panel-head {
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                        gap: 0.75rem;
                        margin-bottom: 0.75rem;
                    }

                    .hrc-panel-title {
                        display: flex;
                        align-items: center;
                        gap: 0.5rem;
                        margin: 0;
                        font-size: 0.9375rem;
                        font-weight: 700;
                        letter-spacing: -0.01em;
                    }

                    .hrc-panel-title i {
                        color: var(--hrc-faint);
                        font-size: 0.8125rem;
                    }

                    .hrc-panel-link {
                        display: inline-flex;
                        align-items: center;
                        gap: 0.3rem;
                        font-size: 0.72rem;
                        font-weight: 600;
                        color: var(--hrc-muted);
                        text-decoration: none;
                        white-space: nowrap;
                    }

                    .hrc-panel-link:hover { color: var(--hrc-ink); }

                    .hrc-count-pill {
                        display: inline-flex;
                        align-items: center;
                        justify-content: center;
                        min-width: 1.35rem;
                        height: 1.35rem;
                        padding: 0 0.4rem;
                        border-radius: 999px;
                        background: var(--hrc-line-soft);
                        color: var(--hrc-ink-2);
                        font-size: 0.6875rem;
                        font-weight: 700;
                    }

                    .hrc-subhead {
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                        margin: 0.9rem 0 0.4rem;
                        font-size: 0.6875rem;
                        font-weight: 700;
                        letter-spacing: 0.07em;
                        text-transform: uppercase;
                        color: var(--hrc-faint);
                    }

                    .hrc-panel-head + .hrc-subhead { margin-top: 0; }

                    .hrc-inline-count {
                        font-size: 0.6875rem;
                        font-weight: 700;
                        color: var(--hrc-muted);
                    }

                    .hrc-scroll {
                        max-height: 12rem;
                        overflow-y: auto;
                    }

                    .hrc-scroll-sm {
                        max-height: 8.5rem;
                        overflow-y: auto;
                    }

                    /* ── Work queue ─────────────────────────────────── */
                    .hrc-queue-row {
                        display: flex;
                        align-items: center;
                        gap: 0.7rem;
                        padding: 0.65rem 0;
                        border-top: 1px solid var(--hrc-line-soft);
                    }

                    .hrc-queue-row:first-child { border-top: 0; padding-top: 0.15rem; }

                    .hrc-avatar {
                        display: inline-flex;
                        align-items: center;
                        justify-content: center;
                        flex-shrink: 0;
                        width: 2.1rem;
                        height: 2.1rem;
                        border-radius: 0.55rem;
                        background: var(--hrc-line-soft);
                        color: var(--hrc-ink-2);
                        font-size: 0.7rem;
                        font-weight: 700;
                    }

                    .hrc-avatar i { font-size: 0.7rem; color: var(--hrc-muted); }

                    .hrc-queue-main {
                        display: flex;
                        flex-direction: column;
                        min-width: 0;
                        flex: 1;
                    }

                    .hrc-queue-title {
                        font-size: 0.8125rem;
                        font-weight: 600;
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-queue-meta {
                        margin-top: 0.1rem;
                        font-size: 0.72rem;
                        color: var(--hrc-muted);
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-chip {
                        display: inline-flex;
                        align-items: center;
                        padding: 0.18rem 0.5rem;
                        border-radius: 999px;
                        background: var(--hrc-line-soft);
                        color: var(--hrc-ink-2);
                        font-size: 0.65rem;
                        font-weight: 600;
                        white-space: nowrap;
                    }

                    .hrc-chip-warn { background: #fffbeb; color: var(--hrc-warn); }
                    .hrc-chip-info { background: #eff6ff; color: var(--hrc-info); }
                    .hrc-chip-success { background: #f0fdf4; color: var(--hrc-success); }

                    .hrc-open-link {
                        font-size: 0.72rem;
                        font-weight: 600;
                        color: var(--hrc-ink);
                        text-decoration: none;
                        white-space: nowrap;
                    }

                    .hrc-open-link:hover { color: var(--hrc-info); }

                    .hrc-queue-note {
                        margin: 0.5rem 0 0;
                        font-size: 0.68rem;
                        color: var(--hrc-warn);
                    }

                    /* ── Today's operations ─────────────────────────── */
                    .hrc-attendance-top {
                        display: flex;
                        gap: 1.25rem;
                        margin-bottom: 0.8rem;
                    }

                    .hrc-attendance-big {
                        display: block;
                        font-size: 1.5rem;
                        font-weight: 800;
                        line-height: 1.1;
                        letter-spacing: -0.02em;
                    }

                    .hrc-attendance-label {
                        font-size: 0.7rem;
                        color: var(--hrc-muted);
                    }

                    .hrc-bar {
                        display: flex;
                        height: 0.45rem;
                        border-radius: 999px;
                        overflow: hidden;
                        background: var(--hrc-line-soft);
                    }

                    .hrc-bar > span {
                        display: block;
                        height: 100%;
                        width: 0;
                    }

                    .hrc-bar-present { background: #16a34a; }
                    .hrc-bar-leave { background: #d97706; }
                    .hrc-bar-unmarked { background: #d4d4d8; }

                    .hrc-legend {
                        display: flex;
                        flex-wrap: wrap;
                        gap: 0.75rem;
                        margin-top: 0.5rem;
                        font-size: 0.68rem;
                        color: var(--hrc-muted);
                    }

                    .hrc-legend span {
                        display: inline-flex;
                        align-items: center;
                        gap: 0.3rem;
                    }

                    .hrc-legend i {
                        width: 0.45rem;
                        height: 0.45rem;
                        border-radius: 50%;
                    }

                    .hrc-list {
                        list-style: none;
                        margin: 0;
                        padding: 0;
                    }

                    .hrc-list li {
                        display: flex;
                        align-items: center;
                        gap: 0.6rem;
                        padding: 0.45rem 0;
                        border-top: 1px solid var(--hrc-line-soft);
                        font-size: 0.75rem;
                    }

                    .hrc-list li:first-child { border-top: 0; }

                    .hrc-list-main {
                        display: flex;
                        flex-direction: column;
                        min-width: 0;
                        flex: 1;
                    }

                    .hrc-list-name {
                        font-weight: 600;
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-list-meta {
                        font-size: 0.68rem;
                        color: var(--hrc-muted);
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-list-side {
                        font-size: 0.68rem;
                        color: var(--hrc-muted);
                        white-space: nowrap;
                    }

                    /* ── Distribution ───────────────────────────────── */
                    .hrc-dist-row { margin-bottom: 0.65rem; }

                    .hrc-dist-top {
                        display: flex;
                        justify-content: space-between;
                        gap: 0.5rem;
                        margin-bottom: 0.25rem;
                        font-size: 0.72rem;
                    }

                    .hrc-dist-name {
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                        color: var(--hrc-ink-2);
                    }

                    .hrc-dist-value { font-weight: 700; }

                    .hrc-dist-bar {
                        height: 0.35rem;
                        border-radius: 999px;
                        background: var(--hrc-line-soft);
                        overflow: hidden;
                    }

                    .hrc-dist-fill {
                        height: 100%;
                        border-radius: 999px;
                        background: #3f3f46;
                    }

                    .hrc-dist-more {
                        margin-top: 0.4rem;
                        font-size: 0.68rem;
                        color: var(--hrc-muted);
                    }

                    /* ── Lifecycle / celebrations ───────────────────── */
                    .hrc-person {
                        display: flex;
                        align-items: center;
                        gap: 0.6rem;
                        padding: 0.4rem 0;
                        border-top: 1px solid var(--hrc-line-soft);
                    }

                    .hrc-person:first-child { border-top: 0; }

                    .hrc-person-avatar {
                        display: inline-flex;
                        align-items: center;
                        justify-content: center;
                        flex-shrink: 0;
                        width: 1.9rem;
                        height: 1.9rem;
                        border-radius: 50%;
                        background: var(--hrc-line-soft);
                        color: var(--hrc-ink-2);
                        font-size: 0.62rem;
                        font-weight: 700;
                        text-transform: uppercase;
                    }

                    .hrc-person-main {
                        display: flex;
                        flex-direction: column;
                        min-width: 0;
                    }

                    .hrc-person-name {
                        font-size: 0.78rem;
                        font-weight: 600;
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    .hrc-person-meta {
                        font-size: 0.68rem;
                        color: var(--hrc-muted);
                        white-space: nowrap;
                        overflow: hidden;
                        text-overflow: ellipsis;
                    }

                    /* Styles for markup rendered by dashboard-sections.js */
                    .hrc-panel .list-group {
                        margin: 0;
                    }

                    .hrc-panel .list-group-item {
                        padding: 0.5rem 0;
                        border: 0;
                        border-top: 1px solid var(--hrc-line-soft);
                        background: transparent;
                        font-size: 0.75rem;
                    }

                    .hrc-panel .list-group-item:first-child {
                        border-top: 0;
                        padding-top: 0;
                    }

                    .hrc-panel .list-group-item .fw-medium {
                        font-size: 0.78rem;
                        font-weight: 600 !important;
                    }

                    .hrc-panel .list-group-item .rounded-circle {
                        background: var(--hrc-line-soft) !important;
                    }

                    .hrc-panel .list-group-item .rounded-circle i {
                        color: var(--hrc-muted);
                    }

                    /* ── Workspace navigation ───────────────────────── */
                    .hrc-workspace-grid {
                        display: grid;
                        grid-template-columns: repeat(4, minmax(0, 1fr));
                        gap: 1rem 1.5rem;
                    }

                    .hrc-group-title {
                        margin: 0 0 0.35rem;
                        font-size: 0.6875rem;
                        font-weight: 700;
                        letter-spacing: 0.07em;
                        text-transform: uppercase;
                        color: var(--hrc-faint);
                    }

                    .hrc-link {
                        display: flex;
                        align-items: center;
                        gap: 0.5rem;
                        padding: 0.3rem 0;
                        border-radius: 0.35rem;
                        font-size: 0.78rem;
                        color: var(--hrc-ink-2);
                        text-decoration: none;
                    }

                    .hrc-link:hover { color: var(--hrc-ink); }

                    .hrc-link i {
                        width: 1rem;
                        text-align: center;
                        font-size: 0.7rem;
                        color: var(--hrc-faint);
                    }

                    /* ── Reports strip ──────────────────────────────── */
                    .hrc-reports {
                        display: flex;
                        align-items: center;
                        justify-content: space-between;
                        gap: 1rem;
                        flex-wrap: wrap;
                        padding: 1rem 1.2rem;
                        border: 1px solid #27272a;
                        border-radius: 0.875rem;
                        background: var(--hrc-ink);
                        color: #ffffff;
                    }

                    .hrc-reports-title {
                        font-size: 0.875rem;
                        font-weight: 700;
                    }

                    .hrc-reports p {
                        margin: 0.15rem 0 0;
                        font-size: 0.72rem;
                        color: #a1a1aa;
                    }

                    .hrc-report-links {
                        display: flex;
                        gap: 0.4rem;
                        flex-wrap: wrap;
                    }

                    .hrc-report-link {
                        padding: 0.35rem 0.65rem;
                        border: 1px solid #3f3f46;
                        border-radius: 0.45rem;
                        font-size: 0.72rem;
                        font-weight: 600;
                        color: #e4e4e7;
                        text-decoration: none;
                    }

                    .hrc-report-link:hover {
                        background: #27272a;
                        color: #ffffff;
                    }

                    /* ── States ─────────────────────────────────────── */
                    .hrc-placeholder,
                    .hrc-error {
                        margin: 0;
                        padding: 0.35rem 0;
                        font-size: 0.75rem;
                        color: var(--hrc-faint);
                    }

                    .hrc-error { color: var(--hrc-danger); }

                    .hrc-retry {
                        margin-top: 0.35rem;
                        padding: 0;
                        border: 0;
                        background: transparent;
                        color: var(--hrc-info);
                        font-size: 0.72rem;
                        font-weight: 600;
                    }

                    .hrc-retry:hover { text-decoration: underline; }

                    /* ── Responsive ─────────────────────────────────── */
                    @media (max-width: 1200px) {
                        .hrc-kpis { grid-template-columns: repeat(3, minmax(0, 1fr)); }
                        .hrc-span-7,
                        .hrc-span-5 { grid-column: span 12; }
                        .hrc-span-4 { grid-column: span 6; }
                        .hrc-workspace-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
                    }

                    @media (max-width: 992px) {
                        .hrc-span-8 { grid-column: span 12; }
                        .hrc-kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                        .hrc-workspace-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                    }

                    @media (max-width: 768px) {
                        .hrc-header { flex-direction: column; gap: 1rem; }
                        .hrc-actions { width: 100%; }
                        .hrc-kpis { grid-template-columns: repeat(2, minmax(0, 1fr)); }
                        .hrc-span-4,
                        .hrc-span-8 { grid-column: span 12; }
                        .hrc-panel { padding: 1rem; }
                        .hrc-attendance-top { gap: 1rem; }
                    }

                    @media (max-width: 480px) {
                        .hrc-kpis { grid-template-columns: 1fr; }
                        .hrc-workspace-grid { grid-template-columns: 1fr; }
                        .hrc-queue-row { flex-wrap: wrap; }
                        .hrc-queue-row .hrc-chip { display: none; }
                        .hrc-reports { align-items: flex-start; }
                    }
                </style>

                <div class="hrc-page">

                    <!-- Header -->
                    <header class="hrc-header">
                        <div>
                            <div class="hrc-eyebrow">
                                <span class="hrc-live-dot" aria-hidden="true"></span>
                                HR Command Centre
                                <span class="hrc-eyebrow-sep" aria-hidden="true">·</span>
                                <time id="hrcDate">Today</time>
                            </div>
                            <h1>Welcome back<c:if test="${not empty sessionScope.USER_NAME}">, <c:out
                                        value="${sessionScope.USER_NAME}" /></c:if>
                            </h1>
                            <p><span id="hrcOrgName">Your organisation</span> — workforce, attendance and pending HR
                                work in one place.</p>
                        </div>

                        <div class="hrc-actions">
                            <sec:authorize access="hasAnyAuthority('ORG_ADMIN', 'EMPLOYEE_CREATE')">
                                <app:ifModule code="EMPLOYEE">
                                    <a class="hrc-btn hrc-btn-primary"
                                        href="${pageContext.request.contextPath}/org/create-employee">
                                        <i class="fa-solid fa-user-plus" aria-hidden="true"></i> Add employee
                                    </a>
                                </app:ifModule>
                            </sec:authorize>
                            <app:ifModule code="ATTENDANCE">
                                <a class="hrc-btn" href="${pageContext.request.contextPath}/org/attendance">
                                    <i class="fa-solid fa-clock" aria-hidden="true"></i> Today's attendance
                                </a>
                            </app:ifModule>
                            <app:ifModule code="LEAVE">
                                <a class="hrc-btn" href="${pageContext.request.contextPath}/org/leaves">
                                    <i class="fa-solid fa-calendar-check" aria-hidden="true"></i> Review leave
                                </a>
                            </app:ifModule>
                        </div>
                    </header>

                    <!-- Workforce overview -->
                    <section class="hrc-kpis" aria-label="Workforce overview">
                        <a class="hrc-kpi" href="${pageContext.request.contextPath}/org/employees">
                            <span class="hrc-kpi-label">Workforce</span>
                            <span class="hrc-kpi-value" id="countEmployees">—</span>
                            <span class="hrc-kpi-meta"><span id="kpiActiveEmployees">—</span> active · <span
                                    id="kpiInactiveEmployees">—</span> other status</span>
                            <i class="fa-solid fa-users hrc-kpi-icon" aria-hidden="true"></i>
                        </a>

                        <a class="hrc-kpi" href="${pageContext.request.contextPath}/org/attendance">
                            <span class="hrc-kpi-label">Present today</span>
                            <span class="hrc-kpi-value" id="kpiPresentToday">—</span>
                            <span class="hrc-kpi-meta"><span id="kpiLateToday">—</span> late arrival(s)</span>
                            <i class="fa-solid fa-user-check hrc-kpi-icon is-success" aria-hidden="true"></i>
                        </a>

                        <a class="hrc-kpi" href="${pageContext.request.contextPath}/org/leaves">
                            <span class="hrc-kpi-label">On leave today</span>
                            <span class="hrc-kpi-value" id="kpiOnLeaveToday">—</span>
                            <span class="hrc-kpi-meta">Approved leave covering today</span>
                            <i class="fa-solid fa-umbrella-beach hrc-kpi-icon is-warn" aria-hidden="true"></i>
                        </a>

                        <a class="hrc-kpi" href="${pageContext.request.contextPath}/org/leaves">
                            <span class="hrc-kpi-label">Pending HR actions</span>
                            <span class="hrc-kpi-value" id="kpiPendingActions">—</span>
                            <span class="hrc-kpi-meta" id="kpiPendingBreakdown">Leave approvals and payruns</span>
                            <i class="fa-solid fa-inbox hrc-kpi-icon is-info" aria-hidden="true"></i>
                        </a>

                        <a class="hrc-kpi" href="${pageContext.request.contextPath}/org/departments">
                            <span class="hrc-kpi-label">Departments</span>
                            <span class="hrc-kpi-value" id="countDepartments">—</span>
                            <span class="hrc-kpi-meta">Seat capacity <span id="maxEmpLimit">--</span></span>
                            <i class="fa-solid fa-building hrc-kpi-icon" aria-hidden="true"></i>
                        </a>
                    </section>

                    <!-- Command centre grid -->
                    <div class="hrc-grid">
                        <!-- Pending HR actions -->
                        <section class="hrc-panel hrc-span-7" aria-labelledby="hrcActionsTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcActionsTitle">
                                    <i class="fa-solid fa-inbox" aria-hidden="true"></i>
                                    Pending HR actions
                                    <span class="hrc-count-pill" id="hrcPendingCount">—</span>
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/leaves">
                                    Leave queue <i class="fa-solid fa-arrow-right" aria-hidden="true"></i>
                                </a>
                            </div>
                            <div id="hrcActionQueue">
                                <p class="hrc-placeholder">Loading pending work…</p>
                            </div>
                        </section>

                        <!-- Today's operations -->
                        <section class="hrc-panel hrc-span-5" aria-labelledby="hrcTodayTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcTodayTitle">
                                    <i class="fa-solid fa-user-clock" aria-hidden="true"></i>
                                    Today's operations
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/attendance">
                                    Attendance <i class="fa-solid fa-arrow-right" aria-hidden="true"></i>
                                </a>
                            </div>

                            <div class="hrc-attendance-top">
                                <div>
                                    <span class="hrc-attendance-big" id="hrcPresentCount">—</span>
                                    <span class="hrc-attendance-label">present</span>
                                </div>
                                <div>
                                    <span class="hrc-attendance-big" id="hrcOnLeaveCount">—</span>
                                    <span class="hrc-attendance-label">on leave</span>
                                </div>
                                <div>
                                    <span class="hrc-attendance-big" id="hrcNotMarkedCount">—</span>
                                    <span class="hrc-attendance-label">no punch</span>
                                </div>
                            </div>

                            <div class="hrc-bar" id="hrcAttendanceBar" role="img"
                                aria-label="Attendance distribution for today">
                                <span class="hrc-bar-present" id="hrcBarPresent"></span>
                                <span class="hrc-bar-leave" id="hrcBarLeave"></span>
                                <span class="hrc-bar-unmarked" id="hrcBarUnmarked"></span>
                            </div>
                            <div class="hrc-legend" aria-hidden="true">
                                <span><i style="background:#16a34a"></i> Present</span>
                                <span><i style="background:#d97706"></i> On leave</span>
                                <span><i style="background:#d4d4d8"></i> No punch</span>
                            </div>

                            <div class="hrc-subhead">Late arrivals</div>
                            <div id="hrcLateList">
                                <p class="hrc-placeholder">Loading…</p>
                            </div>

                            <div class="hrc-subhead">On leave today</div>
                            <div id="hrcOnLeaveList">
                                <p class="hrc-placeholder">Loading…</p>
                            </div>
                        </section>


                        <!-- HR calendar & notices -->
                        <section class="hrc-panel hrc-span-8" aria-labelledby="hrcCalendarTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcCalendarTitle">
                                    <i class="fa-solid fa-calendar-days" aria-hidden="true"></i>
                                    HR calendar &amp; notices
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/holidays">
                                    Holidays
                                </a>
                            </div>

                            <div class="hrc-subhead">Upcoming holidays <span class="hrc-inline-count"
                                    id="holidaysCount">—</span></div>
                            <div id="holidayContainer" class="hrc-scroll hrc-scroll-sm">
                                <p class="hrc-placeholder">Loading holidays…</p>
                            </div>

                            <div class="hrc-subhead">Events &amp; notices <span class="hrc-inline-count"
                                    id="eventsCount">—</span></div>
                            <div id="eventsContainer" class="hrc-scroll hrc-scroll-sm">
                                <p class="hrc-placeholder">Loading events…</p>
                            </div>
                        </section>

                        <!-- Reminders -->
                        <section class="hrc-panel hrc-span-4" aria-labelledby="hrcRemindersTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcRemindersTitle">
                                    <i class="fa-solid fa-bell" aria-hidden="true"></i>
                                    Reminders
                                    <span class="hrc-count-pill" id="remindersCount">—</span>
                                </h2>
                            </div>
                            <div id="remindersContainer" class="hrc-scroll">
                                <p class="hrc-placeholder">Loading reminders…</p>
                            </div>
                        </section>
                       


                         <!-- Celebrations -->
                        <section class="hrc-panel hrc-span-4" aria-labelledby="hrcCelebrationsTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcCelebrationsTitle">
                                    <i class="fa-solid fa-cake-candles" aria-hidden="true"></i>
                                    Celebrations
                                </h2>
                                <a class="hrc-panel-link"
                                    href="${pageContext.request.contextPath}/org/employee-greetings">
                                    Greetings
                                </a>
                            </div>

                            <div class="hrc-subhead">Birthdays <span class="hrc-inline-count" id="birthdaysCount">—</span>
                            </div>
                            <div id="birthdaysContainer" class="hrc-scroll hrc-scroll-sm">
                                <p class="hrc-placeholder">Loading birthdays…</p>
                            </div>

                            <div class="hrc-subhead">Work anniversaries <span class="hrc-inline-count"
                                    id="anniversariesCount">—</span></div>
                            <div id="anniversaryContainer" class="hrc-scroll hrc-scroll-sm">
                                <p class="hrc-placeholder">Loading anniversaries…</p>
                            </div>
                        </section>


                        <!-- Employee lifecycle -->
                        <section class="hrc-panel hrc-span-4" aria-labelledby="hrcLifecycleTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcLifecycleTitle">
                                    <i class="fa-solid fa-seedling" aria-hidden="true"></i>
                                    Employee lifecycle
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/employees">
                                    Directory
                                </a>
                            </div>

                            <div class="hrc-subhead">Recent joiners <span class="hrc-inline-count"
                                    id="hrcJoinerCount">—</span></div>
                            <div id="hrcJoinersList">
                                <p class="hrc-placeholder">Loading joiners…</p>
                            </div>

                            <div class="hrc-subhead">Upcoming exits <span class="hrc-inline-count"
                                    id="hrcExitCount">—</span></div>
                            <div id="hrcExitsList">
                                <p class="hrc-placeholder">Loading exits…</p>
                            </div>
                        </section>

                        <!-- Workforce distribution -->
                        <section class="hrc-panel hrc-span-4" aria-labelledby="hrcDistributionTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcDistributionTitle">
                                    <i class="fa-solid fa-chart-simple" aria-hidden="true"></i>
                                    Workforce by department
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/departments">
                                    Manage
                                </a>
                            </div>
                            <div id="hrcDeptChart">
                                <p class="hrc-placeholder">Loading distribution…</p>
                            </div>
                        </section>

                        <!-- HR workspace -->
                        <section class="hrc-panel hrc-span-12" aria-labelledby="hrcWorkspaceTitle">
                            <div class="hrc-panel-head">
                                <h2 class="hrc-panel-title" id="hrcWorkspaceTitle">
                                    <i class="fa-solid fa-grip" aria-hidden="true"></i>
                                    HR workspace
                                </h2>
                                <a class="hrc-panel-link" href="${pageContext.request.contextPath}/org/employees">
                                    All people <i class="fa-solid fa-arrow-right" aria-hidden="true"></i>
                                </a>
                            </div>

                            <div class="hrc-workspace-grid">
                                <div>
                                    <h3 class="hrc-group-title">People</h3>
                                    <app:ifModule code="EMPLOYEE">
                                        <sec:authorize
                                            access="hasAnyAuthority('ORG_ADMIN', 'EMPLOYEE_VIEW_ALL', 'EMPLOYEE_VIEW_TEAM')">
                                            <a class="hrc-link" href="${pageContext.request.contextPath}/org/employees">
                                                <i class="fa-solid fa-users" aria-hidden="true"></i> Employee directory
                                            </a>
                                        </sec:authorize>
                                        <sec:authorize access="hasAnyAuthority('ORG_ADMIN', 'EMPLOYEE_CREATE')">
                                            <a class="hrc-link"
                                                href="${pageContext.request.contextPath}/org/create-employee">
                                                <i class="fa-solid fa-user-plus" aria-hidden="true"></i> Add employee
                                            </a>
                                        </sec:authorize>
                                    </app:ifModule>
                                    <app:ifModule code="ORG_STRUCTURE">
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/departments">
                                            <i class="fa-solid fa-building" aria-hidden="true"></i> Departments
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/designations">
                                            <i class="fa-solid fa-id-badge" aria-hidden="true"></i> Designations
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/roles">
                                            <i class="fa-solid fa-shield-halved" aria-hidden="true"></i> Roles
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Attendance</h3>
                                    <app:ifModule code="ATTENDANCE">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/attendance">
                                            <i class="fa-solid fa-user-clock" aria-hidden="true"></i> Today's attendance
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/attendance/reports">
                                            <i class="fa-solid fa-chart-line" aria-hidden="true"></i> Attendance reports
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/attendance-analytics-dashboard">
                                            <i class="fa-solid fa-chart-pie" aria-hidden="true"></i> Analytics
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/devices">
                                            <i class="fa-solid fa-fingerprint" aria-hidden="true"></i> Devices
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Leave</h3>
                                    <app:ifModule code="LEAVE">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/leaves">
                                            <i class="fa-solid fa-calendar-check" aria-hidden="true"></i> Leave requests
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/leave-types">
                                            <i class="fa-solid fa-tags" aria-hidden="true"></i> Leave types
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/leave-balances">
                                            <i class="fa-solid fa-scale-balanced" aria-hidden="true"></i> Leave balances
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Payroll</h3>
                                    <app:ifModule code="PAYROLL">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/payroll/payruns">
                                            <i class="fa-solid fa-wallet" aria-hidden="true"></i> Payruns
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/payroll/salary-structures">
                                            <i class="fa-solid fa-sitemap" aria-hidden="true"></i> Salary structures
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/payroll/salary-assignments">
                                            <i class="fa-solid fa-user-tag" aria-hidden="true"></i> Assignments
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/payroll/statutory-tax">
                                            <i class="fa-solid fa-file-invoice-dollar" aria-hidden="true"></i> Statutory
                                            &amp; tax
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Organisation</h3>
                                    <app:ifModule code="ORG_STRUCTURE">
                                        <app:ifModule code="ORG_POLICY">
                                            <a class="hrc-link"
                                                href="${pageContext.request.contextPath}/org/organisation-policy">
                                                <i class="fa-solid fa-sliders" aria-hidden="true"></i> Settings &amp;
                                                policy
                                            </a>
                                        </app:ifModule>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/notifications/smtp-settings">
                                            <i class="fa-solid fa-envelope" aria-hidden="true"></i> SMTP settings
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/notifications/preferences">
                                            <i class="fa-solid fa-bell" aria-hidden="true"></i> Notification preferences
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/employee-greetings">
                                            <i class="fa-solid fa-cake-candles" aria-hidden="true"></i> Employee greetings
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Calendar &amp; notices</h3>
                                    <app:ifModule code="ORG_HUB">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/holidays">
                                            <i class="fa-solid fa-calendar-days" aria-hidden="true"></i> Holidays
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/events">
                                            <i class="fa-regular fa-calendar" aria-hidden="true"></i> Events
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/announcements">
                                            <i class="fa-solid fa-bullhorn" aria-hidden="true"></i> Announcements
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/knowledge-base">
                                            <i class="fa-solid fa-book" aria-hidden="true"></i> Knowledge base
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Assets</h3>
                                    <app:ifModule code="ASSET_MANAGEMENT">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/assets">
                                            <i class="fa-solid fa-box-open" aria-hidden="true"></i> All assets
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/assets/assignments">
                                            <i class="fa-solid fa-hand-holding" aria-hidden="true"></i> Assignments
                                        </a>
                                        <a class="hrc-link"
                                            href="${pageContext.request.contextPath}/org/assets/maintenance">
                                            <i class="fa-solid fa-screwdriver-wrench" aria-hidden="true"></i> Maintenance
                                        </a>
                                    </app:ifModule>
                                </div>

                                <div>
                                    <h3 class="hrc-group-title">Monitoring</h3>
                                    <app:ifModule code="URL_MONITOR">
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/monitor/dashboard">
                                            <i class="fa-solid fa-gauge" aria-hidden="true"></i> Monitor dashboard
                                        </a>
                                        <a class="hrc-link" href="${pageContext.request.contextPath}/org/monitor/incidents">
                                            <i class="fa-solid fa-triangle-exclamation" aria-hidden="true"></i> Incidents
                                        </a>
                                    </app:ifModule>
                                </div>
                            </div>
                        </section>

                        <!-- Reports -->
                        <section class="hrc-reports hrc-span-12" aria-label="Reports and insights">
                            <div>
                                <div class="hrc-reports-title">Reports &amp; insights</div>
                                <p>Open the existing reports to review attendance, leave and payroll.</p>
                            </div>
                            <div class="hrc-report-links">
                                <a class="hrc-report-link"
                                    href="${pageContext.request.contextPath}/org/attendance/reports">Attendance</a>
                                <a class="hrc-report-link"
                                    href="${pageContext.request.contextPath}/org/leave-balances">Leave balances</a>
                                <a class="hrc-report-link"
                                    href="${pageContext.request.contextPath}/payroll/payruns">Payroll</a>
                                <a class="hrc-report-link"
                                    href="${pageContext.request.contextPath}/org/attendance-analytics-dashboard">Attendance
                                    analytics</a>
                            </div>
                        </section>
                    </div>
                </div>

                <script src="${pageContext.request.contextPath}/js/dashboard-sections.js"></script>
