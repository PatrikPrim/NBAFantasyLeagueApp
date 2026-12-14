package com.example.nba.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Last line of defense for concurrent changes. Services lock rows in a consistent order, but if
 * the database still has to cancel a transaction (deadlock or lock timeout), the user gets a
 * plain-text "try again" (409 Conflict) instead of a generic server error.
 */
@RestControllerAdvice
public class ConcurrencyExceptionHandler {

    static final String MESSAGE = "Someone else changed this at the same moment. Please try again.";

    private static final Logger log = LoggerFactory.getLogger(ConcurrencyExceptionHandler.class);

    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<String> handleLockConflict(PessimisticLockingFailureException e) {
        log.warn("Concurrent update conflict: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(MESSAGE);
    }
}
