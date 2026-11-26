<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
    <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
        <%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

            <div class="container-fluid emp-dashboard-page" data-context-path="${pageContext.request.contextPath}">

                <%-- Section A: welcome and employee context --%>
                    <section class="dash-welcome" aria-labelledby="dashboardName">
                        <div class="dash-welcome__main">
                            <div class="dash-welcome__avatar-wrapper">
                                <img id="dashboardProfilePic"
                                    src="${not empty sessionScope.USER_PHOTO_URL ? sessionScope.USER_PHOTO_URL : pageContext.request.contextPath.concat('/images/default-avatar.png')}"
                                    alt="${fn:escapeXml(sessionScope.USER_NAME)}'s Avatar"
                                    class="dash-welcome__avatar" />
                            </div>
                            <div class="dash-welcome__copy">
                                <p class="dash-welcome__eyebrow" id="dashboardGreeting">Welcome back</p>
                                <h1 class="dash-welcome__name" id="dashboardName">
                                    ${fn:escapeXml(sessionScope.USER_NAME)}</h1>
                                <p class="dash-welcome__date">
                                    <i class="far fa-calendar-alt me-2" aria-hidden="true"></i>
                                    <span id="dashboardToday">Today</span>
                                </p>
                            </div>
                        </div>
                        <nav class="dash-quick-links" aria-label="Employee quick links">
                            <a href="${pageContext.request.contextPath}/employee/attendance">
                                <i class="fas fa-user-clock" aria-hidden="true"></i><span>Attendance</span>
                            </a>
                            <a href="${pageContext.request.contextPath}/employee/leave">
                                <i class="fas fa-umbrella-beach" aria-hidden="true"></i><span>Leave</span>
                            </a>
                            <a href="${pageContext.request.contextPath}/employee/salaries">
                                <i class="fas fa-file-invoice-dollar" aria-hidden="true"></i><span>Payslips</span>
                            </a>
                            <a href="${pageContext.request.contextPath}/work/tasks">
                                <i class="fas fa-list-check" aria-hidden="true"></i><span>Tasks</span>
                            </a>
                            <a href="${pageContext.request.contextPath}/employee/holidays">
                                <i class="fas fa-calendar-day" aria-hidden="true"></i><span>Holidays</span>
                            </a>
                            <a href="${pageContext.request.contextPath}/employee/profile">
                                <i class="fas fa-user" aria-hidden="true"></i><span>Profile</span>
                            </a>
                            <details class="dash-email-composer">
                                <summary>
                                    <i class="fas fa-envelope" aria-hidden="true"></i><span>Email</span>
                                </summary>
                                <form id="employeeEmailComposer" class="dash-email-composer__panel">
                                    <div class="d-flex align-items-start justify-content-between gap-3 mb-3">
                                        <div>
                                            <h2 class="h6 fw-bold mb-1">Compose an email</h2>
                                            <p class="small text-muted mb-0">Choose an email app to open.</p>
                                        </div>
                                        <button type="button" class="btn-close" id="cancelEmailComposer"
                                            aria-label="Cancel email composition"></button>
                                    </div>

                                    <div class="d-flex flex-wrap gap-2">
                                        <button type="button" class="btn btn-sm btn-primary" id="openDeviceEmail">
                                            <i class="fas fa-paper-plane me-1"></i>Open Email App
                                        </button>

                                        <button type="button" class="btn btn-sm btn-outline-primary" id="openGmail">
                                            <i class="fab fa-google me-1"></i>Open Gmail
                                        </button>
                                    </div>
                                </form>
                            </details>
                        </nav>
                    </section>

                    <%-- Section B: workday / attendance hero (D2 controller) --%>
                        <%-- Section B: workday / attendance modal trigger + floating launcher --%>
                            <link rel="stylesheet"
                                href="${pageContext.request.contextPath}/css/employee/punch-in-out-section.css">

                            <!-- <section class="dash-section" aria-labelledby="workdayHeading">
    <div class="dash-section__heading">
        <div>
            <h2 id="workdayHeading">My Workday</h2>
            <p>Punch in/out and view today's shift summary anytime.</p>
        </div>
        <div class="d-flex align-items-center gap-3">
            <button type="button"
                    class="btn btn-sm btn-dark rounded-pill px-3 fw-semibold"
                    data-bs-toggle="modal"
                    data-bs-target="#workdayModal">
                <i class="fas fa-fingerprint me-1" aria-hidden="true"></i> Open Workday
            </button>
            <a class="dash-section__link" href="${pageContext.request.contextPath}/employee/attendance">
                Attendance history <i class="fas fa-arrow-right ms-1" aria-hidden="true"></i>
            </a>
        </div>
    </div>
