package com.example.nba.service;

import java.time.Duration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import com.example.nba.dto.PlayerDto;
import com.example.nba.dto.GameStatDto;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;

@Service
public class NbaDataService {

    private final RestClient pythonClient;

    /** Fail fast if the fetcher isn't running. */
    static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);
    /** The fetcher gives up on the NBA site after 30 s per request; allow for that plus processing. */
    static final Duration READ_TIMEOUT = Duration.ofSeconds(90);

    public NbaDataService() {
        // Without timeouts a hung fetcher would block the sync (and its scheduler thread) forever.
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(CONNECT_TIMEOUT);
        requestFactory.setReadTimeout(READ_TIMEOUT);
        this.pythonClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl("http://localhost:8000")
                .build();
    }

    public List<PlayerDto> fetchActivePlayers() {
        System.out.println("Calling Python service...");

        return pythonClient.get()
                .uri("/players")
                .retrieve()
                .body(new ParameterizedTypeReference<List<PlayerDto>>() {});
    }

    public List<GameStatDto> fetchSeasonStats() {
        System.out.println("Calling Python service for season stats...");

        return pythonClient.get()
                .uri("/stats/season") // The new endpoint
                .retrieve()
                .body(new ParameterizedTypeReference<List<GameStatDto>>() {});
    }
}