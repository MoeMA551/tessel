package com.moema.tessel.auth;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.moema.tessel.security.TesselUserDetails;

/**
 * Login (POST /api/auth/login) and logout (POST /api/auth/logout) are handled
 * by Spring Security in SecurityConfig. This controller only answers "who am I?".
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    /** 200 with the logged-in user, or 401 if nobody is logged in. */
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal TesselUserDetails me) {
        return MeResponse.from(me);
    }
}