</section> -->

                            <%-- Floating Action Button (Bottom-Right) --%>
                                <button type="button" id="workdayFabBtn" class="workday-fab" data-bs-toggle="modal"
                                    data-bs-target="#workdayModal" aria-label="Open My Workday punch modal"
                                    title="My Workday — Punch In / Out">
                                    <span class="workday-fab__pulse" id="workdayFabPulse" aria-hidden="true"></span>
                                    <span class="workday-fab__icon-wrap">
                                        <i class="fas fa-clock" id="workdayFabIcon" aria-hidden="true"></i>
                                    </span>
                                    <span class="workday-fab__text" id="workdayFabLabel">Workday</span>
                                </button>

                                <%-- Workday Modal --%>
                                    <div class="modal fade workday-modal" id="workdayModal" tabindex="-1"
                                        aria-labelledby="workdayModalLabel" aria-hidden="true">
                                        <div
                                            class="modal-dialog modal-xl modal-dialog-centered modal-dialog-scrollable">
                                            <div class="modal-content border-0 rounded-4 shadow-lg">
                                                <div class="modal-header border-bottom px-4 py-3 bg-white">
                                                    <div class="d-flex align-items-center gap-2">
                                                        <span class="workday-modal__badge">
                                                            <i class="fas fa-user-clock" aria-hidden="true"></i>
                                                        </span>
                                                        <div>
                                                            <h5 class="modal-title fw-bold text-slate-900 mb-0"
                                                                id="workdayModalLabel">My Workday</h5>
                                                            <small class="text-muted">Attendance status, punch controls,
                                                                and daily summary</small>
                                                        </div>
                                                    </div>
                                                    <button type="button" class="btn-close" data-bs-dismiss="modal"
                                                        aria-label="Close"></button>
                                                </div>

                                                <div class="modal-body p-3 p-md-4 bg-slate-50">
                                                    <c:import url="/WEB-INF/views/employee/punch-in-out-section.jsp" />
                                                </div>
                                            </div>
                                        </div>
                                    </div>

                                    <script
                                        src="${pageContext.request.contextPath}/js/employee/punch-in-out-section.js"></script>

                                    <%-- Section C: overview --%>
                                        <section class="dash-section" aria-labelledby="overviewHeading">
                                            <div class="dash-section__heading">
                                                <div>
                                                    <h2 id="overviewHeading">My Overview</h2>
                                                    <p>This month at a glance, plus leave, pay and work.</p>
                                                </div>
                                            </div>

                                            <div class="row g-3">
                                                <div class="col-12 col-xl-6">
                                                    <article class="dash-card h-100"
                                                        aria-labelledby="attendanceMonthHeading">
                                                        <header class="dash-card__head">
                                                            <span class="dash-card__icon dash-card__icon--blue"
                                                                aria-hidden="true">
                                                                <i class="fas fa-chart-simple"></i>
                                                            </span>
                                                            <div class="dash-card__titles">
                                                                <h3 id="attendanceMonthHeading">Monthly attendance</h3>
                                                                <p id="monthLabel">This month</p>
                                                            </div>
                                                            <a class="dash-card__action"
                                                                href="${pageContext.request.contextPath}/employee/attendance">
                                                                View
                                                            </a>
                                                        </header>
                                                        <div class="dash-card__body" id="attendanceMonthBody"
                                                            aria-busy="true">
                                                            <div class="dash-loading" role="status">
                                                                <span class="spinner-border spinner-border-sm"
                                                                    aria-hidden="true"></span>
                                                                <span>Loading attendance…</span>
                                                            </div>
                                                        </div>
                                                    </article>
                                                </div>

                                                <div class="col-12 col-xl-6">
                                                    <article class="dash-card h-100" aria-labelledby="leaveHeading">
                                                        <header class="dash-card__head">
                                                            <span class="dash-card__icon dash-card__icon--green"
                                                                aria-hidden="true">
                                                                <i class="fas fa-umbrella-beach"></i>
                                                            </span>
                                                            <div class="dash-card__titles">
                                                                <h3 id="leaveHeading">Leave</h3>
                                                                <p>Available balances and pending requests</p>
                                                            </div>
                                                            <a class="dash-card__action"
                                                                href="${pageContext.request.contextPath}/employee/leave">
                                                                View all
                                                            </a>
                                                        </header>
                                                        <div class="dash-card__body" id="leaveCardBody"
                                                            aria-busy="true">
                                                            <div class="dash-loading" role="status">
                                                                <span class="spinner-border spinner-border-sm"
                                                                    aria-hidden="true"></span>
                                                                <span>Loading leave…</span>
                                                            </div>
                                                        </div>
                                                    </article>
                                                </div>

                                                <div class="col-12 col-md-6 col-xl-4">
                                                    <article class="dash-card h-100" aria-labelledby="payslipHeading">
                                                        <header class="dash-card__head">
                                                            <span class="dash-card__icon dash-card__icon--amber"
                                                                aria-hidden="true">
                                                                <i class="fas fa-file-invoice-dollar"></i>
                                                            </span>
                                                            <div class="dash-card__titles">
                                                                <h3 id="payslipHeading">Latest payslip</h3>
                                                                <p>Most recent pay period</p>
                                                            </div>
                                                        </header>
                                                        <div class="dash-card__body" id="payslipCardBody"
                                                            aria-busy="true">
                                                            <div class="dash-loading" role="status">
                                                                <span class="spinner-border spinner-border-sm"
                                                                    aria-hidden="true"></span>
                                                                <span>Loading payslip…</span>
                                                            </div>
                                                        </div>
                                                        <footer class="dash-card__foot">
                                                            <a
                                                                href="${pageContext.request.contextPath}/employee/salaries">View
                                                                payslips</a>
                                                        </footer>
                                                    </article>
                                                </div>

                                                <div class="col-12 col-md-6 col-xl-8">
                                                    <article class="dash-card h-100" aria-labelledby="tasksHeading">
                                                        <header class="dash-card__head">
                                                            <span class="dash-card__icon dash-card__icon--violet"
                                                                aria-hidden="true">
                                                                <i class="fas fa-list-check"></i>
                                                            </span>
                                                            <div class="dash-card__titles">
                                                                <h3 id="tasksHeading">My tasks</h3>
                                                                <p>Assigned work and reminders</p>
                                                            </div>
                                                            <a class="dash-card__action"
                                                                href="${pageContext.request.contextPath}/work/tasks">
                                                                View all
                                                            </a>
                                                        </header>
                                                        <div class="dash-card__body" id="tasksCardBody"
                                                            aria-busy="true">
                                                            <div class="dash-loading" role="status">
                                                                <span class="spinner-border spinner-border-sm"
                                                                    aria-hidden="true"></span>
                                                                <span>Loading tasks…</span>
                                                            </div>
                                                        </div>
                                                    </article>
                                                </div>
                                            </div>
                                        </section>

                                        <%-- Section D: company updates --%>
                                            <section class="dash-section" id="company-updates"
                                                aria-labelledby="companyHeading">
                                                <div class="dash-section__heading">
                                                    <div>
                                                        <h2 id="companyHeading">Company Updates</h2>
                                                        <p>Holidays, celebrations, announcements and events.</p>
                                                    </div>
                                                </div>

                                                <div class="row g-3">
                                                    <div class="col-12 col-md-6 col-xl-4">
                                                        <article class="dash-card h-100" id="holidays"
                                                            aria-labelledby="holidaysHeading">
                                                            <header class="dash-card__head">
                                                                <span class="dash-card__icon dash-card__icon--cyan"
                                                                    aria-hidden="true">
                                                                    <i class="fas fa-calendar-day"></i>
                                                                </span>
                                                                <div class="dash-card__titles">
                                                                    <h3 id="holidaysHeading">Upcoming holidays</h3>
                                                                    <p>Next 60 days</p>
                                                                </div>
                                                            </header>
                                                            <div class="dash-card__body" id="holidaysCardBody"
                                                                aria-busy="true">
                                                                <div class="dash-loading" role="status">
                                                                    <span class="spinner-border spinner-border-sm"
                                                                        aria-hidden="true"></span>
                                                                    <span>Loading holidays…</span>
                                                                </div>
                                                            </div>
                                                        </article>
                                                    </div>

                                                    <div class="col-12 col-md-6 col-xl-4">
                                                        <article class="dash-card h-100"
                                                            aria-labelledby="birthdaysHeading">
                                                            <header class="dash-card__head">
                                                                <span class="dash-card__icon dash-card__icon--pink"
                                                                    aria-hidden="true">
                                                                    <i class="fas fa-birthday-cake"></i>
                                                                </span>
                                                                <div class="dash-card__titles">
                                                                    <h3 id="birthdaysHeading">Birthdays</h3>
                                                                    <p>This week</p>
                                                                </div>
                                                            </header>
                                                            <div class="dash-card__body" id="birthdaysCardBody"
                                                                aria-busy="true">
                                                                <div class="dash-loading" role="status">
                                                                    <span class="spinner-border spinner-border-sm"
                                                                        aria-hidden="true"></span>
                                                                    <span>Loading birthdays…</span>
                                                                </div>
                                                            </div>
                                                        </article>
                                                    </div>

                                                    <div class="col-12 col-md-6 col-xl-4">
                                                        <article class="dash-card h-100"
                                                            aria-labelledby="anniversariesHeading">
                                                            <header class="dash-card__head">
                                                                <span class="dash-card__icon dash-card__icon--gold"
                                                                    aria-hidden="true">
                                                                    <i class="fas fa-medal"></i>
                                                                </span>
                                                                <div class="dash-card__titles">
                                                                    <h3 id="anniversariesHeading">Work anniversaries
                                                                    </h3>
                                                                    <p>This week</p>
                                                                </div>
                                                            </header>
                                                            <div class="dash-card__body" id="anniversariesCardBody"
                                                                aria-busy="true">
                                                                <div class="dash-loading" role="status">
                                                                    <span class="spinner-border spinner-border-sm"
                                                                        aria-hidden="true"></span>
                                                                    <span>Loading anniversaries…</span>
                                                                </div>
                                                            </div>
                                                        </article>
                                                    </div>

                                                    <div class="col-12 col-xl-6">
                                                        <article class="dash-card h-100"
                                                            aria-labelledby="announcementsHeading">
                                                            <header class="dash-card__head">
                                                                <span class="dash-card__icon dash-card__icon--orange"
                                                                    aria-hidden="true">
                                                                    <i class="fas fa-bullhorn"></i>
                                                                </span>
                                                                <div class="dash-card__titles">
                                                                    <h3 id="announcementsHeading">Announcements</h3>
                                                                    <p>Company notices</p>
                                                                </div>
                                                                <a class="dash-card__action"
                                                                    href="${pageContext.request.contextPath}/employee/announcements">
                                                                    View all
                                                                </a>
                                                            </header>
                                                            <div class="dash-card__body" id="announcementsCardBody"
                                                                aria-busy="true">
                                                                <div class="dash-loading" role="status">
                                                                    <span class="spinner-border spinner-border-sm"
                                                                        aria-hidden="true"></span>
                                                                    <span>Loading announcements…</span>
                                                                </div>
                                                            </div>
                                                        </article>
                                                    </div>

                                                    <div class="col-12 col-xl-6">
                                                        <article class="dash-card h-100"
                                                            aria-labelledby="eventsHeading">
                                                            <header class="dash-card__head">
                                                                <span class="dash-card__icon dash-card__icon--indigo"
                                                                    aria-hidden="true">
                                                                    <i class="fas fa-calendar-check"></i>
                                                                </span>
                                                                <div class="dash-card__titles">
                                                                    <h3 id="eventsHeading">Events</h3>
                                                                    <p>Upcoming company events</p>
                                                                </div>
                                                                <a class="dash-card__action"
                                                                    href="${pageContext.request.contextPath}/employee/events">
                                                                    View all
                                                                </a>
                                                            </header>
                                                            <div class="dash-card__body" id="eventsCardBody"
                                                                aria-busy="true">
                                                                <div class="dash-loading" role="status">
                                                                    <span class="spinner-border spinner-border-sm"
                                                                        aria-hidden="true"></span>
                                                                    <span>Loading events…</span>
                                                                </div>
                                                            </div>
                                                        </article>
                                                    </div>
                                                </div>
                                            </section>
            </div>

            <script src="${pageContext.request.contextPath}/js/employee/employee-dashboard.js"></script>