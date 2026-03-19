package com.mcnetwork.dto;

import lombok.Data;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class PlayerDTO {
    private Long id;
    private String username;
    private String minecraftUuid;
    private String skinUrl;
    private LocalDateTime lastLogin;
}
