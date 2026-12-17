<%@ page contentType="text/html;charset=UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>

<div class="container py-4">
  <div class="card">
    <div class="card-body">
      <h3 class="card-title">Launch Sellpark Connect</h3>
      <p class="text-muted">Sign in to Sellpark Connect using your HRMS identity.</p>
      <button id="launchConnectBtn" class="btn btn-primary" type="button">
        <i class="fa-solid fa-arrow-up-right-from-square me-2"></i>Launch Connect
      </button>
      <div id="launchStatus" class="mt-3" role="status" aria-live="polite"></div>
    </div>
  </div>
</div>