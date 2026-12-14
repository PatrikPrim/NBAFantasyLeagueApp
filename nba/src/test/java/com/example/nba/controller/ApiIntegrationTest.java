package com.example.nba.controller;

import com.example.nba.model.Player;
import com.example.nba.support.PostgresIntegrationTest;
import com.example.nba.support.TestData;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Real HTTP requests through the controllers, security filter and JWT handling, down to the
 * database: what the Android app actually sends.
 */
@AutoConfigureMockMvc
class ApiIntegrationTest extends PostgresIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired TestData data;

    @Test
    void requestsWithoutATokenAreRejected() throws Exception {
        mvc.perform(get("/api/leagues")).andExpect(status().isForbidden());
    }

    @Test
    void requestsWithAForgedTokenAreRejected() throws Exception {
        mvc.perform(get("/api/leagues").header("Authorization", "Bearer not.a.real-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void wrongPasswordDoesNotLogIn() throws Exception {
        String username = TestData.unique("api-user");
        register(username, "right-password");

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, "wrong-password")))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void usernamesAreUnique() throws Exception {
        String username = TestData.unique("api-user");
        register(username, "secret-1");

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, "secret-2")))
                .andExpect(status().isBadRequest());
    }

    /** Register, create a league, join it, start the draft and make the first pick, all over HTTP. */
    @Test
    void fullDraftStartFlow() throws Exception {
        String alice = login(TestData.unique("alice"));
        String bob = login(TestData.unique("bob"));
        List<Player> players = List.of(data.player(true), data.player(true));

        // Alice creates a two-team league; Bob joins it.
        String created = perform(alice, post("/api/leagues").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "maxTeams": 2, "teamName": "Alice's Team"}
                        """.formatted(TestData.unique("API League"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draftStatus").value("PRE_DRAFT"))
                .andReturn().getResponse().getContentAsString();
        long leagueId = ((Number) JsonPath.read(created, "$.id")).longValue();

        perform(bob, post("/api/leagues/join").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"leagueId": %d, "teamName": "Bob's Team"}
                        """.formatted(leagueId)))
                .andExpect(status().isOk());

        // Only the creator can start the draft.
        perform(bob, post("/api/draft/" + leagueId + "/start")).andExpect(status().isBadRequest());
        perform(alice, post("/api/draft/" + leagueId + "/start")).andExpect(status().isOk());

        // The random order decides who picks first; exactly one of them is on the clock.
        boolean aliceFirst = myTurn(alice, leagueId);
        assertNotEquals(aliceFirst, myTurn(bob, leagueId));
        String firstPicker = aliceFirst ? alice : bob;
        String secondPicker = aliceFirst ? bob : alice;

        perform(secondPicker, post("/api/draft/" + leagueId + "/" + players.get(0).getId()))
                .andExpect(status().isBadRequest());
        perform(firstPicker, post("/api/draft/" + leagueId + "/" + players.get(0).getId()))
                .andExpect(status().isOk());

        // The pick is recorded, the clock moved on, and the leagues list tells the next manager.
        perform(secondPicker, get("/api/draft/" + leagueId))
                .andExpect(jsonPath("$.status").value("DRAFTING"))
                .andExpect(jsonPath("$.rounds").value(14))
                .andExpect(jsonPath("$.currentPickNumber").value(2))
                .andExpect(jsonPath("$.myTurn").value(true))
                .andExpect(jsonPath("$.picks[0].playerId").value(players.get(0).getId()))
                .andExpect(jsonPath("$.picks[0].autoPicked").value(false));

        String leagues = perform(secondPicker, get("/api/leagues"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Boolean> myTurnFlags = JsonPath.read(leagues, "$[?(@.id == " + leagueId + ")].myTurnToPick");
        List<Number> millisLeft = JsonPath.read(leagues, "$[?(@.id == " + leagueId + ")].pickMillisRemaining");
        assertEquals(List.of(true), myTurnFlags);
        long remaining = millisLeft.get(0).longValue();
        assertTrue(remaining > 0 && remaining <= 300_000, "Pick clock should be running: " + remaining);

        // The drafted player shows up as taken in the league's player list.
        perform(secondPicker, get("/api/leagues/" + leagueId + "/players"))
                .andExpect(jsonPath("$[?(@.id == " + players.get(0).getId() + ")].drafted", hasItem(true)))
                .andExpect(jsonPath("$[?(@.id == " + players.get(1).getId() + ")].drafted", hasItem(false)));
    }

    // ------------------------------------------------------------------

    private boolean myTurn(String token, long leagueId) throws Exception {
        String state = perform(token, get("/api/draft/" + leagueId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(state, "$.myTurn");
    }

    private ResultActions perform(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token));
    }

    /** Registers a new user and returns their JWT. */
    private String login(String username) throws Exception {
        register(username, "secret");
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, "secret")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.jwt");
    }

    private void register(String username, String password) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content(credentials(username, password)))
                .andExpect(status().isOk());
    }

    private static String credentials(String username, String password) {
        return """
                {"username": "%s", "password": "%s"}
                """.formatted(username, password);
    }
}
