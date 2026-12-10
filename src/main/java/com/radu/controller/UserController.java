package com.radu.controller;

import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.radu.configuration.AuthenticationFacade;
import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceInUseException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.User;
import com.radu.service.UserService;

/**
 * Staff accounts. Admins only. Passwords are sent in plain text in requests, stored as BCrypt hashes,
 * and never returned.
 */
@RestController
@RequestMapping("/api/users")
@PreAuthorize("hasRole('ADMIN')")
public class UserController {

    private final UserService userService;
    private final AuthenticationFacade authenticationFacade;

    public UserController(UserService userService, AuthenticationFacade authenticationFacade) {
        this.userService = userService;
        this.authenticationFacade = authenticationFacade;
    }

    @GetMapping
    public List<User> list() {
        return userService.findAll();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public User createUser(@Valid @RequestBody User user) throws BadResourceException, ResourceAlreadyExistsException {
        return userService.createUser(user);
    }

    /** A blank or missing password keeps the current one. */
    @PutMapping("/{id}")
    public User updateUser(@PathVariable int id, @Valid @RequestBody User user)
            throws ResourceNotFoundException, BadResourceException, ResourceAlreadyExistsException {
        return userService.updateUser(id, user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable int id) throws ResourceNotFoundException, ResourceInUseException {
        userService.deleteUser(id, authenticationFacade.getAuthenticatedUsername());
    }
}
