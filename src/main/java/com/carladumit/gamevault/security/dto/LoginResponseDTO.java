package com.carladumit.gamevault.security.dto;

public record LoginResponseDTO(String accessToken, String tokenType, long expiresInSeconds) {}
