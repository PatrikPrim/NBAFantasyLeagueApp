package com.example.nba.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

// "record" automatically creates getters, hashCode, equals, and toString
public record PlayerDto(
        Long id,
        @JsonProperty("full_name") String fullName, // Maps "full_name" from Python to "fullName" in Java
        @JsonProperty("is_active") boolean isActive
) {}
