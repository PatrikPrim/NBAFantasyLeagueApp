package com.example.nba.controller;

import com.example.nba.model.Player;
import com.example.nba.repository.PlayerRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/players") // Base URL for this controller
public class PlayerController {

    private final PlayerRepository playerRepository;

    public PlayerController(PlayerRepository playerRepository) {
        this.playerRepository = playerRepository;
    }

    // GET http://localhost:8080/api/players
    @GetMapping
    public List<Player> getAllPlayers() {
        // This reads from PostgreSQL, NOT Python! fast and reliable.
        return playerRepository.findAll();
    }
}