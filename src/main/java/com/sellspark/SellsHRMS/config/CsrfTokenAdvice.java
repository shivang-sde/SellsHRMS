package com.sellspark.SellsHRMS.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Phase 5.7-B4-R1 defect fix.
 *
 * With deferred CSRF tokens, the token is only generated, stored, and sent
 * as the XSRF-TOKEN cookie when something resolves it during rendering.
 * The login and onboarding pages read the token from page meta tags, so
 * this advice resolves it for page renders. Without it, the first form
 * submit on a fresh browser session failed with 403 "Forbidden" and only
 * the second submit worked (proven live over HTTP and in a real browser).
 *
 * This changes no security rule: the same token is still required and
 * still validated on every state-changing request.
 */
@ControllerAdvice
public class CsrfTokenAdvice {

    @ModelAttribute("_csrf")
    public CsrfToken csrfToken(HttpServletRequest request) {
        Object attribute = request.getAttribute(CsrfToken.class.getName());
        if (attribute instanceof CsrfToken token) {
            // Force generation, storage, and cookie issuance now.
            token.getToken();
            return token;
        }
        return null;
    }
}
