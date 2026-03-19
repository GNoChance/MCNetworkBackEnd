package com.mcnetwork.controller;

import com.mcnetwork.dto.HistoryDTO;
import com.mcnetwork.repository.ConnectionHistoryRepository;
import com.mcnetwork.repository.PlayerRepository;
import com.mcnetwork.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/history")
@RequiredArgsConstructor
public class HistoryController {

    private final ConnectionHistoryRepository historyRepo;
    private final PlayerRepository playerRepo;
    private final JwtService jwtService;

    @GetMapping
    public ResponseEntity<List<HistoryDTO>> getHistory(
            @RequestHeader("Authorization") String authHeader) {

        String uuid = jwtService.extractUuid(authHeader.substring(7));

        return playerRepo.findByMinecraftUuid(uuid)
            .map(player -> ResponseEntity.ok(
                historyRepo.findTop10ByPlayerOrderByConnectedAtDesc(player)
                    .stream()
                    .map(h -> new HistoryDTO(
                        h.getId(),
                        h.getServerName(),
                        h.getConnectedAt(),
                        h.getDurationMinutes()
                    ))
                    .toList()
            ))
            .orElse(ResponseEntity.notFound().build());
    }
}
