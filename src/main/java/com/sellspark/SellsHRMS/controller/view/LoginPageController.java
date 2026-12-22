package com.sellspark.SellsHRMS.controller.view;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller; // Import the @Controller annotation
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.sellspark.SellsHRMS.config.UserPrincipal;
import com.sellspark.SellsHRMS.entity.Organisation;
import com.sellspark.SellsHRMS.repository.OrganisationRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Controller // <-- ADD THIS ANNOTATION
@RequiredArgsConstructor
public class LoginPageController {

    private final OrganisationRepository organisationRepository;

    @Value("${app.base-url}")
    private String baseUrl;

    /**
     * Root and /home routing: unauthenticated visitors get the existing login page,
     * authenticated users go to the dashboard intended for their server-side role.
     * Roles come only from the authenticated principal or the server session.
     */
    @GetMapping({ "/", "/home" })
    public String rootOrHome(HttpServletRequest request, Model model, HttpServletResponse response) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        boolean authenticated = authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && !"anonymousUser".equals(String.valueOf(authentication.getPrincipal()));

        if (!authenticated) {
            if ("/home".equals(request.getRequestURI())) {
                return "redirect:/login";
            }
            return renderLoginPage(request, model);
        }

        String role = resolveRole(authentication, request);
        if (role == null) {
            response.setStatus(HttpStatus.FORBIDDEN.value());
            model.addAttribute("pageTitle", "Access Denied");
            model.addAttribute("contentPage", "error/access-denied");
            return "layout/error_base";
        }

        return switch (role) {
            case "ACCOUNTANT" -> "redirect:/accountant-panel";
            case "ORG_ADMIN" -> "redirect:/org/dashboard";
            case "EMPLOYEE" -> "redirect:/employee/dashboard";
            case "SUPER_ADMIN" -> "redirect:/superadmin/dashboard";
            default -> {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                model.addAttribute("pageTitle", "Access Denied");
                model.addAttribute("contentPage", "error/access-denied");
                yield "layout/error_base";
            }
        };
    }

    @GetMapping({ "/login", "/new-login" })
    public String loginPage(HttpServletRequest request, Model model) {
        return renderLoginPage(request, model);
    }

    private String renderLoginPage(HttpServletRequest request, Model model) {
        String domain = extractDomain(request);

        Organisation org = organisationRepository.findByDomain(domain).orElse(null);

        // This will resolve to /WEB-INF/views/auth/login.jsp

        if (org != null && org.getLogoUrl() != null) {
            model.addAttribute("orgLogo", baseUrl + org.getLogoUrl());
            model.addAttribute("orgName", org.getName());
        }
        // else {
        // model.addAttribute("orgLogo", "/img/sellsparkLogo.png"); // fallback
        // model.addAttribute("orgName", "Sellspark HRMS");
        // }

        return "auth/new_login";
    }

    private String resolveRole(Authentication authentication, HttpServletRequest request) {
        Object principal = authentication.getPrincipal();
        String role = null;
        if (principal instanceof UserPrincipal userPrincipal && userPrincipal.getSystemRole() != null
                && !userPrincipal.getSystemRole().isBlank()) {
            role = userPrincipal.getSystemRole();
        }
        if (role == null) {
            HttpSession session = request.getSession(false);
            Object sessionRole = session == null ? null : session.getAttribute("SYSTEM_ROLE");
            if (sessionRole != null && !sessionRole.toString().isBlank()) {
                role = sessionRole.toString();
            }
        }
        if (role == null && authentication.getAuthorities() != null) {
            for (GrantedAuthority authority : authentication.getAuthorities()) {
                String name = authority.getAuthority();
                if (name != null && (name.equals("SUPER_ADMIN") || name.equals("ORG_ADMIN")
                        || name.equals("EMPLOYEE") || name.equals("ACCOUNTANT"))) {
                    role = name;
                    break;
                }
            }
        }
        return role == null ? null : role.trim().toUpperCase();
    }

    // @GetMapping({ "/new-login" })
    // public String newLoginPage() {
    // // This will resolve to /WEB-INF/views/auth/login.jsp
    // return "auth/new_login";
    // }

    @GetMapping({ "/register", "/superadmin/register" }) // Corrected typo in "/superadmin/regsiter"
    public String registerPage() {
        // This will resolve to /WEB-INF/views/auth/register.jsp
        return "auth/register";
    }

    // PUBLIC SELF-SERVICE ONBOARDING PAGE
    @GetMapping("/public/onboard")
    public String onboardPage() {
        return "auth/onboard";
    }

    // TERMS AND CONDITIONS PAGE
    @GetMapping("/terms-and-conditions")
    public String termsPage() {
        return "auth/terms";
    }

    // Phase 5.7-B1: no GET /logout handler. Logout is state-changing, so it
    // is POST-only via Spring Security (.logout() in SecurityConfig), which
    // is protected by CSRF and invalidates the session.

    private String extractDomain(HttpServletRequest request) {
        String host = request.getServerName().toLowerCase();
        if (host.startsWith("www.")) {
            host = host.substring(4);
        }
        return host;
    }

}
