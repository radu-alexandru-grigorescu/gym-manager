package com.radu.service;

import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.radu.exception.BadResourceException;
import com.radu.exception.ResourceAlreadyExistsException;
import com.radu.exception.ResourceInUseException;
import com.radu.exception.ResourceNotFoundException;
import com.radu.model.User;
import com.radu.repository.UserRepository;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<User> findAll() {
        return userRepository.findAll();
    }

    @Transactional
    public User createUser(User user) throws BadResourceException, ResourceAlreadyExistsException {
        if (!StringUtils.hasText(user.getPassword())) {
            throw new BadResourceException("password: must not be blank");
        }
        checkRole(user.getRole());
        if (userRepository.existsByUsernameIgnoreCase(user.getUsername())) {
            throw new ResourceAlreadyExistsException("Username " + user.getUsername() + " is already taken");
        }
        user.setId(0);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        return userRepository.save(user);
    }

    /** Updates the user. A blank password keeps the current one. */
    @Transactional
    public User updateUser(int id, User changes)
            throws ResourceNotFoundException, BadResourceException, ResourceAlreadyExistsException {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cannot find user with id: " + id));
        checkRole(changes.getRole());
        if (userRepository.existsByUsernameIgnoreCaseAndIdNot(changes.getUsername(), id)) {
            throw new ResourceAlreadyExistsException("Username " + changes.getUsername() + " is already taken");
        }
        user.setUsername(changes.getUsername());
        user.setPersonalName(changes.getPersonalName());
        user.setFamilyName(changes.getFamilyName());
        user.setEmail(changes.getEmail());
        user.setRole(changes.getRole());
        if (StringUtils.hasText(changes.getPassword())) {
            user.setPassword(passwordEncoder.encode(changes.getPassword()));
        }
        return userRepository.save(user);
    }

    /** Deletes a user. You cannot delete your own account, so there is always someone left who can sign in. */
    @Transactional
    public void deleteUser(int id, String currentUsername) throws ResourceNotFoundException, ResourceInUseException {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cannot find user with id: " + id));
        if (user.getUsername().equals(currentUsername)) {
            throw new ResourceInUseException("You cannot delete your own account");
        }
        userRepository.delete(user);
    }

    /** Spring Security adds the "ROLE_" prefix itself and refuses roles that already have it. */
    private static void checkRole(String role) throws BadResourceException {
        if (role != null && role.startsWith("ROLE_")) {
            throw new BadResourceException("role: write it without the ROLE_ prefix, e.g. ADMIN");
        }
    }
}
