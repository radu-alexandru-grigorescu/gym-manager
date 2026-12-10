package com.radu.controller;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.radu.configuration.AuthenticationFacade;
import com.radu.repository.UserRepository;

/**
 * Login and logout are handled by Spring Security (POST /api/auth/login, POST /api/auth/logout);
 * see WebMVCSecurity. This endpoint tells the frontend who is signed in.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthenticationFacade authenticationFacade;

    @Autowired
    private UserRepository userRepository;

    /** The signed-in user, without the password hash. Unauthenticated calls get 401 from the security chain. */
    @GetMapping("/me")
    public Map<String, Object> me() {
        String username = authenticationFacade.getAuthenticatedUsername();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", username);
        userRepository.findByUsername(username).ifPresent(u -> {
            body.put("personalName", u.getPersonalName());
            body.put("familyName", u.getFamilyName());
            body.put("email", u.getEmail());
            body.put("role", u.getRole());
        });
        return body;
    }
}
