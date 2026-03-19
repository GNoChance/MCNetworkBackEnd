package com.mcnetwork.controller;

import com.mcnetwork.dto.PlayerDTO;
import com.mcnetwork.model.Player;
import com.mcnetwork.repository.PlayerRepository;
import com.mcnetwork.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/player")
@RequiredArgsConstructor
public class PlayerController {

    private final PlayerRepository playerRepository;
    private final JwtService jwtService;

    @GetMapping("/me")
    public ResponseEntity<PlayerDTO> getMe(
            @RequestHeader("Authorization") String authHeader) {

        String token = authHeader.substring(7);
        String uuid  = jwtService.extractUuid(token);

        return playerRepository.findByMinecraftUuid(uuid)
            .map(p -> ResponseEntity.ok(new PlayerDTO(
                p.getId(),
                p.getUsername(),
                p.getMinecraftUuid(),
                p.getSkinUrl(),
                p.getLastLogin()
            )))
            .orElse(ResponseEntity.notFound().build());
    }
}
