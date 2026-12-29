package com.sellspark.SellsHRMS.config;

import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.sellspark.SellsHRMS.security.OrganisationAccessFilter;

@Configuration
@EnableMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

        private final OrganisationAccessFilter organisationAccessFilter;

        // Phase 5.7-B: explicit CORS allowlist. Default is the production HRMS origin only.
        // Override with the CORS_ALLOWED_ORIGINS environment value (comma separated) per deployment.
        // No wildcard origin is allowed, and credentials are only sent to allowlisted origins.
        @Value("${app.security.cors.allowed-origins:https://hrms.sellspark.in}")
        private List<String> allowedOrigins;

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }

        @Bean
        public AuthenticationManager authManager(AuthenticationConfiguration config) throws Exception {
                return config.getAuthenticationManager();
        }

        @Bean
        public CorsConfigurationSource corsConfigurationSource() {
                CorsConfiguration config = new CorsConfiguration();
                config.setAllowedOrigins(allowedOrigins);
                config.setAllowedMethods(
                                List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
                // Phase 5.7-B1: allow both names. JavaScript sends X-XSRF-TOKEN
                // (the server _csrf_header meta value); X-CSRF-TOKEN is kept
                // for any existing client that uses that name.
                config.setAllowedHeaders(List.of("Content-Type", "X-Requested-With", "X-XSRF-TOKEN", "X-CSRF-TOKEN", "X-HRMS-Bootstrap-Token"));
                config.setExposedHeaders(List.of("X-XSRF-TOKEN", "X-CSRF-TOKEN"));
                config.setAllowCredentials(true);
                config.setMaxAge(3600L);

                UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
                source.registerCorsConfiguration("/**", config);
                return source;
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

                http
                                .sessionManagement(session -> session
                                                .maximumSessions(1)
                                                .maxSessionsPreventsLogin(false))
                                // Phase 5.7-B: CSRF protection is ON for all browser-session requests.
                                // The token lives in a readable cookie (XSRF-TOKEN) and in page meta tags;
                                // the shared JavaScript helper sends it as the X-XSRF-TOKEN header.
                                // Narrow ignores only, for non-browser service calls that have no session:
                                // - device punch: authenticated by its own X-API-KEY header
                                // - directory snapshot: authenticated by X-HRMS-Directory-Key service key
                                // - public onboarding API: no session exists before onboarding
                                // Everything else, including login, OTP, logout, Connect handoff, Meet and
                                // Remote Desk browser calls, must carry a valid token.
                                .csrf(csrf -> csrf
                                                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                                                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                                                // Phase 5.7-B2: first-admin bootstrap has no session yet.
                                // It is authenticated by its own X-HRMS-Bootstrap-Token
                                // header (constant-time check in SuperAdminServiceImpl),
                                // so CSRF is ignored for it like device punch. The token
                                // is deliberately NOT an exposed CORS header.
                                .ignoringRequestMatchers(
                                                                "/api/device/punch",
                                                                "/api/hrms/directory-snapshot",
                                                                "/api/public/**",
                                                                "/api/auth/register-superadmin"))
                                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                                .authorizeHttpRequests(auth -> auth
                                                .dispatcherTypeMatchers(DispatcherType.FORWARD, DispatcherType.INCLUDE)
                                                .permitAll()

                                                // Phase 5.7-B: the payroll test trigger is no longer public.
                                                // It now needs a super admin session, like other admin tools.
                                                .requestMatchers("/api/test/payroll/**")
                                                .hasAuthority("SUPER_ADMIN")

                                                // 🔓 Public endpoints (no session needed)
                                                .requestMatchers("/", "/home", "/login", "/new-login", "/register",
                                                                "/error/**", "/error", "/favicon.ico",
                                                                "/api/auth/login", "/api/auth/logout",
                                                                "/api/auth/otp/verify", "/api/auth/otp/resend",
                                                                "/api/auth/otp/cancel",
                                                                "/api/auth/register-superadmin",
                                                                "/api/hrms/connect-desktop/begin",
                                                                "/api/device/punch",
                                                                "/actuator/health", "/actuator/info",
                                                                "/verify/resume",
                                                                "/public/onboard", "/api/public/**",
                                                                "/terms-and-conditions")
                                                .permitAll()

                                                // 🔓 Static resources
                                                // Phase 5.7-B: uploaded files under /files/** are NOT public.
                                                // They now need a logged-in session (see catch-all below).
                                                .requestMatchers("/css/**", "/js/**", "/images/**", "/assets/**",
                                                                "/bundles/**", "/plugins/**",
                                                                "/fonts/**",
                                                                "/audio/**", "/ajax.cloudflare.com/**")
                                                .permitAll()

                                                // 🔓 JSPs
                                                .requestMatchers("/WEB-INF/**").permitAll()

                                                // Specific role-based routes (order matters!)
                                                .requestMatchers("/api/superadmin/**", "/superadmin/**")
                                                .hasAuthority("SUPER_ADMIN")
                                                .requestMatchers("/api/org-admin/**", "/orgadmin/**")
                                                .hasAnyAuthority("ORG_ADMIN", "SUPER_ADMIN")
                                                .requestMatchers("/api/employee/**", "/employee/**")
                                                .hasAnyAuthority("EMPLOYEE", "ORG_ADMIN", "SUPER_ADMIN")

                                                // Default catch-all for authenticated users
                                                .requestMatchers("/api/**").authenticated()

                                                // Everything else must be authenticated
                                                .anyRequest().authenticated())

                                // Add org access filter
                                .addFilterBefore(organisationAccessFilter, UsernamePasswordAuthenticationFilter.class)

                                .formLogin(form -> form
                                                .loginPage("/login")
                                                .permitAll())
                                // Phase 5.7-B: POST /logout ends the session and clears the session cookie.
                                .logout(logout -> logout
                                                .logoutUrl("/logout")
                                                .logoutSuccessUrl("/login")
                                                .invalidateHttpSession(true)
                                                .clearAuthentication(true)
                                                .deleteCookies("JSESSIONID"))
                                .httpBasic(httpBasic -> httpBasic.disable());

                return http.build();
        }
}
