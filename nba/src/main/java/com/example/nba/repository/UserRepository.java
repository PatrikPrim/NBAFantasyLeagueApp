package com.example.nba.repository;

import com.example.nba.model.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<AppUser, Long> {

    // Spring Data JPA magic: Finds a user based on the username field in the AppUser entity.
    Optional<AppUser> findByUsername(String username);
}