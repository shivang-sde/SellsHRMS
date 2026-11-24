<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
    <%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
        <%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>

            <div class="container-fluid">
                <div class="d-flex flex-wrap justify-content-between align-items-center gap-2 mb-3">
                    <div>
                        <h2 class="mb-1">Holidays</h2>
                        <p class="text-muted mb-0">Company holiday calendar for <strong>${selectedYear}</strong>.</p>
                    </div>
                    <form method="get" action="${pageContext.request.contextPath}/employee/holidays"
                        class="d-flex align-items-center gap-2">
                        <label for="holidayYear" class="form-label mb-0">Year</label>
                        <select id="holidayYear" name="year" class="form-select" style="width: auto;"
                            onchange="this.form.submit()">
                            <c:forEach items="${years}" var="y">
                                <option value="${y}" ${y==selectedYear ? 'selected' : '' }>${y}</option>
                            </c:forEach>
                        </select>
                        <noscript><button type="submit" class="btn btn-outline-secondary">Show</button></noscript>
                    </form>
                </div>

                <c:choose>
                    <c:when test="${empty holidays}">
                        <div class="card border-0 shadow-sm">
                            <div class="card-body text-center py-5">
                                <i class="fas fa-calendar-day fa-2x text-muted mb-3" aria-hidden="true"></i>
                                <p class="fw-semibold mb-1">No holidays published for ${selectedYear}.</p>
                                <p class="text-muted mb-0">Choose another year or contact HR.</p>
                            </div>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="card border-0 shadow-sm">
                            <div class="card-body">
                                <p class="text-muted small mb-3">
                                    ${upcomingCount} upcoming &middot; ${fn:length(holidays) - upcomingCount} past
                                </p>
                                <div class="table-responsive">
                                    <table class="table align-middle mb-0">
                                        <thead>
                                            <tr>
                                                <th scope="col">Date</th>
                                                <th scope="col">Day</th>
                                                <th scope="col">Holiday</th>
                                                <th scope="col">Type</th>
                                                <th scope="col" class="text-end">Status</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            <c:forEach items="${holidays}" var="holiday">
                                                <tr class="${holiday.past ? 'text-muted' : ''}">
                                                    <td class="text-nowrap">${holiday.dateText}</td>
                                                    <td class="text-nowrap">${holiday.weekday}</td>
                                                    <td>
                                                        <span class="fw-semibold">${holiday.name}</span>
                                                        <c:if test="${holiday.mandatory}">
                                                            <span class="badge bg-secondary ms-1">Mandatory</span>
                                                        </c:if>
                                                        <c:if test="${not empty holiday.description}">
                                                            <div class="small text-muted d-none d-md-block">
                                                                ${holiday.description}</div>
                                                        </c:if>
                                                    </td>
                                                    <td class="text-nowrap">
                                                        <c:choose>
                                                            <c:when test="${not empty holiday.type}">
                                                                <span class="badge bg-info text-dark">${holiday.type}</span>
                                                            </c:when>
                                                            <c:otherwise>&mdash;</c:otherwise>
                                                        </c:choose>
                                                    </td>
                                                    <td class="text-end text-nowrap">
                                                        <c:choose>
                                                            <c:when test="${holiday.past}">
                                                                <span class="badge bg-light text-muted">Past</span>
                                                            </c:when>
                                                            <c:otherwise>
                                                                <span class="badge bg-success">Upcoming</span>
                                                            </c:otherwise>
                                                        </c:choose>
                                                    </td>
                                                </tr>
                                            </c:forEach>
                                        </tbody>
                                    </table>
                                </div>
                            </div>
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
