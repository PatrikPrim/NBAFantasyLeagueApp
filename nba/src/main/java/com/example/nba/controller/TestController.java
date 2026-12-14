package com.example.nba.controller;

import com.example.nba.dto.PlayerDto;
import com.example.nba.service.NbaDataService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class TestController {

    private final NbaDataService nbaDataService;

    // Spring automatically injects the service here
    public TestController(NbaDataService nbaDataService) {
        this.nbaDataService = nbaDataService;
    }

    @GetMapping("/test-fetch")
    public List<PlayerDto> testConnection() {
        return nbaDataService.fetchActivePlayers();
    }
}