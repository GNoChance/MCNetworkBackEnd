package com.mcnetwork.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

// Réponse auth après connexion Microsoft
@Data
@AllArgsConstructor
public class AuthResponse {
    private String token;
    private String username;
    private String uuid;
    private String skinUrl;
}
