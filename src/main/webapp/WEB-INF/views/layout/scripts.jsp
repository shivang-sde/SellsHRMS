<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>

<!-- Phase 5.7-B: CSRF token + helper for jQuery/$.post calls on legacy pages -->
<c:if test="${not empty _csrf}">
    <meta name="_csrf" content="${_csrf.token}">
    <meta name="_csrf_header" content="${_csrf.headerName}">
</c:if>
<script src="${pageContext.request.contextPath}/js/utils/csrf.js"></script>

<!-- jQuery first -->
<script src="https://code.jquery.com/jquery-3.7.1.min.js"></script>

<!-- Bootstrap & AdminLTE -->
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/js/bootstrap.bundle.min.js"></script>
<script src="https://cdn.jsdelivr.net/npm/admin-lte@4.0.0/dist/js/adminlte.min.js"></script>

<!-- DataTables -->
<script src="https://cdn.datatables.net/1.13.6/js/jquery.dataTables.min.js"></script>

<!-- SweetAlert2 -->
<script src="https://cdn.jsdelivr.net/npm/sweetalert2@11/dist/sweetalert2.min.js"></script>

<script>
    function logout(e) {
        e.preventDefault();
        // Phase 5.7-B1: logout is POST-only (CSRF-protected). Submit the page's
        // POST /logout form if present; otherwise create one on the fly.
        var form = document.querySelector('form[action$="/logout"]');
        if (!form) {
            form = document.createElement('form');
            form.method = 'post';
            form.action = '/logout';
            var input = document.createElement('input');
            input.type = 'hidden';
            input.name = '${_csrf.parameterName}';
            input.value = '${_csrf.token}';
            form.appendChild(input);
            document.body.appendChild(form);
        }
        form.submit();
    }

    // helper to show toast
    function showToast(icon, title){
        Swal.fire({ toast: true, position: 'top-end', icon: icon, title: title, showConfirmButton:false, timer:2000 });
    }
</script>

<!-- load page-specific script if set by JSP content -->
<c:if test="${not empty pageScript}">
    <script src="/js/${pageScript}.js"></script>
</c:if>
