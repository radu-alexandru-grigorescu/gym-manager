package com.radu.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.fasterxml.jackson.annotation.JsonProperty;

@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private int id;

    @NotBlank
    @Size(max = 255)
    @Column(name = "username", nullable = false)
    private String username;

    @NotBlank
    @Size(max = 255)
    @Column(name = "personal_name", nullable = false)
    private String personalName;
        
    @NotBlank
    @Size(max = 255)
    @Column(name = "family_name", nullable = false)
    private String familyName;

    /** BCrypt hash. Accepted in requests (as the new plain-text password), never sent in responses. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Column(name = "Password", nullable = false)
    private String password;

    /** Spring Security role without the "ROLE_" prefix, e.g. ADMIN. */
    @NotBlank
    @Size(max = 255)
    @Column(name = "Role", nullable = false)
    private String role;

    @NotBlank
    @Email
    @Size(max = 255)
    @Column(name = "email", nullable = false)
    private String email;

    // Constructors, getters, and setters

    public User() {
    }

    public User(String username, String personalName, String familyName, String password, String role, String email) {
        this.username = username;
        this.personalName = personalName;
        this.familyName = familyName;
        this.password = password;
        this.role = role;
        this.email = email;
    }

    // Other constructors, getters, and setters

    // Getters and setters

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPersonalName() {
        return personalName;
    }

    public void setPersonalName(String personalName) {
        this.personalName = personalName;
    }

    public String getFamilyName() {
        return familyName;
    }

    public void setFamilyName(String familyName) {
        this.familyName = familyName;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }
}
