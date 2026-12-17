<%@ page language="java" contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
    <!DOCTYPE html>
    <html lang="en">

    <head>
        <meta charset="UTF-8">
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <title>Registration | SellsHRMS</title>
        <link href="https://cdn.jsdelivr.net/npm/bootstrap@5.3.3/dist/css/bootstrap.min.css" rel="stylesheet">
        <link rel="stylesheet" href="${pageContext.request.contextPath}/css/design-system/design-tokens.css">
        <style>
            body {
                background-color: var(--hrms-canvas);
                color: var(--hrms-ink);
                font-family: var(--hrms-font-sans);
            }

            .register-container {
                max-width: 500px;
                margin-top: 10vh;
                padding: 30px;
                box-shadow: var(--hrms-shadow-md);
                border-radius: var(--hrms-radius-xl);
                background-color: var(--hrms-surface);
            }
        </style>
    </head>

    <body>
        <div class="container">
            <div class="row justify-content-center">
                <div class="col-md-10 col-lg-8 register-container">
                    <!-- Phase 5.7-B2: public first-admin registration is closed.
                         There is no registration form and no token field on this
                         page. First setup is done by an operator through the
                         controlled bootstrap procedure (see deployment docs). -->
                    <h3 class="text-center mb-4">Registration Closed</h3>
                    <p class="text-center">
                        Registration is not open. If you need an account, please contact your administrator.
                    </p>
                    <p class="text-center">
                        <a href="/login">Back to Login</a>
                    </p>
                </div>
            </div>
        </div>
    </body>

    </html>
