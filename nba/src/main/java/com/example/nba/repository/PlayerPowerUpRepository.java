package com.example.nba.repository;

import com.example.nba.model.PlayerPowerUp;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerPowerUpRepository extends JpaRepository<PlayerPowerUp, Long> {
}
