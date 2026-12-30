package io.github.prana115.openseat.web;

import java.security.Principal;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class AuthController {

    /** Lets the page find out whether it is signed in. Also hands it the CSRF cookie. */
    @GetMapping("/api/auth/me")
    Map<String, Boolean> me(Principal principal) {
        return Map.of("signedIn", principal != null);
    }
}
