package com.example.nba.controller;

import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ConcurrencyExceptionHandlerTest {

    @Test
    void deadlockBecomesAFriendlyConflict() {
        ResponseEntity<String> response = new ConcurrencyExceptionHandler()
                .handleLockConflict(new CannotAcquireLockException("deadlock detected"));

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals(ConcurrencyExceptionHandler.MESSAGE, response.getBody());
    }
}
