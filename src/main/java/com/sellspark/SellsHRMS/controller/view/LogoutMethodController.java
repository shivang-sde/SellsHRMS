package com.sellspark.SellsHRMS.controller.view;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

/**
 * Phase 5.7-B4-R2 fix for the GET /logout 500 response.
 *
 * Logout is POST-only (see SecurityConfig: the logout filter matches
 * POST /logout, requires a valid CSRF token, invalidates the session,
 * and clears authentication). Before this handler existed, a GET to
 * /logout fell through to static-resource handling and returned 500.
 *
 * This handler never touches the session: an authenticated GET simply
 * returns 405 Method Not Allowed and the session stays valid. It is
 * not a GET logout handler and it does not end any session.
 */
@Controller
public class LogoutMethodController {

    @RequestMapping(value = "/logout", method = RequestMethod.GET)
    public ResponseEntity<String> getLogoutNotAllowed() {
        return ResponseEntity.status(405).body("Method Not Allowed");
    }
}
