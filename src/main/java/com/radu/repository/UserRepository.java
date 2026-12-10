package com.radu.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.radu.model.User;

public interface UserRepository extends JpaRepository<User, Integer> {

    Optional<User> findByUsername(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCaseAndIdNot(String username, int id);
}
